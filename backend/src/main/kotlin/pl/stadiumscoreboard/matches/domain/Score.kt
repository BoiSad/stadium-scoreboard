package pl.stadiumscoreboard.matches.domain

data class Score(val home: Int, val away: Int) {

    override fun toString(): String = "$home:$away"

    companion object {
        val ZERO = Score(home = 0, away = 0)
    }
}

/**
 * Calculates the score from the match events. A goal reversed by a [GoalReversal] does not count.
 *
 * Events are stored only after validation, so an inconsistent list (reversing a missing goal,
 * reversing a goal twice, a reversal for the other team) means a bug in the system.
 * In that case we throw instead of silently showing a wrong score on the screen.
 */
fun score(events: List<MatchEvent>): Score {
    val goalsById = events.filterIsInstance<Goal>().associateBy { it.id }
    val reversals = events.filterIsInstance<GoalReversal>()

    reversals.forEach { reversal -> checkReversalMatchesGoal(reversal, goalsById[reversal.reversedGoalId]) }
    checkNoGoalReversedTwice(reversals)

    val reversedGoalIds = reversals.map { it.reversedGoalId }.toSet()
    val countedGoals = goalsById.values.filterNot { it.id in reversedGoalIds }

    return Score(
        home = countedGoals.count { it.team == TeamSide.HOME },
        away = countedGoals.count { it.team == TeamSide.AWAY },
    )
}

private fun checkReversalMatchesGoal(reversal: GoalReversal, reversedGoal: Goal?) {
    if (reversedGoal == null) {
        throw InconsistentMatchEventsException(
            "Reversal ${reversal.id} points to goal ${reversal.reversedGoalId}, which does not exist in this match",
        )
    }
    if (reversedGoal.team != reversal.team) {
        throw InconsistentMatchEventsException(
            "Reversal ${reversal.id} is for ${reversal.team}, but goal ${reversedGoal.id} was scored by ${reversedGoal.team}",
        )
    }
}

private fun checkNoGoalReversedTwice(reversals: List<GoalReversal>) {
    val goalIdsReversedTwice = reversals
        .groupingBy { it.reversedGoalId }
        .eachCount()
        .filterValues { it > 1 }
        .keys

    if (goalIdsReversedTwice.isNotEmpty()) {
        throw InconsistentMatchEventsException("Goals reversed more than once: ${goalIdsReversedTwice.joinToString()}")
    }
}
