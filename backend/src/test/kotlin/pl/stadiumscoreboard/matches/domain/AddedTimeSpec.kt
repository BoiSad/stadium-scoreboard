package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class AddedTimeSpec : FunSpec({

    test("nothing is announced at first") {
        AddedTime.NONE[Period.FIRST_HALF].shouldBeNull()
        AddedTime.NONE[Period.SECOND_HALF].shouldBeNull()
    }

    test("announcing for one half keeps the other one") {
        val addedTime = AddedTime.NONE.with(Period.FIRST_HALF, 2).with(Period.SECOND_HALF, 5)

        addedTime shouldBe AddedTime(firstHalf = 2, secondHalf = 5)
    }

    test("with returns a new value and leaves the original unchanged") {
        val original = AddedTime(firstHalf = 2)

        original.with(Period.FIRST_HALF, 4)

        original[Period.FIRST_HALF] shouldBe 2
    }

    listOf(-1, 16).forEach { minutes ->
        test("$minutes min is rejected even when passed to the constructor directly") {
            shouldThrow<InvalidAddedTimeException> { AddedTime(secondHalf = minutes) }
        }
    }
})
