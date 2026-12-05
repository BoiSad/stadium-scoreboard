package pl.stadiumscoreboard.app

import io.kotest.core.extensions.ApplyExtension
import io.kotest.core.spec.style.FunSpec
import io.kotest.extensions.spring.SpringExtension
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import pl.stadiumscoreboard.display.application.ScoreboardHardware
import pl.stadiumscoreboard.display.domain.ScoreboardState
import pl.stadiumscoreboard.matches.domain.MutableClock
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val TEST_START: Instant = Instant.parse("2026-12-06T17:00:00Z")

@TestConfiguration
class TestClockConfiguration {
    @Bean
    @Primary
    fun testClock(): MutableClock = MutableClock(TEST_START)

    @Bean
    @Primary
    fun recordingScoreboardHardware(): RecordingScoreboardHardware = RecordingScoreboardHardware()
}

/** Stands in for real scoreboard hardware and remembers every state it was sent. */
class RecordingScoreboardHardware : ScoreboardHardware {
    val published: MutableList<ScoreboardState> = CopyOnWriteArrayList()

    override fun publish(state: ScoreboardState) {
        published += state
    }
}

/** Tests of the whole API: a real Spring context, HTTP requests through MockMvc, time controlled by the test. */
@SpringBootTest
@Import(TestClockConfiguration::class)
@ApplyExtension(SpringExtension::class)
class MatchApiSpec : FunSpec() {

    @Autowired
    private lateinit var context: WebApplicationContext

    @Autowired
    private lateinit var time: MutableClock

    @Autowired
    private lateinit var hardware: RecordingScoreboardHardware

    private val mockMvc: MockMvc by lazy { MockMvcBuilders.webAppContextSetup(context).build() }

    private fun createMatch(body: String = """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście","kickoffAt":"2026-12-06T17:00:00Z"}""") =
        mockMvc.post("/api/matches") {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }

    private fun createdMatchId(): String {
        val location = createMatch().andReturn().response.getHeader("Location")!!
        return location.substringAfterLast('/')
    }

