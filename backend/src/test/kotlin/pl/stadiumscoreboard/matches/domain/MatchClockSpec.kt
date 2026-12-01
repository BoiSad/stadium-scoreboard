package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

class MatchClockSpec : FunSpec({

    test("a new clock is stopped and shows zero") {
        MatchClock.STOPPED.running shouldBe false
        MatchClock.STOPPED.elapsed(KICKOFF) shouldBe Duration.ZERO
    }

    test("Clock.fixed: a clock started 10 minutes ago shows 10 minutes") {
        val tenMinutesLater = Clock.fixed(KICKOFF.plus(10.minutes.toJavaDuration()), ZoneOffset.UTC)

        MatchClock.startedAt(KICKOFF).elapsed(tenMinutesLater.instant()) shouldBe 10.minutes
    }

    test("start → 10 min → pause → 2 min → resume → 5 min gives 15 minutes") {
        val time = MutableClock(KICKOFF)
        var clock = MatchClock.STOPPED.start(time.instant())

        time.advanceBy(10.minutes)
        clock = clock.pause(time.instant())
        time.advanceBy(2.minutes)
        clock = clock.start(time.instant())
        time.advanceBy(5.minutes)

        clock.elapsed(time.instant()) shouldBe 15.minutes
    }

    test("a stopped clock does not count time") {
        val time = MutableClock(KICKOFF)
        val running = MatchClock.startedAt(time.instant())
        time.advanceBy(3.minutes)
        val paused = running.pause(time.instant())

        time.advanceBy(30.minutes)

        paused.elapsed(time.instant()) shouldBe 3.minutes
    }

    test("a time before the start (clocks out of sync) does not give a negative result") {
        val clock = MatchClock(startedAt = KICKOFF, elapsedBeforeStart = 5.minutes)

        clock.elapsed(KICKOFF.minusSeconds(30)) shouldBe 5.minutes
    }

    context("clock adjustment") {
        test("adjusting a running clock sets the time and keeps counting from the adjustment") {
            val time = MutableClock(KICKOFF)
            val clock = MatchClock.startedAt(time.instant())
            time.advanceBy(12.minutes)

            val adjusted = clock.adjust(20.minutes, time.instant())
            time.advanceBy(1.minutes)

            adjusted.running shouldBe true
            adjusted.elapsed(time.instant()) shouldBe 21.minutes
        }

        test("adjusting a stopped clock does not start it") {
            val adjusted = MatchClock.STOPPED.adjust(30.minutes + 15.seconds, KICKOFF)

            adjusted.running shouldBe false
            adjusted.elapsed(KICKOFF.plusSeconds(600)) shouldBe 30.minutes + 15.seconds
        }

        test("a negative time is rejected") {
            shouldThrow<IllegalClockOperationException> { MatchClock.STOPPED.adjust((-1).seconds, KICKOFF) }
        }
    }

    context("illegal operations") {
        test("a running clock cannot be started") {
            shouldThrow<IllegalClockOperationException> { MatchClock.startedAt(KICKOFF).start(KICKOFF) }
        }

        test("a stopped clock cannot be paused") {
            shouldThrow<IllegalClockOperationException> { MatchClock.STOPPED.pause(KICKOFF) }
        }

        test("stop also works on a stopped clock") {
            MatchClock.STOPPED.stop(KICKOFF) shouldBe MatchClock.STOPPED
        }
    }
})
