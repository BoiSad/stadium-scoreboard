package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.matches.domain.Goal
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.Score
import java.time.Instant

/** Stan meczu w konkretnej chwili: mecz, wynik ze zdarzeń i czas do wyświetlenia. */
data class MatchView(
    val match: Match,
    val score: Score,
    val displayTime: String,
    val calculatedAt: Instant,
)

data class RecordedGoal(
    val goal: Goal,
    /** `false`, gdy klient ponowił to samo żądanie i gol był już zapisany. */
    val created: Boolean,
)
