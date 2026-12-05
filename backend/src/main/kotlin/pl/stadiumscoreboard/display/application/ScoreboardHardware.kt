package pl.stadiumscoreboard.display.application

import pl.stadiumscoreboard.display.domain.ScoreboardState

/**
 * Outbound port to the physical scoreboard (LED panels, a dedicated scoreboard controller).
 * Hardware integration is out of MVP scope: today the only adapter does nothing.
 * A real controller becomes another adapter of this interface — nothing else has to change.
 */
fun interface ScoreboardHardware {
    fun publish(state: ScoreboardState)
}
