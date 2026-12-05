package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DisplayTimeSpec : FunSpec({

    /** The screen in the first half, [elapsed] after it started. */
    fun firstHalfAfter(elapsed: Duration, periodLength: Duration = 45.minutes): String {
        val time = MutableClock(KICKOFF)
        val match = aMatch().copy(periodLength = periodLength).startPeriod(time.instant())
        time.advanceBy(elapsed)
        return displayTime(match, time.instant())
    }

    /** The screen in the second half, [elapsed] after it started. */
    fun secondHalfAfter(elapsed: Duration, periodLength: Duration = 45.minutes): String {
        val time = MutableClock(KICKOFF)
        val match = aMatch().copy(periodLength = periodLength)
            .startPeriod(time.instant())
            .endPeriod(time.instant())
            .startPeriod(time.instant())
        time.advanceBy(elapsed)
        return displayTime(match, time.instant())
    }

    context("first half") {
        test("the start of the half is 00:00") { firstHalfAfter(Duration.ZERO) shouldBe "00:00" }
        test("seconds are shown with a leading zero") { firstHalfAfter(3.minutes + 7.seconds) shouldBe "03:07" }
        test("exactly 45:00 is still regular time") { firstHalfAfter(45.minutes) shouldBe "45:00" }
        test("45:00 + 1 s is the first added minute") { firstHalfAfter(45.minutes + 1.seconds) shouldBe "45+1'" }
        test("45:59 is still the first added minute") { firstHalfAfter(45.minutes + 59.seconds) shouldBe "45+1'" }
        test("46:00 is the second added minute") { firstHalfAfter(46.minutes) shouldBe "45+2'" }
    }

    context("second half") {
        test("starts at 45:00") { secondHalfAfter(Duration.ZERO) shouldBe "45:00" }
        test("shows 75:00 after 30 minutes") { secondHalfAfter(30.minutes) shouldBe "75:00" }
        test("exactly 90:00 is still regular time") { secondHalfAfter(45.minutes) shouldBe "90:00" }
        test("90:00 + 1 s is the first added minute") { secondHalfAfter(45.minutes + 1.seconds) shouldBe "90+1'" }
        test("several minutes of added time") { secondHalfAfter(49.minutes + 30.seconds) shouldBe "90+5'" }
    }

    context("40-minute halves (youth)") {
        test("the first half goes into added time after 40 minutes") { firstHalfAfter(40.minutes + 1.seconds, 40.minutes) shouldBe "40+1'" }
        test("the second half starts at 40:00") { secondHalfAfter(Duration.ZERO, 40.minutes) shouldBe "40:00" }
        test("the second half goes into added time after 80 minutes") { secondHalfAfter(40.minutes + 1.seconds, 40.minutes) shouldBe "80+1'" }
    }

    context("outside play") {
        test("before the match") { displayTime(aMatch(MatchStatus.SCHEDULED), KICKOFF) shouldBe "00:00" }
        test("at half-time") { displayTime(aMatch(MatchStatus.HALF_TIME), KICKOFF) shouldBe "45:00" }
        test("after the match") { displayTime(aMatch(MatchStatus.FINISHED), KICKOFF) shouldBe "90:00" }
    }

    context("match minute (for events)") {
        fun minuteInFirstHalfAfter(elapsed: Duration): MatchMinute {
            val time = MutableClock(KICKOFF)
            val match = aMatch().startPeriod(time.instant())
            time.advanceBy(elapsed)
            return matchMinute(match, time.instant())
        }

        fun minuteInSecondHalfAfter(elapsed: Duration): MatchMinute {
            val time = MutableClock(KICKOFF)
            val match = aMatch().startPeriod(time.instant()).endPeriod(time.instant()).startPeriod(time.instant())
            time.advanceBy(elapsed)
            return matchMinute(match, time.instant())
        }

        test("the first seconds are the 1st minute") { minuteInFirstHalfAfter(5.seconds) shouldBe MatchMinute(1) }
        test("9:59 is the 10th minute") { minuteInFirstHalfAfter(9.minutes + 59.seconds) shouldBe MatchMinute(10) }
        test("10:00 is already the 11th minute") { minuteInFirstHalfAfter(10.minutes) shouldBe MatchMinute(11) }
        test("exactly 45:00 is still the 45th minute") { minuteInFirstHalfAfter(45.minutes) shouldBe MatchMinute(45) }
        test("after 45:00 comes added time") {
            minuteInFirstHalfAfter(45.minutes + 1.seconds) shouldBe MatchMinute(45, addedMinute = 1)
        }
        test("the start of the second half is the 46th minute") { minuteInSecondHalfAfter(Duration.ZERO) shouldBe MatchMinute(46) }
        test("the end of regular time is the 90th minute") { minuteInSecondHalfAfter(45.minutes) shouldBe MatchMinute(90) }
        test("added time of the second half") {
            minuteInSecondHalfAfter(47.minutes + 10.seconds) shouldBe MatchMinute(90, addedMinute = 3)
        }

        listOf(MatchStatus.SCHEDULED, MatchStatus.HALF_TIME, MatchStatus.FINISHED).forEach { status ->
            test("there is no match minute outside play ($status)") {
                shouldThrow<IllegalStatusTransitionException> { matchMinute(aMatch(status), KICKOFF) }
            }
        }
    }

    test("a pause in added time freezes the displayed minute") {
        val time = MutableClock(KICKOFF)
        val match = aMatch().startPeriod(time.instant())
        time.advanceBy(46.minutes + 30.seconds)
        val paused = match.pauseClock(time.instant())

        time.advanceBy(5.minutes)

        displayTime(paused, time.instant()) shouldBe "45+2'"
    }

    test("a clock adjustment changes the displayed time and the clock keeps counting") {
        val time = MutableClock(KICKOFF)
        val match = aMatch().startPeriod(time.instant())
        time.advanceBy(12.minutes)

        val corrected = match.adjustClock(30.minutes, time.instant())
        time.advanceBy(1.minutes)

        displayTime(corrected, time.instant()) shouldBe "31:00"
    }

    test("an adjustment moving the clock back from added time to regular time") {
        val time = MutableClock(KICKOFF)
        val match = aMatch().startPeriod(time.instant())
        time.advanceBy(46.minutes)

        val corrected = match.adjustClock(44.minutes + 50.seconds, time.instant())

        displayTime(corrected, time.instant()) shouldBe "44:50"
    }
})
