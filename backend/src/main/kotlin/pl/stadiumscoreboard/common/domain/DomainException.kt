package pl.stadiumscoreboard.common.domain

/**
 * A violated business rule, e.g. an illegal match status transition.
 * Every domain exception belongs to one of the categories below, and the web layer
 * maps the category to an HTTP status. Features don't know HTTP, and the API never returns 500 for them.
 */
abstract class DomainException(message: String) : RuntimeException(message)

/** The requested object does not exist (HTTP 404). */
abstract class ResourceNotFoundException(message: String) : DomainException(message)

/** A given value is invalid, e.g. a blank team name (HTTP 400). */
abstract class InvalidValueException(message: String) : DomainException(message)

/** The operation is valid but not allowed in the current state, e.g. a goal at half-time (HTTP 409). */
abstract class BusinessRuleViolationException(message: String) : DomainException(message)
