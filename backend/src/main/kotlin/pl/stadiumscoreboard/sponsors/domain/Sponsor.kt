package pl.stadiumscoreboard.sponsors.domain

import pl.stadiumscoreboard.common.domain.InvalidValueException
import java.util.UUID

data class Sponsor(
    val id: UUID,
    val name: String,
    val imagePath: String,
    val displaySeconds: Int,
    val position: Int,
    val active: Boolean,
) {
    init {
        if (name.isBlank()) {
            throw InvalidSponsorException("Sponsor name must not be blank")
        }
        if (displaySeconds <= 0) {
            throw InvalidSponsorException("Display time must be positive, was: $displaySeconds s")
        }
        if (position < 0) {
            throw InvalidSponsorException("Position must not be negative, was: $position")
        }
    }
}

class InvalidSponsorException(message: String) : InvalidValueException(message)

/** Sponsors for the screen rotation: active only, ordered by position, then by name for equal positions. */
fun activeSponsorsInDisplayOrder(sponsors: List<Sponsor>): List<Sponsor> =
    sponsors
        .filter { it.active }
        .sortedWith(compareBy(Sponsor::position, Sponsor::name))
