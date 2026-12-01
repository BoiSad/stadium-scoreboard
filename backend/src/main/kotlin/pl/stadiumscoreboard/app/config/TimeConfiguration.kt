package pl.stadiumscoreboard.app.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class TimeConfiguration {

    /** The single source of "now" for the whole application. Tests replace it with a clock controlled by the test. */
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
