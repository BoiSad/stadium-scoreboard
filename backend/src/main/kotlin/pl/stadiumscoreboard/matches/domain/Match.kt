package pl.stadiumscoreboard.matches.domain

import java.time.Instant
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * A match is immutable: every operation returns a new copy and leaves the original untouched.
 * Validation in `init` also runs for copies created with `copy`.
 */
data class Match(
    val id: UUID,
    val homeTeam: String,
    val awayTeam: String,
    val kickoffAt: Instant,
    val periodLength: Duration = DEFAULT_PERIOD_LENGTH,
    val status: MatchStatus = MatchStatus.SCHEDULED,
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
    }

    fun startFirstHalf(): Match = when (status) {
        MatchStatus.SCHEDULED -> copy(status = MatchStatus.FIRST_HALF)
        else -> throw IllegalStatusTransitionException(status, "start the first half")
    }

    fun startSecondHalf(): Match = when (status) {
        MatchStatus.HALF_TIME -> copy(status = MatchStatus.SECOND_HALF)
        else -> throw IllegalStatusTransitionException(status, "start the second half")
    }

    /** Starts the next period: the first half before the match, the second half after half-time. */
    fun startPeriod(): Match = when (status) {
        MatchStatus.SCHEDULED -> startFirstHalf()
        MatchStatus.HALF_TIME -> startSecondHalf()
        MatchStatus.FIRST_HALF,
        MatchStatus.SECOND_HALF,
        MatchStatus.FINISHED -> throw IllegalStatusTransitionException(status, "start a period")
    }

    fun endPeriod(): Match = when (status) {
        MatchStatus.FIRST_HALF -> copy(status = MatchStatus.HALF_TIME)
        MatchStatus.SECOND_HALF -> copy(status = MatchStatus.FINISHED)
        MatchStatus.SCHEDULED,
        MatchStatus.HALF_TIME,
        MatchStatus.FINISHED -> throw IllegalStatusTransitionException(status, "end a period")
    }

    companion object {
        val DEFAULT_PERIOD_LENGTH: Duration = 45.minutes
    }
}
