package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import pl.stadiumscoreboard.matches.domain.MatchStatus.FINISHED
import pl.stadiumscoreboard.matches.domain.MatchStatus.FIRST_HALF
import pl.stadiumscoreboard.matches.domain.MatchStatus.HALF_TIME
import pl.stadiumscoreboard.matches.domain.MatchStatus.SCHEDULED
import pl.stadiumscoreboard.matches.domain.MatchStatus.SECOND_HALF
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class MatchSpec : FunSpec({

    context("creating a match") {
        test("a new match is scheduled and has 45-minute halves") {
            val match = aMatch()

            match.status shouldBe SCHEDULED
            match.periodLength shouldBe 45.minutes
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
    }

    context("regular match flow") {
        test("SCHEDULED → FIRST_HALF → HALF_TIME → SECOND_HALF → FINISHED") {
            val scheduled = aMatch()
            val firstHalf = scheduled.startPeriod()
            val halfTime = firstHalf.endPeriod()
            val secondHalf = halfTime.startPeriod()
            val finished = secondHalf.endPeriod()

            listOf(scheduled, firstHalf, halfTime, secondHalf, finished).map { it.status } shouldBe
                listOf(SCHEDULED, FIRST_HALF, HALF_TIME, SECOND_HALF, FINISHED)
        }

        test("startFirstHalf and startSecondHalf work like startPeriod") {
            aMatch(SCHEDULED).startFirstHalf().status shouldBe FIRST_HALF
            aMatch(HALF_TIME).startSecondHalf().status shouldBe SECOND_HALF
        }

        test("a transition returns a new copy and leaves the original unchanged") {
            val scheduled = aMatch()

            val started = scheduled.startFirstHalf()

            scheduled.status shouldBe SCHEDULED
            started.status shouldBe FIRST_HALF
            started.copy(status = SCHEDULED) shouldBe scheduled
        }
    }

    context("illegal transitions throw a domain exception") {
        val notAllowedToStartFirstHalf = MatchStatus.entries - SCHEDULED
        notAllowedToStartFirstHalf.forEach { status ->
            test("startFirstHalf when $status") {
                val exception = shouldThrow<IllegalStatusTransitionException> { aMatch(status).startFirstHalf() }
                exception.currentStatus shouldBe status
            }
        }

        val notAllowedToStartSecondHalf = MatchStatus.entries - HALF_TIME
        notAllowedToStartSecondHalf.forEach { status ->
            test("startSecondHalf when $status") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).startSecondHalf() }
            }
        }

        listOf(FIRST_HALF, SECOND_HALF, FINISHED).forEach { status ->
            test("startPeriod when $status") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).startPeriod() }
            }
        }

        listOf(SCHEDULED, HALF_TIME, FINISHED).forEach { status ->
            test("endPeriod when $status") {
                shouldThrow<IllegalStatusTransitionException> { aMatch(status).endPeriod() }
            }
        }
    }

    test("the game is in play only during halves") {
        MatchStatus.entries.filter { it.isInPlay } shouldBe listOf(FIRST_HALF, SECOND_HALF)
    }
})
