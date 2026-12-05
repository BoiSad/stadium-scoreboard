package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.common.application.ResultPage
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.MatchEvent
import java.util.UUID

/**
 * Outbound ports: what the service needs from the outside world.
 * Implementations (adapters) live in `adapter.outbound.persistence`: in memory for now, in a database from stage 6.
 */
interface MatchRepository {
    fun save(match: Match): Match
    fun findById(id: UUID): Match?

    /** Matches ordered by kickoff, earliest first. */
    fun findPage(page: Int, size: Int): ResultPage<Match>
}

interface MatchEventRepository {
    /** Stores the event if its `id` is new. If the `id` already exists, returns the previously stored event. */
    fun saveIfAbsent(event: MatchEvent): MatchEvent?
    fun findById(id: UUID): MatchEvent?
    fun findByMatchId(matchId: UUID): List<MatchEvent>
}
