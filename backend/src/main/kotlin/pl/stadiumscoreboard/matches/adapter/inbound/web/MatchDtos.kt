package pl.stadiumscoreboard.matches.adapter.inbound.web

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import pl.stadiumscoreboard.common.application.ResultPage
import pl.stadiumscoreboard.matches.application.MatchView
import pl.stadiumscoreboard.matches.domain.Goal
import pl.stadiumscoreboard.matches.domain.MatchMinute
import pl.stadiumscoreboard.matches.domain.MatchStatus
import pl.stadiumscoreboard.matches.domain.TeamSide
import java.time.Instant
import java.util.UUID

/*
 * The API contract is separate from the domain: renaming a field in the domain doesn't change the JSON,
 * and the JSON contains only the data we want to expose.
 */

data class CreateMatchRequest(
    @field:NotBlank @field:Size(max = 100)
    val homeTeam: String,
    @field:NotBlank @field:Size(max = 100)
    val awayTeam: String,
    val kickoffAt: Instant,
    @field:Min(1) @field:Max(60)
    val periodLengthMinutes: Int = 45,
)

data class RecordGoalRequest(
    /** Assigned by the client (e.g. `crypto.randomUUID()`), so repeating the request does not add a second goal. */
    val id: UUID,
    val team: TeamSide,
)

data class MatchResponse(
    val id: UUID,
    val homeTeam: String,
    val awayTeam: String,
    val kickoffAt: Instant,
    val periodLengthMinutes: Long,
    val status: MatchStatus,
    val score: ScoreResponse,
    val clock: ClockResponse,
    val addedTime: AddedTimeResponse,
) {
    companion object {
        fun from(view: MatchView): MatchResponse {
            val match = view.match
            return MatchResponse(
                id = match.id,
                homeTeam = match.homeTeam,
                awayTeam = match.awayTeam,
                kickoffAt = match.kickoffAt,
                periodLengthMinutes = match.periodLength.inWholeMinutes,
                status = match.status,
                score = ScoreResponse(home = view.score.home, away = view.score.away),
                clock = ClockResponse(
                    running = match.clock.running,
                    displayTime = view.displayTime,
                    elapsedSeconds = match.clock.elapsed(view.calculatedAt).inWholeSeconds,
                    calculatedAt = view.calculatedAt,
                ),
                addedTime = AddedTimeResponse(match.addedTime.firstHalf, match.addedTime.secondHalf),
            )
        }
    }
}

data class ScoreResponse(val home: Int, val away: Int)

/** Announced added time in minutes per half; `null` until announced. */
data class AddedTimeResponse(val firstHalf: Int?, val secondHalf: Int?)

data class ClockResponse(
    val running: Boolean,
    val displayTime: String,
    val elapsedSeconds: Long,
    val calculatedAt: Instant,
)

data class GoalResponse(
    val id: UUID,
    val matchId: UUID,
    val team: TeamSide,
    val matchMinute: MatchMinuteResponse,
    val occurredAt: Instant,
) {
    companion object {
        fun from(goal: Goal) = GoalResponse(
            id = goal.id,
            matchId = goal.matchId,
            team = goal.team,
            matchMinute = MatchMinuteResponse.from(goal.matchMinute),
            occurredAt = goal.occurredAt,
        )
    }
}

/** The minute as numbers for clients that sort or compare, plus a ready-to-show text (`45+2'`). */
data class MatchMinuteResponse(
    val minute: Int,
    val addedMinute: Int?,
    val display: String,
) {
    companion object {
        fun from(minute: MatchMinute) = MatchMinuteResponse(
            minute = minute.minute,
            addedMinute = minute.addedMinute,
            display = minute.toString(),
        )
    }
}

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Long,
) {
    companion object {
        fun <T> from(page: ResultPage<T>) = PageResponse(
            items = page.items,
            page = page.page,
            size = page.size,
            totalItems = page.totalItems,
            totalPages = page.totalPages,
        )
    }
}
