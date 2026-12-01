package pl.stadiumscoreboard.matches.domain

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toKotlinDuration

/**
 * The clock of a match period. It doesn't store "the current minute", only when it last started
 * and how much time was collected before. Anyone (the server, the screen) can compute the time from `now`.
 *
 * The domain never asks the system for the current time: `now` is always passed in.
 */
data class MatchClock(
    val startedAt: Instant?,
    val elapsedBeforeStart: Duration,
) {
    init {
        if (elapsedBeforeStart.isNegative()) {
            throw IllegalClockOperationException("Clock time must not be negative: $elapsedBeforeStart")
        }
    }

    val running: Boolean
        get() = startedAt != null

    fun start(now: Instant): MatchClock {
        if (running) throw IllegalClockOperationException("The clock is already running")
        return copy(startedAt = now)
    }

    fun pause(now: Instant): MatchClock {
        if (!running) throw IllegalClockOperationException("The clock is already stopped")
        return MatchClock(startedAt = null, elapsedBeforeStart = elapsed(now))
    }

    /** Stops the clock whether or not it is running (e.g. at the end of a period). */
    fun stop(now: Instant): MatchClock = if (running) pause(now) else this

    fun elapsed(now: Instant): Duration {
        val start = startedAt ?: return elapsedBeforeStart
        val runningFor = java.time.Duration.between(start, now).toKotlinDuration()
        // If `now` is earlier than the start (e.g. machine clocks out of sync), don't go back in time.
        return elapsedBeforeStart + runningFor.coerceAtLeast(Duration.ZERO)
    }

    /** Manual correction: sets the time to [newElapsed]. A running clock keeps counting from `now`. */
    fun adjust(newElapsed: Duration, now: Instant): MatchClock {
        if (newElapsed.isNegative()) {
            throw IllegalClockOperationException("Clock time must not be negative: $newElapsed")
        }
        return MatchClock(startedAt = if (running) now else null, elapsedBeforeStart = newElapsed)
    }

    companion object {
        val STOPPED = MatchClock(startedAt = null, elapsedBeforeStart = Duration.ZERO)

        fun startedAt(now: Instant) = MatchClock(startedAt = now, elapsedBeforeStart = Duration.ZERO)
    }
}
