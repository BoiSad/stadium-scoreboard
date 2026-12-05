package pl.stadiumscoreboard.matches.domain

import pl.stadiumscoreboard.common.domain.BusinessRuleViolationException
import pl.stadiumscoreboard.common.domain.InvalidValueException

class InvalidMatchException(message: String) : InvalidValueException(message)

class InvalidAddedTimeException(message: String) : InvalidValueException(message)

class IllegalStatusTransitionException(
    val currentStatus: MatchStatus,
    val action: String,
) : BusinessRuleViolationException("Cannot $action when the match is $currentStatus")

class IllegalClockOperationException(message: String) : BusinessRuleViolationException(message)

/**
 * The list of events in the system is inconsistent. This is not a user error but a bug in the system,
 * so it is not a domain exception and ends with a 500 response.
 */
class InconsistentMatchEventsException(message: String) : IllegalStateException(message)
