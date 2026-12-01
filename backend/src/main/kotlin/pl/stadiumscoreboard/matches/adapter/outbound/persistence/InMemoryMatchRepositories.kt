package pl.stadiumscoreboard.matches.adapter.outbound.persistence

import org.springframework.stereotype.Repository
import pl.stadiumscoreboard.common.application.ResultPage
import pl.stadiumscoreboard.matches.application.MatchEventRepository
import pl.stadiumscoreboard.matches.application.MatchRepository
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.MatchEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory storage: data is lost when the application restarts. Good enough until there is a database (stage 6).
 * [ConcurrentHashMap] lets several HTTP requests be handled safely at the same time.
 */
@Repository
class InMemoryMatchRepository : MatchRepository {
    private val matches = ConcurrentHashMap<UUID, Match>()

    override fun save(match: Match): Match {
        matches[match.id] = match
        return match
    }

    override fun findById(id: UUID): Match? = matches[id]

    override fun findPage(page: Int, size: Int): ResultPage<Match> {
        val sorted = matches.values.sortedWith(compareBy(Match::kickoffAt, Match::id))
        val items = sorted.drop(page * size).take(size)
        return ResultPage(items = items, page = page, size = size, totalItems = sorted.size.toLong())
    }
}

@Repository
class InMemoryMatchEventRepository : MatchEventRepository {
    private val events = ConcurrentHashMap<UUID, MatchEvent>()

    override fun saveIfAbsent(event: MatchEvent): MatchEvent? = events.putIfAbsent(event.id, event)

    override fun findById(id: UUID): MatchEvent? = events[id]

    override fun findByMatchId(matchId: UUID): List<MatchEvent> =
        events.values.filter { it.matchId == matchId }.sortedBy { it.occurredAt }
}
