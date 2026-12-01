package pl.stadiumscoreboard.matches.domain

import java.time.Instant
import java.util.UUID

/**
 * Something that happened in a match. Events are never deleted: a mistake is fixed by a new event (a reversal).
 * The `id` is assigned by the client, so sending the same event again does not create a duplicate goal.
 */
sealed interface MatchEvent {
    val id: UUID
    val matchId: UUID
    val team: TeamSide
    val occurredAt: Instant
    val matchMinute: MatchMinute
}

data class Goal(
    override val id: UUID,
    override val matchId: UUID,
    override val team: TeamSide,
    override val occurredAt: Instant,
    override val matchMinute: MatchMinute,
) : MatchEvent

data class GoalReversal(
    override val id: UUID,
    override val matchId: UUID,
    override val team: TeamSide,
    override val occurredAt: Instant,
    override val matchMinute: MatchMinute,
    val reversedGoalId: UUID,
) : MatchEvent
