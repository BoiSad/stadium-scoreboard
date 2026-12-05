package pl.stadiumscoreboard.matches.application

import org.springframework.stereotype.Service
import pl.stadiumscoreboard.common.application.ResultPage
import pl.stadiumscoreboard.matches.domain.Goal
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.MatchEvent
import pl.stadiumscoreboard.matches.domain.TeamSide
import pl.stadiumscoreboard.matches.domain.displayTime
import pl.stadiumscoreboard.matches.domain.score
import java.time.Clock
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

/**
 * Match use cases. The service knows neither HTTP nor the database: it receives ports and a [Clock] through
 * its constructor, and Spring injects their implementations. It reads "now" once per operation and passes it down.
 */
@Service
class MatchService(
    private val matches: MatchRepository,
    private val events: MatchEventRepository,
    private val clock: Clock,
) {
    private val matchLocks = ConcurrentHashMap<UUID, Any>()

    fun create(homeTeam: String, awayTeam: String, kickoffAt: Instant, periodLength: Duration): MatchView {
        val match = Match(
            id = UUID.randomUUID(),
            homeTeam = homeTeam.trim(),
            awayTeam = awayTeam.trim(),
            kickoffAt = kickoffAt,
            periodLength = periodLength,
        )
        return view(matches.save(match), clock.instant())
    }

    fun list(page: Int, size: Int): ResultPage<MatchView> {
        val now = clock.instant()
        return matches.findPage(page, size).map { view(it, now) }
    }

    fun get(matchId: UUID): MatchView = view(findMatch(matchId), clock.instant())

    fun startPeriod(matchId: UUID): MatchView = change(matchId) { match, now -> match.startPeriod(now) }

    fun endPeriod(matchId: UUID): MatchView = change(matchId) { match, now -> match.endPeriod(now) }

    /**
     * Records a goal with an `id` assigned by the client. Repeating the same request (e.g. after a dropped
     * connection or a double click) returns the previously stored goal instead of adding a second one.
     */
    fun recordGoal(matchId: UUID, eventId: UUID, team: TeamSide): RecordedGoal = exclusively(matchId) {
        val match = findMatch(matchId)
        events.findById(eventId)?.let { existing -> return@exclusively sameGoalOrConflict(existing, matchId, team) }

        val goal = match.scoreGoal(eventId, team, clock.instant())
        val existing = events.saveIfAbsent(goal) ?: return@exclusively RecordedGoal(goal, created = true)
        sameGoalOrConflict(existing, matchId, team)
    }

    private fun change(matchId: UUID, operation: (Match, Instant) -> Match): MatchView = exclusively(matchId) {
        val now = clock.instant()
        val changed = operation(findMatch(matchId), now)
        view(matches.save(changed), now)
    }

    /**
     * Runs read → check → write for one match as a single step, so e.g. a goal can't be stored using a stale
     * "first half" status while another request is ending the half. Works within one application instance;
     * with a database this becomes optimistic locking on the match version.
     */
    private fun <T> exclusively(matchId: UUID, operation: () -> T): T =
        synchronized(matchLocks.computeIfAbsent(matchId) { Any() }) { operation() }

    private fun sameGoalOrConflict(existing: MatchEvent, matchId: UUID, team: TeamSide): RecordedGoal {
        if (existing is Goal && existing.matchId == matchId && existing.team == team) {
            return RecordedGoal(existing, created = false)
        }
        throw EventIdConflictException(existing.id)
    }

    private fun findMatch(matchId: UUID): Match = matches.findById(matchId) ?: throw MatchNotFoundException(matchId)

    private fun view(match: Match, now: Instant) = MatchView(
        match = match,
        score = score(events.findByMatchId(match.id)),
        displayTime = displayTime(match, now),
        calculatedAt = now,
    )
}
