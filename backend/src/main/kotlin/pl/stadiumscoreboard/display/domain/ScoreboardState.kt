package pl.stadiumscoreboard.display.domain

/**
 * What the physical scoreboard shows. Deliberately made of plain values, so a hardware adapter
 * (e.g. an LED controller) depends only on this type and knows nothing about matches.
 */
data class ScoreboardState(
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: Int,
    val awayScore: Int,
    val clock: String,
    val matchStatus: String,
)
