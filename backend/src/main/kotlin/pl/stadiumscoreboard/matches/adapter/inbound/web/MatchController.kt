package pl.stadiumscoreboard.matches.adapter.inbound.web

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.support.ServletUriComponentsBuilder
import pl.stadiumscoreboard.matches.application.MatchService
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

@RestController
@RequestMapping("/api/matches")
class MatchController(private val matchService: MatchService) {

    @PostMapping
    fun create(@Valid @RequestBody request: CreateMatchRequest): ResponseEntity<MatchResponse> {
        val created = matchService.create(
            homeTeam = request.homeTeam,
            awayTeam = request.awayTeam,
            kickoffAt = request.kickoffAt,
            periodLength = request.periodLengthMinutes.minutes,
        )
        val location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.match.id)
            .toUri()
        return ResponseEntity.created(location).body(MatchResponse.from(created))
    }

    @GetMapping
    fun list(
        @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): PageResponse<MatchResponse> = PageResponse.from(matchService.list(page, size).map(MatchResponse::from))

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID): MatchResponse = MatchResponse.from(matchService.get(id))

    @PostMapping("/{id}/start-period")
    fun startPeriod(@PathVariable id: UUID): MatchResponse = MatchResponse.from(matchService.startPeriod(id))

    @PostMapping("/{id}/end-period")
    fun endPeriod(@PathVariable id: UUID): MatchResponse = MatchResponse.from(matchService.endPeriod(id))

    /** 201 for a new goal, 200 when the client repeated the same request (the goal was already stored). */
    @PostMapping("/{id}/events")
    fun recordGoal(@PathVariable id: UUID, @RequestBody request: RecordGoalRequest): ResponseEntity<GoalResponse> {
        val recorded = matchService.recordGoal(matchId = id, eventId = request.id, team = request.team)
        val status = if (recorded.created) HttpStatus.CREATED else HttpStatus.OK
        return ResponseEntity.status(status).body(GoalResponse.from(recorded.goal))
    }
}
