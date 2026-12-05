package pl.stadiumscoreboard.matches.application

/**
 * Outbound port: tells the rest of the system that a match changed, so e.g. the screen and the scoreboard
 * hardware can refresh. The match use cases don't know who listens.
 */
fun interface MatchChangePublisher {
    fun matchChanged(change: MatchChanged)
}

/** A match changed; [view] is its state right after the change. */
data class MatchChanged(val view: MatchView)
