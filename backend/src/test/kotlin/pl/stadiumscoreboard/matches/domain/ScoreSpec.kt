package pl.stadiumscoreboard.matches.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import pl.stadiumscoreboard.matches.domain.TeamSide.AWAY
import pl.stadiumscoreboard.matches.domain.TeamSide.HOME
import java.util.UUID

class ScoreSpec : FunSpec({

    test("no events means 0:0") {
        score(emptyList()) shouldBe Score.ZERO
    }

    test("goals count for the right teams") {
        val events = listOf(goal(HOME), goal(AWAY), goal(HOME))

        score(events) shouldBe Score(home = 2, away = 1)
    }

    test("score is displayed as home:away") {
        Score(home = 2, away = 1).toString() shouldBe "2:1"
    }

    test("a reversed goal does not count") {
        val disallowed = goal(HOME)
        val events = listOf(goal(AWAY), disallowed, reversalOf(disallowed))

        score(events) shouldBe Score(home = 0, away = 1)
    }

    test("reversing one goal does not affect the team's other goals") {
        val first = goal(HOME)
        val second = goal(HOME)

        score(listOf(first, second, reversalOf(second))) shouldBe Score(home = 1, away = 0)
    }

    test("the same goal sent twice (same id) counts once") {
        val goal = goal(HOME)

        score(listOf(goal, goal)) shouldBe Score(home = 1, away = 0)
    }

    test("the same reversal sent twice (same id) counts once") {
        val goal = goal(HOME)
        val reversal = reversalOf(goal)

        score(listOf(goal, goal(AWAY), reversal, reversal)) shouldBe Score(home = 0, away = 1)
    }

    test("two different events with the same id mean inconsistent events") {
        val sharedId = UUID.randomUUID()

        shouldThrow<InconsistentMatchEventsException> { score(listOf(goal(HOME, sharedId), goal(AWAY, sharedId))) }
    }

    test("events of different matches mean inconsistent events") {
        val goalInAnotherMatch = goal(HOME).copy(matchId = UUID.randomUUID())

        shouldThrow<InconsistentMatchEventsException> { score(listOf(goal(AWAY), goalInAnotherMatch)) }
    }

    test("a reversal from another match cannot cancel a goal") {
        val goal = goal(HOME)
        val reversalInAnotherMatch = reversalOf(goal).copy(matchId = UUID.randomUUID())

        shouldThrow<InconsistentMatchEventsException> { score(listOf(goal, reversalInAnotherMatch)) }
    }

    test("reversing a missing goal means inconsistent events") {
        val events = listOf(goal(HOME), reversal(reversedGoalId = UUID.randomUUID(), team = HOME))

        shouldThrow<InconsistentMatchEventsException> { score(events) }
    }

    test("reversing the same goal twice means inconsistent events") {
        val goal = goal(AWAY)
        val events = listOf(goal, reversalOf(goal), reversalOf(goal))

        shouldThrow<InconsistentMatchEventsException> { score(events) }
    }

    test("a reversal cannot be reversed") {
        val goal = goal(HOME)
        val reversal = reversalOf(goal)
        val events = listOf(goal, reversal, reversal(reversedGoalId = reversal.id, team = HOME))

        shouldThrow<InconsistentMatchEventsException> { score(events) }
    }

    test("a reversal for the other team than the goal's means inconsistent events") {
        val goal = goal(HOME)

        shouldThrow<InconsistentMatchEventsException> { score(listOf(goal, reversalOf(goal, team = AWAY))) }
    }
})
