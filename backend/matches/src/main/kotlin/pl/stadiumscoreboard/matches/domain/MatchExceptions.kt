package pl.stadiumscoreboard.matches.domain

import pl.stadiumscoreboard.common.domain.BusinessRuleViolationException
import pl.stadiumscoreboard.common.domain.InvalidValueException

class InvalidMatchException(message: String) : InvalidValueException(message)

class InvalidAddedTimeException(message: String) : InvalidValueException(message)

class IllegalStatusTransitionException(
    val currentStatus: MatchStatus,
    val action: String,
) : BusinessRuleViolationException("Niedozwolona operacja „$action” w statusie $currentStatus")

class IllegalClockOperationException(message: String) : BusinessRuleViolationException(message)

/**
 * Lista zdarzeń w systemie jest niespójna. To nie błąd użytkownika, tylko błąd systemu,
 * dlatego nie jest wyjątkiem domenowym i skończy się odpowiedzią 500.
 */
class InconsistentMatchEventsException(message: String) : IllegalStateException(message)