    private fun goal(matchId: String, eventId: UUID, team: String): ResultActionsDsl =
        mockMvc.post("/api/matches/$matchId/events") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"id":"$eventId","team":"$team"}"""
        }

    private fun ResultActionsDsl.expectProblem(expectedStatus: Int) = andExpect {
        status { isEqualTo(expectedStatus) }
        content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
    }

    init {
        context("creating a match") {
            test("201 Created with a Location header and the new match state") {
                val result = createMatch().andExpect {
                    status { isCreated() }
                    jsonPath("$.status") { value("SCHEDULED") }
                    jsonPath("$.periodLengthMinutes") { value(45) }
                    jsonPath("$.score.home") { value(0) }
                    jsonPath("$.clock.displayTime") { value("00:00") }
                }.andReturn()

                result.response.getHeader("Location")!! shouldStartWith "http://localhost/api/matches/"
            }

            listOf(
                "blank team name" to """{"homeTeam":" ","awayTeam":"Goście","kickoffAt":"2026-12-06T17:00:00Z"}""",
                "team plays against itself" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"crasnovia krasne","kickoffAt":"2026-12-06T17:00:00Z"}""",
                "missing kickoff time" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście"}""",
                "invalid date" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście","kickoffAt":"tomorrow"}""",
                "0-minute half" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście","kickoffAt":"2026-12-06T17:00:00Z","periodLengthMinutes":0}""",
                "malformed JSON" to """{"homeTeam":""",
            ).forEach { (case, body) ->
                test("400 Bad Request: $case") {
                    createMatch(body).expectProblem(400)
                }
            }
        }

        context("reading") {
            test("details of an existing match") {
                val matchId = createdMatchId()

                mockMvc.get("/api/matches/$matchId").andExpect {
                    status { isOk() }
                    jsonPath("$.id") { value(matchId) }
                    jsonPath("$.homeTeam") { value("Crasnovia Krasne") }
                }
            }

            test("404 Not Found for a missing match") {
                mockMvc.get("/api/matches/${UUID.randomUUID()}").expectProblem(404)
            }

            test("400 Bad Request for an id that is not a UUID") {
                mockMvc.get("/api/matches/abc").expectProblem(400)
            }

            test("list with pagination") {
                repeat(3) { createdMatchId() }

                mockMvc.get("/api/matches?page=0&size=2").andExpect {
                    status { isOk() }
                    jsonPath("$.items.length()") { value(2) }
                    jsonPath("$.page") { value(0) }
                    jsonPath("$.size") { value(2) }
                }
            }

            listOf("size=0", "size=101", "page=-1").forEach { params ->
                test("400 Bad Request for page parameters: $params") {
                    mockMvc.get("/api/matches?$params").expectProblem(400)
                }
            }
        }

        test("a whole match through the API") {
            val matchId = createdMatchId()

            mockMvc.post("/api/matches/$matchId/start-period").andExpect {
                status { isOk() }
                jsonPath("$.status") { value("FIRST_HALF") }
                jsonPath("$.clock.running") { value(true) }
            }
            time.advanceBy(9.minutes)
            goal(matchId, UUID.randomUUID(), "HOME").andExpect {
                status { isCreated() }
                jsonPath("$.matchMinute.minute") { value(10) }
                jsonPath("$.matchMinute.display") { value("10'") }
            }
            time.advanceBy(37.minutes)
            mockMvc.get("/api/matches/$matchId").andExpect {
                jsonPath("$.clock.displayTime") { value("45+2'") }
            }
            mockMvc.post("/api/matches/$matchId/end-period").andExpect { jsonPath("$.status") { value("HALF_TIME") } }
            mockMvc.post("/api/matches/$matchId/start-period").andExpect { jsonPath("$.status") { value("SECOND_HALF") } }
            time.advanceBy(20.minutes)
            goal(matchId, UUID.randomUUID(), "AWAY").andExpect { jsonPath("$.matchMinute.display") { value("66'") } }
            goal(matchId, UUID.randomUUID(), "AWAY")
            time.advanceBy(26.minutes)

            mockMvc.post("/api/matches/$matchId/end-period").andExpect {
                status { isOk() }
                jsonPath("$.status") { value("FINISHED") }
                jsonPath("$.score.home") { value(1) }
                jsonPath("$.score.away") { value(2) }
                jsonPath("$.clock.displayTime") { value("90:00") }
            }
        }

        test("a goal in added time of the first half gets minute 45+2'") {
            val matchId = createdMatchId()
            mockMvc.post("/api/matches/$matchId/start-period")
            time.advanceBy(46.minutes + 30.seconds)

            goal(matchId, UUID.randomUUID(), "HOME").andExpect {
                status { isCreated() }
                jsonPath("$.matchMinute.minute") { value(45) }
                jsonPath("$.matchMinute.addedMinute") { value(2) }
                jsonPath("$.matchMinute.display") { value("45+2'") }
            }
            mockMvc.get("/api/matches/$matchId").andExpect {
                jsonPath("$.status") { value("FIRST_HALF") }
                jsonPath("$.score.home") { value(1) }
            }
        }

        test("after a goal the scoreboard hardware receives the new score") {
            val matchId = createdMatchId()
            mockMvc.post("/api/matches/$matchId/start-period")
            time.advanceBy(12.minutes)

            goal(matchId, UUID.randomUUID(), "HOME")

            hardware.published.last() shouldBe ScoreboardState(
                homeTeam = "Crasnovia Krasne",
                awayTeam = "Goście",
                homeScore = 1,
                awayScore = 0,
                clock = "12:00",
                matchStatus = "FIRST_HALF",
            )
        }

        context("match flow errors") {
            test("409 Conflict: ending a half before the match started") {
                mockMvc.post("/api/matches/${createdMatchId()}/end-period").expectProblem(409)
            }

            test("409 Conflict: a goal before the match started") {
                goal(createdMatchId(), UUID.randomUUID(), "HOME").expectProblem(409)
            }

            test("404 Not Found: starting a half of a missing match") {
                mockMvc.post("/api/matches/${UUID.randomUUID()}/start-period").expectProblem(404)
            }

            test("400 Bad Request: unknown team in a goal") {
                val matchId = createdMatchId()
                mockMvc.post("/api/matches/$matchId/start-period")

                goal(matchId, UUID.randomUUID(), "SPECTATORS").expectProblem(400)
            }
        }

        context("goal idempotency") {
            test("a repeated request returns 200 and the same goal, the score does not change") {
                val matchId = createdMatchId()
                mockMvc.post("/api/matches/$matchId/start-period")
                val eventId = UUID.randomUUID()

                goal(matchId, eventId, "HOME").andExpect { status { isCreated() } }
                goal(matchId, eventId, "HOME").andExpect {
                    status { isOk() }
                    jsonPath("$.id") { value(eventId.toString()) }
                }

                mockMvc.get("/api/matches/$matchId").andExpect { jsonPath("$.score.home") { value(1) } }
            }

            test("409 Conflict: the same id with another team") {
                val matchId = createdMatchId()
                mockMvc.post("/api/matches/$matchId/start-period")
                val eventId = UUID.randomUUID()
                goal(matchId, eventId, "HOME")

                goal(matchId, eventId, "AWAY").expectProblem(409)
            }
        }

        test("an unknown path returns 404, not 500") {
            mockMvc.get("/api/nie-ma-takiego-adresu").andExpect { status { isNotFound() } }
        }
    }
}
