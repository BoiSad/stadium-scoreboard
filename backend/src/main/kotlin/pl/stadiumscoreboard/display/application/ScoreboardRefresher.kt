package pl.stadiumscoreboard.display.application

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import pl.stadiumscoreboard.display.domain.ScoreboardState
import pl.stadiumscoreboard.matches.application.MatchChanged
import pl.stadiumscoreboard.matches.application.MatchView

/** Sends the new state to the scoreboard hardware whenever a match changes. */
@Component
class ScoreboardRefresher(private val hardware: ScoreboardHardware) {

    @EventListener
    fun onMatchChanged(change: MatchChanged) {
        hardware.publish(scoreboardStateOf(change.view))
    }
}

fun scoreboardStateOf(view: MatchView) = ScoreboardState(
    homeTeam = view.match.homeTeam,
    awayTeam = view.match.awayTeam,
    homeScore = view.score.home,
    awayScore = view.score.away,
    clock = view.displayTime,
    matchStatus = view.match.status.name,
)
