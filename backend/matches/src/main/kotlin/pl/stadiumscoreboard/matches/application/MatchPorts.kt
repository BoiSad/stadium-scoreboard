package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.common.application.ResultPage
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.MatchEvent
import java.util.UUID

/**
 * Porty wyjściowe: czego serwis potrzebuje od świata zewnętrznego.
 * Implementacje (adaptery) są w `adapter.outbound.persistence`: teraz w pamięci, od etapu 6 w bazie.
 */
interface MatchRepository {
    fun save(match: Match): Match
    fun findById(id: UUID): Match?

    /** Mecze posortowane od najwcześniejszego rozpoczęcia. */
    fun findPage(page: Int, size: Int): ResultPage<Match>
}

interface MatchEventRepository {
    /** Zapisuje zdarzenie, jeśli jego `id` jest nowe. Gdy `id` już istnieje, zwraca zapisane wcześniej zdarzenie. */
    fun saveIfAbsent(event: MatchEvent): MatchEvent?
    fun findById(id: UUID): MatchEvent?
    fun findByMatchId(matchId: UUID): List<MatchEvent>
}
