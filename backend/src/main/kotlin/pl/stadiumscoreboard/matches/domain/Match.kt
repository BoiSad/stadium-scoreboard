package pl.stadiumscoreboard.matches.domain

import java.time.Instant
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * A match is immutable: every operation returns a new copy and leaves the original untouched.
 * Validation in `init` also runs for copies created with `copy`.
 *
 * Time-dependent operations receive `now` as a parameter: the domain never asks the system for the current time.
 */
data class Match(
    val id: UUID,
    val homeTeam: String,
    val awayTeam: String,
    val kickoffAt: Instant,
    val periodLength: Duration = DEFAULT_PERIOD_LENGTH,
    val status: MatchStatus = MatchStatus.SCHEDULED,
    val clock: MatchClock = MatchClock.STOPPED,
    val addedMinutes: Map<Period, Int> = emptyMap(),
) {
    init {
        if (homeTeam.isBlank() || awayTeam.isBlank()) {
            throw InvalidMatchException("Team names must not be blank")
        }
        if (homeTeam.trim().equals(awayTeam.trim(), ignoreCase = true)) {
            throw InvalidMatchException("A team cannot play against itself: $homeTeam")
        }
        if (!periodLength.isPositive()) {
            throw InvalidMatchException("Period length must be positive, was: $periodLength")
        }
        if (clock.running && !status.isInPlay) {
            throw InvalidMatchException("The clock cannot run when the match is $status")
        }
        addedMinutes.values.forEach { checkAddedMinutesInRange(it) }
    }

    val currentPeriod: Period?
        get() = when (status) {
            MatchStatus.FIRST_HALF -> Period.FIRST_HALF
            MatchStatus.SECOND_HALF -> Period.SECOND_HALF
            MatchStatus.SCHEDULED,
            MatchStatus.HALF_TIME,
            MatchStatus.FINISHED -> null
        }

    fun startFirstHalf(now: Instant): Match = when (status) {
        MatchStatus.SCHEDULED -> copy(status = MatchStatus.FIRST_HALF, clock = MatchClock.startedAt(now))
        else -> throw IllegalStatusTransitionException(status, "start the first half")
    }

    fun startSecondHalf(now: Instant): Match = when (status) {
        MatchStatus.HALF_TIME -> copy(status = MatchStatus.SECOND_HALF, clock = MatchClock.startedAt(now))
        else -> throw IllegalStatusTransitionException(status, "start the second half")
    }

    /** Starts the next period: the first half before the match, the second half after half-time. The period clock starts from zero. */
    fun startPeriod(now: Instant): Match = when (status) {
        MatchStatus.SCHEDULED -> startFirstHalf(now)
        MatchStatus.HALF_TIME -> startSecondHalf(now)
        MatchStatus.FIRST_HALF,
        MatchStatus.SECOND_HALF,
        MatchStatus.FINISHED -> throw IllegalStatusTransitionException(status, "start a period")
    }

    /** Ends the period and stops the clock, which keeps the time at which the referee ended the period. */
    fun endPeriod(now: Instant): Match = when (status) {
        MatchStatus.FIRST_HALF -> copy(status = MatchStatus.HALF_TIME, clock = clock.stop(now))
        MatchStatus.SECOND_HALF -> copy(status = MatchStatus.FINISHED, clock = clock.stop(now))
        MatchStatus.SCHEDULED,
        MatchStatus.HALF_TIME,
        MatchStatus.FINISHED -> throw IllegalStatusTransitionException(status, "end a period")
    }

    fun pauseClock(now: Instant): Match {
        checkInPlay("pause the clock")
        return copy(clock = clock.pause(now))
    }

    fun resumeClock(now: Instant): Match {
        checkInPlay("resume the clock")
        return copy(clock = clock.start(now))
    }

    fun adjustClock(newElapsed: Duration, now: Instant): Match {
        checkInPlay("adjust the clock")
        return copy(clock = clock.adjust(newElapsed, now))
    }

    /** Announces added time for a period. Announcing again overwrites the previous value. */
    fun announceAddedTime(period: Period, minutes: Int): Match {
        if (currentPeriod != period) {
            throw IllegalStatusTransitionException(status, "announce added time for $period")
        }
        checkAddedMinutesInRange(minutes)
        return copy(addedMinutes = addedMinutes + (period to minutes))
    }

    /** Creates a goal event. A goal is possible only during play; its minute comes from the match clock. */
    fun scoreGoal(eventId: UUID, team: TeamSide, now: Instant): Goal {
        checkInPlay("score a goal")
        return Goal(id = eventId, matchId = id, team = team, occurredAt = now, matchMinute = matchMinute(this, now))
    }

    private fun checkInPlay(action: String) {
        if (!status.isInPlay) throw IllegalStatusTransitionException(status, action)
    }

    companion object {
        val DEFAULT_PERIOD_LENGTH: Duration = 45.minutes
        val ADDED_MINUTES_RANGE: IntRange = 0..15

        private fun checkAddedMinutesInRange(minutes: Int) {
            if (minutes !in ADDED_MINUTES_RANGE) {
                throw InvalidAddedTimeException("Added time must be within $ADDED_MINUTES_RANGE minutes, was: $minutes")
            }
        }
    }
}
