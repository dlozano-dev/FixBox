package com.fixbox.common.error

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.NoHandlerFoundException
import org.springframework.web.servlet.resource.NoResourceFoundException

@RestControllerAdvice
class GlobalExceptionHandler(private val errorWriter: ErrorResponseWriter) {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApi(ex: ApiException, request: HttpServletRequest) =
        respond(request, ex.code, ex.message, ex.details)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleBodyValidation(ex: MethodArgumentNotValidException, request: HttpServletRequest) =
        respond(
            request,
            ErrorCode.VALIDATION_ERROR,
            details = ex.bindingResult.fieldErrors.associate { it.field to (it.defaultMessage ?: "is invalid") },
        )

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleMethodValidation(ex: HandlerMethodValidationException, request: HttpServletRequest) =
        respond(
            request,
            ErrorCode.VALIDATION_ERROR,
            details = ex.parameterValidationResults.associate { result ->
                (result.methodParameter.parameterName ?: "parameter") to
                    (result.resolvableErrors.firstOrNull()?.defaultMessage ?: "is invalid")
            },
        )

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(ex: ConstraintViolationException, request: HttpServletRequest) =
        respond(
            request,
            ErrorCode.VALIDATION_ERROR,
            details = ex.constraintViolations.associate { it.propertyPath.toString() to it.message },
        )

    @ExceptionHandler(
        HttpMessageNotReadableException::class,
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class,
        HttpRequestMethodNotSupportedException::class,
        HttpMediaTypeNotSupportedException::class,
    )
    fun handleMalformed(request: HttpServletRequest) = respond(request, ErrorCode.MALFORMED_REQUEST)

    @ExceptionHandler(NoResourceFoundException::class, NoHandlerFoundException::class)
    fun handleNotFound(request: HttpServletRequest) = respond(request, ErrorCode.NOT_FOUND)

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        // The request id is in the MDC, so this line can be matched with the X-Request-Id response header.
        log.error("Unexpected error on {} {}", request.method, request.requestURI, ex)
        return respond(request, ErrorCode.INTERNAL_ERROR)
    }

    private fun respond(
        request: HttpServletRequest,
        code: ErrorCode,
        message: String? = null,
        details: Map<String, String>? = null,
    ): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(code.status).body(errorWriter.build(request, code, message, details))
}
