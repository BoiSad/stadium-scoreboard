package pl.stadiumscoreboard.common.domain

/**
 * Naruszenie reguły biznesowej, np. niedozwolone przejście statusu meczu.
 * Każdy wyjątek domenowy należy do jednej z kategorii poniżej, a warstwa web
 * zamienia kategorię na status HTTP. Dzięki temu moduły nie znają HTTP, a API nie zwraca 500.
 */
abstract class DomainException(message: String) : RuntimeException(message)

/** Szukany obiekt nie istnieje (HTTP 404). */
abstract class ResourceNotFoundException(message: String) : DomainException(message)

/** Podana wartość jest niepoprawna, np. pusta nazwa drużyny (HTTP 400). */
abstract class InvalidValueException(message: String) : DomainException(message)

/** Operacja jest poprawna, ale niedozwolona w obecnym stanie, np. gol w przerwie (HTTP 409). */
abstract class BusinessRuleViolationException(message: String) : DomainException(message)
