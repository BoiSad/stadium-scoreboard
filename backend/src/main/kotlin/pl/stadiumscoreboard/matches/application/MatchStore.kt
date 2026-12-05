package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.common.application.ResultPage
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.MatchEvent
import java.util.UUID

/**
 * Outbound port: everything the match use cases need to store and read matches and their events.
 *
 * The service depends only on this interface. Today it is implemented in memory
 * (`adapter.outbound.persistence.InMemoryMatchStore`); from stage 6 a database adapter
 * implements the same interface and the service does not change.
 */
interface MatchStore {
    fun save(match: Match): Match
    fun findById(id: UUID): Match?

    /** Matches ordered by kickoff, earliest first. */
    fun findPage(page: Int, size: Int): ResultPage<Match>

    /** Stores the event if its `id` is new. If the `id` already exists, returns the previously stored event. */
    fun saveEventIfAbsent(event: MatchEvent): MatchEvent?
    fun findEventById(id: UUID): MatchEvent?
    fun findEventsByMatchId(matchId: UUID): List<MatchEvent>

    /**
     * Runs [operation] so that no other change to the same match interleaves with it (read → check → write
     * as one step). In memory this is a per-match lock; with a database it becomes optimistic locking.
     */
    fun <T> exclusively(matchId: UUID, operation: () -> T): T
}
