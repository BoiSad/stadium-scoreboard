package pl.stadiumscoreboard.sponsors.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.util.UUID

private fun aSponsor(name: String, position: Int = 0, active: Boolean = true) = Sponsor(
    id = UUID.randomUUID(),
    name = name,
    imagePath = "sponsors/${name.lowercase()}.png",
    displaySeconds = 10,
    position = position,
    active = active,
)

class SponsorSpec : FunSpec({

    context("sponsor validation") {
        test("a blank name is rejected") {
            shouldThrow<InvalidSponsorException> { aSponsor(name = " ") }
        }

        test("display time must be positive") {
            shouldThrow<InvalidSponsorException> { aSponsor(name = "Orlen").copy(displaySeconds = 0) }
        }

        test("position must not be negative") {
            shouldThrow<InvalidSponsorException> { aSponsor(name = "Orlen", position = -1) }
        }
    }

    context("active sponsors in display order") {
        test("an empty list gives an empty list") {
            activeSponsorsInDisplayOrder(emptyList()).shouldBeEmpty()
        }

        test("inactive sponsors are skipped") {
            val sponsors = listOf(
                aSponsor(name = "Orlen"),
                aSponsor(name = "PZU", active = false),
            )

            activeSponsorsInDisplayOrder(sponsors).map { it.name } shouldBe listOf("Orlen")
        }

        test("sponsors are sorted by position") {
            val sponsors = listOf(
                aSponsor(name = "A", position = 3),
                aSponsor(name = "B", position = 1),
                aSponsor(name = "C", position = 2),
            )

            activeSponsorsInDisplayOrder(sponsors).map { it.name } shouldBe listOf("B", "C", "A")
        }

        test("name decides for equal positions") {
            val sponsors = listOf(
                aSponsor(name = "Żabka", position = 1),
                aSponsor(name = "Allegro", position = 1),
                aSponsor(name = "Orlen", position = 0),
            )

            activeSponsorsInDisplayOrder(sponsors).map { it.name } shouldBe listOf("Orlen", "Allegro", "Żabka")
        }

        test("the original list is not changed") {
            val sponsors = listOf(aSponsor(name = "B", position = 2), aSponsor(name = "A", position = 1))

            activeSponsorsInDisplayOrder(sponsors)

            sponsors.map { it.name } shouldBe listOf("B", "A")
        }
    }
})
