package com.fixbox.common.error

import com.fixbox.support.IntegrationTest
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.hamcrest.Matchers.matchesPattern
import org.hamcrest.Matchers.not
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

class ErrorShapeTest : IntegrationTest() {

    @Test
    fun `unknown route without session returns 401 error JSON`() {
        mockMvc.get("/api/v1/does-not-exist")
            .andExpectError(401, "AUTHENTICATION_REQUIRED", "/api/v1/does-not-exist")
            .andExpect {
                header { string("X-Request-Id", matchesPattern("^[A-Za-z0-9-]+$")) }
                // An anonymous 401 must not create a session.
                header { doesNotExist("Set-Cookie") }
            }
    }

    @Test
    @WithMockUser
    fun `unknown route with session returns 404 error JSON`() {
        mockMvc.get("/api/v1/does-not-exist")
            .andExpectError(404, "NOT_FOUND", "/api/v1/does-not-exist")
            .andExpect { jsonPath("$.details") { value(null) } }
    }

    @Test
    fun `mutation without CSRF token returns 403 CSRF_INVALID`() {
        mockMvc.post("/api/v1/does-not-exist")
            .andExpectError(403, "CSRF_INVALID", "/api/v1/does-not-exist")
    }

    @Test
    @WithMockUser
    fun `bean validation failure returns VALIDATION_ERROR with details`() {
        mockMvc.post("/api/v1/test-errors/validation") {
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{ "title": " " }"""
        }
            .andExpectError(400, "VALIDATION_ERROR", "/api/v1/test-errors/validation")
            .andExpect { jsonPath("$.details.title") { value("must not be blank") } }
    }

    @Test
    @WithMockUser
    fun `unreadable JSON returns MALFORMED_REQUEST`() {
        mockMvc.post("/api/v1/test-errors/validation") {
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = "{ not json"
        }.andExpectError(400, "MALFORMED_REQUEST", "/api/v1/test-errors/validation")
    }

    @Test
    @WithMockUser
    fun `ApiException maps to its code and status`() {
        mockMvc.get("/api/v1/test-errors/api")
            .andExpectError(404, "PROJECT_NOT_FOUND", "/api/v1/test-errors/api")
    }

    @Test
    @WithMockUser
    fun `unexpected exception returns INTERNAL_ERROR without internals`() {
        mockMvc.get("/api/v1/test-errors/boom")
            .andExpectError(500, "INTERNAL_ERROR", "/api/v1/test-errors/boom")
            .andExpect { content { string(not(containsString("secret detail"))) } }
    }

    @Test
    fun `health is public and UP`() {
        mockMvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
    }

    private fun ResultActionsDsl.andExpectError(status: Int, code: String, path: String) = andExpect {
        status { isEqualTo(status) }
        content { contentTypeCompatibleWith(MediaType.APPLICATION_JSON) }
        jsonPath("$.code") { value(code) }
        jsonPath("$.message") { isString() }
        jsonPath("$.path") { value(path) }
        jsonPath("$.timestamp") { isString() }
    }
}

/** Test-only endpoints that raise each kind of error. */
@RestController
@RequestMapping("/api/v1/test-errors")
class ErrorTestController {
    data class Body(@field:NotBlank val title: String?)

    @PostMapping("/validation")
    fun validation(@Valid @RequestBody body: Body) = Unit

    @GetMapping("/api")
    fun api(): Unit = throw ApiException(ErrorCode.PROJECT_NOT_FOUND)

    @GetMapping("/boom")
    fun boom(): Unit = throw IllegalStateException("secret detail")
}
