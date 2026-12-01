package pl.stadiumscoreboard.matches.domain

import java.time.Instant
import kotlin.time.Duration

/**
 * The match time to show on the screen.
 *
 * - In regular time (including exactly 45:00): `mm:ss` since the start of the match.
 *   The second half starts from the period length, e.g. `45:00`.
 * - After that: the current minute of added time. As in football, a clock of 45:00–45:59
 *   shows `45+1'`, 46:00–46:59 shows `45+2'`, and so on.
 * - Outside play: the start of the match, the end of the first half or the end of the match.
 */
fun displayTime(match: Match, now: Instant): String {
    val periodLength = match.periodLength
    return when (match.status) {
        MatchStatus.SCHEDULED -> formatClock(Duration.ZERO)
        MatchStatus.FIRST_HALF -> periodTime(Duration.ZERO, periodLength, match.clock.elapsed(now))
        MatchStatus.HALF_TIME -> formatClock(periodLength)
        MatchStatus.SECOND_HALF -> periodTime(periodLength, periodLength, match.clock.elapsed(now))
        MatchStatus.FINISHED -> formatClock(periodLength * 2)
    }
}

/**
 * The minute of the match in football notation, e.g. for a goal event: `1'` in the first minute,
 * `45'` until the end of regular time of the first half, then `45+1'`, and from `46'` in the second half.
 */
fun matchMinute(match: Match, now: Instant): MatchMinute {
    val periodStart = when (match.status) {
        MatchStatus.FIRST_HALF -> Duration.ZERO
        MatchStatus.SECOND_HALF -> match.periodLength
        MatchStatus.SCHEDULED,
        MatchStatus.HALF_TIME,
        MatchStatus.FINISHED -> throw IllegalStatusTransitionException(match.status, "calculate the match minute")
    }
    val elapsed = match.clock.elapsed(now)
    if (elapsed > match.periodLength) {
        return addedTimeMinute(periodStart, match.periodLength, elapsed)
    }
    val regulationEndMinute = (periodStart + match.periodLength).inWholeMinutes.toInt()
    val currentMinute = (periodStart + elapsed).inWholeMinutes.toInt() + 1
    return MatchMinute(minOf(currentMinute, regulationEndMinute))
}

private fun periodTime(periodStart: Duration, periodLength: Duration, elapsed: Duration): String =
    if (elapsed <= periodLength) formatClock(periodStart + elapsed)
    else addedTimeMinute(periodStart, periodLength, elapsed).toString()

private fun addedTimeMinute(periodStart: Duration, periodLength: Duration, elapsed: Duration) = MatchMinute(
    minute = (periodStart + periodLength).inWholeMinutes.toInt(),
    addedMinute = (elapsed - periodLength).inWholeMinutes.toInt() + 1,
)

private fun formatClock(time: Duration): String {
    val minutes = time.inWholeMinutes.toString().padStart(2, '0')
    val seconds = (time.inWholeSeconds % 60).toString().padStart(2, '0')
    return "$minutes:$seconds"
}
