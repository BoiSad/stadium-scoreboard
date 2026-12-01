package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.matches.domain.Goal
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.Score
import java.time.Instant

/** The state of a match at a given moment: the match, the score from events and the time to display. */
data class MatchView(
    val match: Match,
    val score: Score,
    val displayTime: String,
    val calculatedAt: Instant,
)

data class RecordedGoal(
    val goal: Goal,
    /** `false` when the client repeated the same request and the goal was already stored. */
    val created: Boolean,
)
