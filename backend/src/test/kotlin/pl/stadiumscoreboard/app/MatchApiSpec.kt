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
import pl.stadiumscoreboard.matches.domain.MutableClock
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

private val TEST_START: Instant = Instant.parse("2026-12-06T17:00:00Z")

@TestConfiguration
class TestClockConfiguration {
    @Bean
    @Primary
    fun testClock(): MutableClock = MutableClock(TEST_START)
}

/** Testy całego API: prawdziwy kontekst Springa, żądania HTTP przez MockMvc, czas sterowany przez test. */
@SpringBootTest
@Import(TestClockConfiguration::class)
@ApplyExtension(SpringExtension::class)
class MatchApiSpec : FunSpec() {

    @Autowired
    private lateinit var context: WebApplicationContext

    @Autowired
    private lateinit var time: MutableClock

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
        context("tworzenie meczu") {
            test("201 Created z nagłówkiem Location i stanem nowego meczu") {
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
                "pusta nazwa drużyny" to """{"homeTeam":" ","awayTeam":"Goście","kickoffAt":"2026-12-06T17:00:00Z"}""",
                "drużyna gra sama ze sobą" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"crasnovia krasne","kickoffAt":"2026-12-06T17:00:00Z"}""",
                "brak godziny rozpoczęcia" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście"}""",
                "zła data" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście","kickoffAt":"jutro"}""",
                "połowa 0 minut" to """{"homeTeam":"Crasnovia Krasne","awayTeam":"Goście","kickoffAt":"2026-12-06T17:00:00Z","periodLengthMinutes":0}""",
                "niepoprawny JSON" to """{"homeTeam":""",
            ).forEach { (case, body) ->
                test("400 Bad Request: $case") {
                    createMatch(body).expectProblem(400)
                }
            }
        }

        context("odczyt") {
            test("szczegóły istniejącego meczu") {
                val matchId = createdMatchId()

                mockMvc.get("/api/matches/$matchId").andExpect {
                    status { isOk() }
                    jsonPath("$.id") { value(matchId) }
                    jsonPath("$.homeTeam") { value("Crasnovia Krasne") }
                }
            }

            test("404 Not Found dla nieistniejącego meczu") {
                mockMvc.get("/api/matches/${UUID.randomUUID()}").expectProblem(404)
            }

            test("400 Bad Request dla id, które nie jest UUID") {
                mockMvc.get("/api/matches/abc").expectProblem(400)
            }

            test("lista z paginacją") {
                repeat(3) { createdMatchId() }

                mockMvc.get("/api/matches?page=0&size=2").andExpect {
                    status { isOk() }
                    jsonPath("$.items.length()") { value(2) }
                    jsonPath("$.page") { value(0) }
                    jsonPath("$.size") { value(2) }
                }
            }

            listOf("size=0", "size=101", "page=-1").forEach { params ->
                test("400 Bad Request dla parametrów strony: $params") {
                    mockMvc.get("/api/matches?$params").expectProblem(400)
                }
            }
        }

        test("cały mecz przez API") {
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

        context("błędy przebiegu meczu") {
            test("409 Conflict: koniec połowy przed rozpoczęciem meczu") {
                mockMvc.post("/api/matches/${createdMatchId()}/end-period").expectProblem(409)
            }

            test("409 Conflict: gol przed rozpoczęciem meczu") {
                goal(createdMatchId(), UUID.randomUUID(), "HOME").expectProblem(409)
            }

            test("404 Not Found: start połowy nieistniejącego meczu") {
                mockMvc.post("/api/matches/${UUID.randomUUID()}/start-period").expectProblem(404)
            }

            test("400 Bad Request: nieznana drużyna w golu") {
                val matchId = createdMatchId()
                mockMvc.post("/api/matches/$matchId/start-period")

                goal(matchId, UUID.randomUUID(), "SPECTATORS").expectProblem(400)
            }
        }

        context("idempotencja gola") {
            test("ponowione żądanie zwraca 200 i ten sam gol, wynik się nie zmienia") {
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

            test("409 Conflict: to samo id z inną drużyną") {
                val matchId = createdMatchId()
                mockMvc.post("/api/matches/$matchId/start-period")
                val eventId = UUID.randomUUID()
                goal(matchId, eventId, "HOME")

                goal(matchId, eventId, "AWAY").expectProblem(409)
            }
        }

        test("nieznany adres zwraca 404, a nie 500") {
            mockMvc.get("/api/nie-ma-takiego-adresu").andExpect { status { isNotFound() } }
        }
    }
}
