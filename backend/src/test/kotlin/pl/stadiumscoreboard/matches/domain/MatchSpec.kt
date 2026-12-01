package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import pl.stadiumscoreboard.matches.domain.MatchStatus.FINISHED
import pl.stadiumscoreboard.matches.domain.MatchStatus.FIRST_HALF
import pl.stadiumscoreboard.matches.domain.MatchStatus.HALF_TIME
import pl.stadiumscoreboard.matches.domain.MatchStatus.SCHEDULED
import pl.stadiumscoreboard.matches.domain.MatchStatus.SECOND_HALF
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class MatchSpec : FunSpec({

    val now = KICKOFF

    context("creating a match") {
        test("a new match is scheduled, has 45-minute halves and a stopped clock") {
            val match = aMatch()

            match.status shouldBe SCHEDULED
            match.periodLength shouldBe 45.minutes
            match.clock shouldBe MatchClock.STOPPED
        }

        test("shorter halves can be set, e.g. for youth matches") {
            aMatch().copy(periodLength = 40.minutes).periodLength shouldBe 40.minutes
        }

        test("a blank team name is rejected") {
            shouldThrow<InvalidMatchException> { aMatch().copy(homeTeam = "  ") }
        }

        test("a team cannot play against itself, regardless of case and spaces") {
            shouldThrow<InvalidMatchException> { aMatch().copy(homeTeam = "Crasnovia Krasne", awayTeam = " crasnovia krasne ") }
        }

        test("period length must be positive") {
            shouldThrow<InvalidMatchException> { aMatch().copy(periodLength = Duration.ZERO) }
        }

        test("the clock cannot run outside play") {
            shouldThrow<InvalidMatchException> { aMatch(HALF_TIME).copy(clock = MatchClock.startedAt(now)) }
        }
    }

    context("regular match flow") {
        test("SCHEDULED → FIRST_HALF → HALF_TIME → SECOND_HALF → FINISHED") {
            val scheduled = aMatch()
            val firstHalf = scheduled.startPeriod(now)
            val halfTime = firstHalf.endPeriod(now)
            val secondHalf = halfTime.startPeriod(now)
            val finished = secondHalf.endPeriod(now)

            listOf(scheduled, firstHalf, halfTime, secondHalf, finished).map { it.status } shouldBe
                listOf(SCHEDULED, FIRST_HALF, HALF_TIME, SECOND_HALF, FINISHED)
        }

        test("startFirstHalf and startSecondHalf work like startPeriod") {
            aMatch(SCHEDULED).startFirstHalf(now).status shouldBe FIRST_HALF
            aMatch(HALF_TIME).startSecondHalf(now).status shouldBe SECOND_HALF
        }

        test("a transition returns a new copy and leaves the original unchanged") {
            val scheduled = aMatch()

            val started = scheduled.startFirstHalf(now)

            scheduled.status shouldBe SCHEDULED
            started.status shouldBe FIRST_HALF
        }

        test("starting a half starts the clock from zero") {
            val time = MutableClock(KICKOFF)
            val firstHalf = aMatch().startPeriod(time.instant())
            time.advanceBy(47.minutes)
            val halfTime = firstHalf.endPeriod(time.instant())
            time.advanceBy(15.minutes)

            val secondHalf = halfTime.startPeriod(time.instant())

            secondHalf.clock.running shouldBe true
            secondHalf.clock.elapsed(time.instant()) shouldBe Duration.ZERO
        }

        test("ending a half stops the clock at the whistle") {
            val time = MutableClock(KICKOFF)
            val firstHalf = aMatch().startPeriod(time.instant())
            time.advanceBy(47.minutes)

            val halfTime = firstHalf.endPeriod(time.instant())
            time.advanceBy(10.minutes)

            halfTime.clock.running shouldBe false
            halfTime.clock.elapsed(time.instant()) shouldBe 47.minutes
        }

        test("a half can also be ended with a stopped clock") {
            val paused = aMatch(FIRST_HALF).pauseClock(now)

            paused.endPeriod(now).status shouldBe HALF_TIME
        }
    }

    context("illegal transitions throw a domain exception") {
        val notAllowedToStartFirstHalf = MatchStatus.entries - SCHEDULED
        notAllowedToStartFirstHalf.forEach { status ->
            test("startFirstHalf when $status") {
                val exception = shouldThrow<IllegalStatusTransitionException> { aMatch(status).startFirstHalf(now) }
                exception.currentStatus shouldBe status
            }
        }

        val notAllowedToStartSecondHalf = MatchStatus.entries - HALF_TIME
        notAllowedToStartSecondHalf.forEach { status ->
            test("startSecondHalf when $status") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).startSecondHalf(now) }
            }
        }

        listOf(FIRST_HALF, SECOND_HALF, FINISHED).forEach { status ->
            test("startPeriod when $status") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).startPeriod(now) }
            }
        }

        listOf(SCHEDULED, HALF_TIME, FINISHED).forEach { status ->
            test("endPeriod when $status") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).endPeriod(now) }
            }
        }
    }

    context("controlling the clock during play") {
        test("pause and resume during a half") {
            val time = MutableClock(KICKOFF)
            val match = aMatch(FIRST_HALF)
            time.advanceBy(10.minutes)
            val paused = match.pauseClock(time.instant())
            time.advanceBy(2.minutes)
            val resumed = paused.resumeClock(time.instant())
            time.advanceBy(5.minutes)

            resumed.clock.elapsed(time.instant()) shouldBe 15.minutes
        }

        test("clock adjustment during a half") {
            aMatch(SECOND_HALF).adjustClock(30.minutes, now).clock.elapsed(now) shouldBe 30.minutes
        }

        listOf(SCHEDULED, HALF_TIME, FINISHED).forEach { status ->
            test("outside play the clock cannot be paused, resumed or adjusted ($status)") {
                val match = aMatch(status)

                shouldThrow<IllegalStatusTransitionException> { match.pauseClock(now) }
                shouldThrow<IllegalStatusTransitionException> { match.resumeClock(now) }
                shouldThrow<IllegalStatusTransitionException> { match.adjustClock(10.minutes, now) }
            }
        }
    }

    context("added time") {
        test("added time of the first half can be announced during the first half") {
            aMatch(FIRST_HALF).announceAddedTime(Period.FIRST_HALF, 3).addedMinutes shouldBe
                mapOf(Period.FIRST_HALF to 3)
        }

        test("announcing again overwrites the previous value") {
            val match = aMatch(FIRST_HALF)
                .announceAddedTime(Period.FIRST_HALF, 2)
                .announceAddedTime(Period.FIRST_HALF, 4)

            match.addedMinutes[Period.FIRST_HALF] shouldBe 4
        }

        test("added time of the first half is kept after it ends") {
            val match = aMatch(FIRST_HALF).announceAddedTime(Period.FIRST_HALF, 2).endPeriod(now)

            match.addedMinutes[Period.FIRST_HALF] shouldBe 2
            match.addedMinutes[Period.SECOND_HALF].shouldBeNull()
        }

        test("the 0–15 minute range is accepted at its bounds") {
            aMatch(SECOND_HALF).announceAddedTime(Period.SECOND_HALF, 0).addedMinutes[Period.SECOND_HALF] shouldBe 0
            aMatch(SECOND_HALF).announceAddedTime(Period.SECOND_HALF, 15).addedMinutes[Period.SECOND_HALF] shouldBe 15
        }

        listOf(-1, 16).forEach { minutes ->
            test("$minutes min is out of range") {
                shouldThrow<InvalidAddedTimeException> { aMatch(FIRST_HALF).announceAddedTime(Period.FIRST_HALF, minutes) }
            }
        }

        test("added time cannot be announced for a half other than the current one") {
            shouldThrow<IllegalStatusTransitionException> {
                aMatch(SECOND_HALF).announceAddedTime(Period.FIRST_HALF, 2)
            }
        }

        listOf(SCHEDULED, HALF_TIME, FINISHED).forEach { status ->
            test("added time cannot be announced outside play ($status)") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).announceAddedTime(Period.FIRST_HALF, 2) }
            }
        }
    }

    context("goal") {
        test("during play a goal gets its minute from the match clock") {
            val time = MutableClock(KICKOFF)
            val match = aMatch().startPeriod(time.instant())
            time.advanceBy(22.minutes + 10.seconds)
            val eventId = UUID.randomUUID()

            val goal = match.scoreGoal(eventId, TeamSide.AWAY, time.instant())

            goal shouldBe Goal(
                id = eventId,
                matchId = match.id,
                team = TeamSide.AWAY,
                occurredAt = time.instant(),
                matchMinute = MatchMinute(23),
            )
        }

        listOf(SCHEDULED, HALF_TIME, FINISHED).forEach { status ->
            test("a goal cannot be scored outside play ($status)") {
                shouldThrow<IllegalStatusTransitionException> {
                    aMatch(status).scoreGoal(UUID.randomUUID(), TeamSide.HOME, now)
                }
            }
        }
    }

    test("the game is in play only during halves") {
        MatchStatus.entries.filter { it.isInPlay } shouldBe listOf(FIRST_HALF, SECOND_HALF)
    }
})
