package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.common.domain.BusinessRuleViolationException
import pl.stadiumscoreboard.common.domain.ResourceNotFoundException
import java.util.UUID

class MatchNotFoundException(matchId: UUID) : ResourceNotFoundException("Nie ma meczu o id $matchId")

class EventIdConflictException(eventId: UUID) :
    BusinessRuleViolationException("Zdarzenie o id $eventId już istnieje i ma inną treść")
