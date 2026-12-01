package pl.stadiumscoreboard.common.domain

/**
 * A violated business rule, e.g. an illegal match status transition.
 * The web layer will translate these exceptions into 4xx responses instead of 500.
 */
abstract class DomainException(message: String) : RuntimeException(message)
