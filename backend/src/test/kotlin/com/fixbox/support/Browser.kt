package com.fixbox.support

import jakarta.servlet.http.Cookie
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.request

/** Keeps the session cookie and CSRF token between requests, like the SPA in a browser. */
class Browser(private val mockMvc: MockMvc, var sessionId: String? = null) {
    var csrfToken: String? = null

    fun fetchCsrfToken() {
        val result = mockMvc.get("/api/v1/auth/csrf") { withSession() }
            .andExpect { status { isOk() } }
            .andReturn()
            .also(::keepSession)
        csrfToken = Regex("\"token\"\\s*:\\s*\"([^\"]+)\"").find(result.response.contentAsString)!!.groupValues[1]
    }

    fun login(email: String, password: String) =
        post("/api/v1/auth/login", """{ "email": "$email", "password": "$password" }""")

    fun me() = mockMvc.get("/api/v1/auth/me") { withSession() }

    fun get(path: String) = send(HttpMethod.GET, path, null)

    fun post(path: String, json: String? = null) = send(HttpMethod.POST, path, json)

    fun put(path: String, json: String? = null) = send(HttpMethod.PUT, path, json)

    fun delete(path: String) = send(HttpMethod.DELETE, path, null)

    private fun send(method: HttpMethod, path: String, json: String?): ResultActionsDsl {
        val actions = mockMvc.request(method, path) {
            withSession()
            csrfToken?.let { header("X-XSRF-TOKEN", it) }
            if (json != null) {
                contentType = MediaType.APPLICATION_JSON
                content = json
            }
        }
        keepSession(actions.andReturn())
        return actions
    }

    private fun MockHttpServletRequestDsl.withSession() {
        sessionId?.let { cookie(Cookie("FIXBOX_SESSION", it)) }
    }

    private fun keepSession(result: MvcResult) {
        result.response.getCookie("FIXBOX_SESSION")?.let { sessionId = it.value.ifEmpty { null } }
    }
}

/** Asserts the standard error JSON (docs/api.md §2). */
fun ResultActionsDsl.andExpectError(status: Int, code: String) = andExpect {
    status { isEqualTo(status) }
    content { contentTypeCompatibleWith(MediaType.APPLICATION_JSON) }
    jsonPath("$.code") { value(code) }
}
