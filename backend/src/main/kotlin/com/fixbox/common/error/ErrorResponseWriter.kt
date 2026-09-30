package com.fixbox.common.error

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant

/** Builds [ErrorResponse]s; also writes them directly for errors raised outside Spring MVC (security filters). */
@Component
class ErrorResponseWriter(
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
) {
    fun build(
        request: HttpServletRequest,
        code: ErrorCode,
        message: String? = null,
        details: Map<String, String>? = null,
    ) = ErrorResponse(
        code = code,
        message = message ?: code.defaultMessage,
        details = details,
        path = request.requestURI,
        timestamp = Instant.now(clock),
    )

    fun write(request: HttpServletRequest, response: HttpServletResponse, code: ErrorCode) {
        response.status = code.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        jsonMapper.writeValue(response.outputStream, build(request, code))
    }
}
