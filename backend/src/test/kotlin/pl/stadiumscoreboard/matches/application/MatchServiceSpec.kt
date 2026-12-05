package pl.stadiumscoreboard.matches.application

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import pl.stadiumscoreboard.matches.adapter.outbound.persistence.InMemoryMatchStore
import pl.stadiumscoreboard.matches.domain.IllegalStatusTransitionException
import pl.stadiumscoreboard.matches.domain.MatchEvent
import pl.stadiumscoreboard.matches.domain.MatchMinute
import pl.stadiumscoreboard.matches.domain.MatchStatus
import pl.stadiumscoreboard.matches.domain.MutableClock
import pl.stadiumscoreboard.matches.domain.Score
import pl.stadiumscoreboard.matches.domain.TeamSide
import java.time.Instant
import java.util.Collections
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.minutes

class MatchServiceSpec : FunSpec({

    val kickoff = Instant.parse("2026-12-06T17:00:00Z")
    lateinit var time: MutableClock
    lateinit var service: MatchService
    lateinit var publishedChanges: MutableList<MatchChanged>

    beforeTest {
        time = MutableClock(kickoff)
        publishedChanges = mutableListOf()
        service = MatchService(InMemoryMatchStore(), { publishedChanges += it }, time)
    }

    fun createMatch(kickoffAt: Instant = kickoff) =
        service.create("Crasnovia Krasne", "Goście", kickoffAt, 45.minutes).match.id

    test("a created match is scheduled and its score is 0:0") {
        val view = service.get(createMatch())

        view.match.status shouldBe MatchStatus.SCHEDULED
        view.score shouldBe Score.ZERO
        view.displayTime shouldBe "00:00"
    }

    test("team names are stored without surrounding spaces") {
        val view = service.create("  Crasnovia Krasne ", " Goście", kickoff, 45.minutes)

        view.match.homeTeam shouldBe "Crasnovia Krasne"
        view.match.awayTeam shouldBe "Goście"
    }

    test("a missing match throws MatchNotFoundException") {
        shouldThrow<MatchNotFoundException> { service.get(UUID.randomUUID()) }
    }

    test("a whole match: kickoff, goals, half-time, second half, full time") {
        val matchId = createMatch()

        service.startPeriod(matchId)
        time.advanceBy(12.minutes)
        service.recordGoal(matchId, UUID.randomUUID(), TeamSide.HOME).goal.matchMinute shouldBe MatchMinute(13)
        time.advanceBy(35.minutes)
        service.endPeriod(matchId).match.status shouldBe MatchStatus.HALF_TIME
        time.advanceBy(15.minutes)
        service.startPeriod(matchId)
        time.advanceBy(30.minutes)
        service.recordGoal(matchId, UUID.randomUUID(), TeamSide.AWAY).goal.matchMinute shouldBe MatchMinute(76)
        service.get(matchId).displayTime shouldBe "75:00"
        time.advanceBy(16.minutes)

        val finished = service.endPeriod(matchId)

        finished.match.status shouldBe MatchStatus.FINISHED
        finished.score shouldBe Score(home = 1, away = 1)
    }

    test("a goal outside play is rejected") {
        val matchId = createMatch()

        shouldThrow<IllegalStatusTransitionException> { service.recordGoal(matchId, UUID.randomUUID(), TeamSide.HOME) }
    }

    test("ending a half waits for a goal that is being recorded at the same moment") {
        val storedEvents = InMemoryMatchStore()
        val goalIsBeingSaved = CountDownLatch(1)
        val order = Collections.synchronizedList(mutableListOf<String>())
        val slowStore = object : MatchStore by storedEvents {
            override fun saveEventIfAbsent(event: MatchEvent): MatchEvent? {
                goalIsBeingSaved.countDown()
                Thread.sleep(200)
                return storedEvents.saveEventIfAbsent(event).also { order += "goal saved" }
            }
        }
        val slowService = MatchService(slowStore, {}, time)
        val matchId = slowService.create("Crasnovia Krasne", "Goście", kickoff, 45.minutes).match.id
        slowService.startPeriod(matchId)

        val goalRequest = thread { slowService.recordGoal(matchId, UUID.randomUUID(), TeamSide.HOME) }
        goalIsBeingSaved.await(5, TimeUnit.SECONDS) shouldBe true
        slowService.endPeriod(matchId)
        order += "half ended"
        goalRequest.join()

        order shouldBe listOf("goal saved", "half ended")
    }

    context("goal idempotency") {
        test("repeating the same goal does not add a second one") {
            val matchId = createMatch()
            service.startPeriod(matchId)
            val eventId = UUID.randomUUID()

            val first = service.recordGoal(matchId, eventId, TeamSide.HOME)
            val repeated = service.recordGoal(matchId, eventId, TeamSide.HOME)

            first.created shouldBe true
            repeated.created shouldBe false
            repeated.goal shouldBe first.goal
            service.get(matchId).score shouldBe Score(home = 1, away = 0)
        }

        test("repeating also works after the half has ended") {
            val matchId = createMatch()
            service.startPeriod(matchId)
            val eventId = UUID.randomUUID()
            service.recordGoal(matchId, eventId, TeamSide.HOME)
            service.endPeriod(matchId)

            service.recordGoal(matchId, eventId, TeamSide.HOME).created shouldBe false
        }

        test("the same id with another team is a conflict") {
            val matchId = createMatch()
            service.startPeriod(matchId)
            val eventId = UUID.randomUUID()
            service.recordGoal(matchId, eventId, TeamSide.HOME)

            shouldThrow<EventIdConflictException> { service.recordGoal(matchId, eventId, TeamSide.AWAY) }
        }

        test("the same id in another match is a conflict") {
            val firstMatch = createMatch()
            val secondMatch = createMatch()
            service.startPeriod(firstMatch)
            service.startPeriod(secondMatch)
            val eventId = UUID.randomUUID()
            service.recordGoal(firstMatch, eventId, TeamSide.HOME)

            shouldThrow<EventIdConflictException> { service.recordGoal(secondMatch, eventId, TeamSide.HOME) }
        }
    }

    context("publishing changes") {
        test("starting and ending a period and a new goal publish the new match state") {
            val matchId = createMatch()

            service.startPeriod(matchId)
            service.recordGoal(matchId, UUID.randomUUID(), TeamSide.HOME)
            service.endPeriod(matchId)

            publishedChanges.map { it.view.match.status to it.view.score } shouldBe listOf(
                MatchStatus.FIRST_HALF to Score.ZERO,
                MatchStatus.FIRST_HALF to Score(home = 1, away = 0),
                MatchStatus.HALF_TIME to Score(home = 1, away = 0),
            )
        }

        test("a repeated goal and a read publish nothing") {
            val matchId = createMatch()
            service.startPeriod(matchId)
            val eventId = UUID.randomUUID()
            service.recordGoal(matchId, eventId, TeamSide.HOME)
            publishedChanges.clear()

            service.recordGoal(matchId, eventId, TeamSide.HOME)
            service.get(matchId)

            publishedChanges shouldBe emptyList()
        }
    }

    context("list of matches") {
        test("matches are sorted by kickoff and split into pages") {
            val late = createMatch(kickoff.plusSeconds(7200))
            val early = createMatch(kickoff)
            val middle = createMatch(kickoff.plusSeconds(3600))

            val firstPage = service.list(page = 0, size = 2)
            val secondPage = service.list(page = 1, size = 2)

            firstPage.items.map { it.match.id } shouldBe listOf(early, middle)
            secondPage.items.map { it.match.id } shouldBe listOf(late)
            firstPage.totalItems shouldBe 3
            firstPage.totalPages shouldBe 2
        }

        test("a page out of range is empty") {
            createMatch()

            service.list(page = 5, size = 20).items shouldBe emptyList()
        }
    }
})
