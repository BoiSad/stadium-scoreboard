package pl.stadiumscoreboard.display.adapter.outbound.hardware

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import pl.stadiumscoreboard.display.application.ScoreboardHardware
import pl.stadiumscoreboard.display.domain.ScoreboardState

/** Placeholder until real hardware exists: accepts every state and only logs it at debug level. */
@Component
class NoOpScoreboardHardware : ScoreboardHardware {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(state: ScoreboardState) {
        log.debug("Scoreboard hardware not connected, skipping state: {}", state)
    }
}
