package pl.stadiumscoreboard.matches.domain

/**
 * Added time announced for each half, in minutes; `null` means not announced yet.
 * Plain `Int` fields make it immutable by construction, unlike a `Map` that could be a mutable one in disguise.
 */
data class AddedTime(val firstHalf: Int? = null, val secondHalf: Int? = null) {
    init {
        listOfNotNull(firstHalf, secondHalf).forEach { minutes ->
            if (minutes !in RANGE) {
                throw InvalidAddedTimeException("Added time must be within $RANGE minutes, was: $minutes")
            }
        }
    }

    operator fun get(period: Period): Int? = when (period) {
        Period.FIRST_HALF -> firstHalf
        Period.SECOND_HALF -> secondHalf
    }

    fun with(period: Period, minutes: Int): AddedTime = when (period) {
        Period.FIRST_HALF -> copy(firstHalf = minutes)
        Period.SECOND_HALF -> copy(secondHalf = minutes)
    }

    companion object {
        val NONE = AddedTime()
        val RANGE: IntRange = 0..15
    }
}
