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
 * Translates domain exceptions into Problem Details responses (RFC 9457).
 * Plain HTTP errors (malformed JSON, an invalid UUID in the path, DTO validation) are handled by Spring,
 * because `spring.mvc.problemdetails.enabled` is on.
 */
@RestControllerAdvice
class DomainExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException::class)
    fun notFound(exception: ResourceNotFoundException) = problem(HttpStatus.NOT_FOUND, exception)

    @ExceptionHandler(InvalidValueException::class)
    fun invalidValue(exception: InvalidValueException) = problem(HttpStatus.BAD_REQUEST, exception)

    @ExceptionHandler(BusinessRuleViolationException::class)
    fun ruleViolation(exception: BusinessRuleViolationException) = problem(HttpStatus.CONFLICT, exception)

    /** A domain exception without a category is an oversight, but it's still caused by the input, not the server. */
    @ExceptionHandler(DomainException::class)
    fun otherDomainException(exception: DomainException) = problem(HttpStatus.BAD_REQUEST, exception)

    private fun problem(status: HttpStatus, exception: DomainException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(status, exception.message ?: status.reasonPhrase).apply {
            title = status.reasonPhrase
            setProperty("error", exception::class.simpleName)
        }
}
