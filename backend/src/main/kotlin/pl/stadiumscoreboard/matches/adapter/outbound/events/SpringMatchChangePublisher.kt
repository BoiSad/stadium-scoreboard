package pl.stadiumscoreboard.matches.adapter.outbound.events

import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import pl.stadiumscoreboard.matches.application.MatchChangePublisher
import pl.stadiumscoreboard.matches.application.MatchChanged

/** Publishes match changes as Spring application events; listeners subscribe with `@EventListener`. */
@Component
class SpringMatchChangePublisher(private val events: ApplicationEventPublisher) : MatchChangePublisher {
    override fun matchChanged(change: MatchChanged) = events.publishEvent(change)
}
