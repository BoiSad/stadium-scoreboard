package pl.stadiumscoreboard.common.domain

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.Instant
import java.time.LocalDateTime

class StadiumTimeSpec : FunSpec({

    test("in winter Poland is 1 hour ahead of UTC") {
        Instant.parse("2026-12-06T17:00:00Z").atStadium().toLocalDateTime() shouldBe
            LocalDateTime.parse("2026-12-06T18:00:00")
    }

    test("in summer Poland is 2 hours ahead of UTC") {
        Instant.parse("2026-07-04T16:00:00Z").atStadium().toLocalDateTime() shouldBe
            LocalDateTime.parse("2026-07-04T18:00:00")
    }

    test("on the night of the switch to winter time 02:30 happens twice") {
        // On 25.10.2026 at 03:00 summer time clocks go back to 02:00.
        val firstTwoThirty = Instant.parse("2026-10-25T00:30:00Z").atStadium()
        val secondTwoThirty = Instant.parse("2026-10-25T01:30:00Z").atStadium()

        firstTwoThirty.toLocalDateTime() shouldBe secondTwoThirty.toLocalDateTime()
        firstTwoThirty.toInstant() shouldNotBe secondTwoThirty.toInstant()
    }

    test("on the night of the switch to summer time 02:00–02:59 does not exist") {
        // On 29.03.2026 at 02:00 winter time clocks jump forward to 03:00.
        val nonExistent = LocalDateTime.parse("2026-03-29T02:30:00")

        nonExistent.atZone(STADIUM_ZONE).toLocalDateTime() shouldBe LocalDateTime.parse("2026-03-29T03:30:00")
    }
})
