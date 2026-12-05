package pl.stadiumscoreboard.matches.domain

/**
 * A minute of the match as football counts it: `23'`, or `45+2'` in added time.
 *
 * Regular and added minutes are kept separately, so `45+2` (added time of the first half)
 * is never confused with `47` (the second half). The text form is only for display.
 */
data class MatchMinute(val minute: Int, val addedMinute: Int? = null) : Comparable<MatchMinute> {
    init {
        if (minute < 1) {
            throw InvalidMatchException("Match minute must be at least 1, was: $minute")
        }
        if (addedMinute != null && addedMinute < 1) {
            throw InvalidMatchException("Added minute must be at least 1, was: $addedMinute")
        }
    }

    override fun compareTo(other: MatchMinute): Int =
        compareValuesBy(this, other, { it.minute }, { it.addedMinute ?: 0 })

    override fun toString(): String = if (addedMinute == null) "$minute'" else "$minute+$addedMinute'"
}
