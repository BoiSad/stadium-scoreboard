package pl.stadiumscoreboard.matches.application

import pl.stadiumscoreboard.common.domain.BusinessRuleViolationException
import pl.stadiumscoreboard.common.domain.ResourceNotFoundException
import java.util.UUID

class MatchNotFoundException(matchId: UUID) : ResourceNotFoundException("Match $matchId not found")

class EventIdConflictException(eventId: UUID) :
    BusinessRuleViolationException("Event $eventId already exists with different content")
