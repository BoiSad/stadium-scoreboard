package pl.stadiumscoreboard.matches.domain

import java.time.Instant
import java.util.UUID

val MATCH_ID: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")
val KICKOFF: Instant = Instant.parse("2026-12-06T17:00:00Z")

/** A match in the given status. During a half the clock runs from [KICKOFF]. */
fun aMatch(status: MatchStatus = MatchStatus.SCHEDULED): Match = Match(
    id = MATCH_ID,
    homeTeam = "Crasnovia Krasne",
    awayTeam = "Goście",
    kickoffAt = KICKOFF,
    status = status,
    clock = if (status.isInPlay) MatchClock.startedAt(KICKOFF) else MatchClock.STOPPED,
)

fun goal(team: TeamSide, id: UUID = UUID.randomUUID()): Goal = Goal(
    id = id,
    matchId = MATCH_ID,
    team = team,
    occurredAt = KICKOFF,
    matchMinute = MatchMinute(10),
)

fun reversalOf(goal: Goal, team: TeamSide = goal.team): GoalReversal = reversal(goal.id, team)

fun reversal(reversedGoalId: UUID, team: TeamSide): GoalReversal = GoalReversal(
    id = UUID.randomUUID(),
    matchId = MATCH_ID,
    team = team,
    occurredAt = KICKOFF,
    matchMinute = MatchMinute(12),
    reversedGoalId = reversedGoalId,
)
