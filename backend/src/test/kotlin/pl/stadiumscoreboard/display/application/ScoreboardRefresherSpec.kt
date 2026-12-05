package pl.stadiumscoreboard.display.application

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import pl.stadiumscoreboard.display.domain.ScoreboardState
import pl.stadiumscoreboard.matches.application.MatchChanged
import pl.stadiumscoreboard.matches.application.MatchView
import pl.stadiumscoreboard.matches.domain.Match
import pl.stadiumscoreboard.matches.domain.MatchStatus
import pl.stadiumscoreboard.matches.domain.Score
import java.time.Instant
import java.util.UUID

class ScoreboardRefresherSpec : FunSpec({

    test("a match change is sent to the scoreboard hardware as a scoreboard state") {
        val published = mutableListOf<ScoreboardState>()
        val refresher = ScoreboardRefresher { published += it }
        val now = Instant.parse("2027-03-17T17:23:07Z")
        val match = Match(
            id = UUID.randomUUID(),
            homeTeam = "Crasnovia Krasne",
            awayTeam = "Goście",
            kickoffAt = now,
            status = MatchStatus.HALF_TIME,
        )

        refresher.onMatchChanged(MatchChanged(MatchView(match, Score(home = 2, away = 1), "45:00", now)))

        published shouldBe listOf(
            ScoreboardState(
                homeTeam = "Crasnovia Krasne",
                awayTeam = "Goście",
                homeScore = 2,
                awayScore = 1,
                clock = "45:00",
                matchStatus = "HALF_TIME",
            ),
        )
    }
})
