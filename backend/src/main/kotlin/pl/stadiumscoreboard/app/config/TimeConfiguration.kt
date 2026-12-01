package pl.stadiumscoreboard.app.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class TimeConfiguration {

    /** Jedno źródło „teraz” dla całej aplikacji. W testach podmieniamy je na zegar sterowany przez test. */
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
