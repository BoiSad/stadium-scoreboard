package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class MatchMinuteSpec : FunSpec({

    context("display format") {
        test("regular time") { MatchMinute(23).toString() shouldBe "23'" }
        test("added time of the first half") { MatchMinute(45, addedMinute = 2).toString() shouldBe "45+2'" }
        test("added time of the second half") { MatchMinute(90, addedMinute = 3).toString() shouldBe "90+3'" }
    }

    test("45+2 is not the same as 47") {
        MatchMinute(45, addedMinute = 2) shouldNotBe MatchMinute(47)
    }

    test("minutes are ordered like in a match: 45 < 45+1 < 45+2 < 46") {
        val shuffled = listOf(MatchMinute(46), MatchMinute(45, 2), MatchMinute(45), MatchMinute(45, 1))

        shuffled.sorted() shouldBe listOf(MatchMinute(45), MatchMinute(45, 1), MatchMinute(45, 2), MatchMinute(46))
    }

    context("validation") {
        test("minute must be at least 1") {
            shouldThrow<InvalidMatchException> { MatchMinute(0) }
        }

        test("added minute must be at least 1") {
            shouldThrow<InvalidMatchException> { MatchMinute(45, addedMinute = 0) }
        }
    }
})
