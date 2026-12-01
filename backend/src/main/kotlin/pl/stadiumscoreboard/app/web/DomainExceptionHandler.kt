package pl.stadiumscoreboard.app.web

import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import pl.stadiumscoreboard.common.domain.BusinessRuleViolationException
import pl.stadiumscoreboard.common.domain.DomainException
import pl.stadiumscoreboard.common.domain.InvalidValueException
import pl.stadiumscoreboard.common.domain.ResourceNotFoundException

/**
 * Zamienia wyjątki domenowe na odpowiedzi w formacie Problem Details (RFC 9457).
 * Błędy samego HTTP (zły JSON, zły UUID w adresie, walidacja DTO) obsługuje Spring,
 * bo `spring.mvc.problemdetails.enabled` jest włączone.
 */
@RestControllerAdvice
class DomainExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException::class)
    fun notFound(exception: ResourceNotFoundException) = problem(HttpStatus.NOT_FOUND, exception)

    @ExceptionHandler(InvalidValueException::class)
    fun invalidValue(exception: InvalidValueException) = problem(HttpStatus.BAD_REQUEST, exception)

    @ExceptionHandler(BusinessRuleViolationException::class)
    fun ruleViolation(exception: BusinessRuleViolationException) = problem(HttpStatus.CONFLICT, exception)

    /** Wyjątek domenowy bez kategorii to przeoczenie, ale nadal wina danych wejściowych, a nie serwera. */
    @ExceptionHandler(DomainException::class)
    fun otherDomainException(exception: DomainException) = problem(HttpStatus.BAD_REQUEST, exception)

    private fun problem(status: HttpStatus, exception: DomainException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(status, exception.message ?: status.reasonPhrase).apply {
            title = status.reasonPhrase
            setProperty("error", exception::class.simpleName)
        }
}
