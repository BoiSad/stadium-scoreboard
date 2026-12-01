package pl.stadiumscoreboard.common.domain

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The time zone of the stadium. The system keeps time as [Instant] (UTC, unambiguous)
 * and converts it to local time only for display.
 */
val STADIUM_ZONE: ZoneId = ZoneId.of("Europe/Warsaw")

fun Instant.atStadium(): ZonedDateTime = atZone(STADIUM_ZONE)
