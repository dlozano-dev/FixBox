package com.fixbox.auth

import com.fixbox.support.IntegrationTest
import com.fixbox.user.Language
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/** Login, logout and /me through the real filter chain: Spring Session JDBC cookies and real CSRF tokens. */
class AuthSessionTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var demo: UserEntity

    @BeforeEach
    fun createUsers() {
        cleanUp()
        demo = createUser("demo", "demo@fixbox.local", verified = true)
        createUser("unverified", "unverified@fixbox.local", verified = false)
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        users.deleteAll()
    }

    @Test
    fun `login returns the current user, rotates the session id and stores the user id as principal`() {
        val browser = Browser()
        browser.fetchCsrfToken()
        val anonymousSession = assertNotNull(browser.sessionId)

        browser.login("DEMO@fixbox.local", PASSWORD).andExpect {
            status { isOk() }
            jsonPath("$.id") { value(demo.id.toString()) }
            jsonPath("$.username") { value("demo") }
            jsonPath("$.email") { value("demo@fixbox.local") }
            jsonPath("$.language") { value("EN") }
            jsonPath("$.emailVerified") { value(true) }
            jsonPath("$.avatar") { value(null) }
            content { string(not(containsString("password"))) }
            content { string(not(containsString("{bcrypt}"))) }
        }

        assertNotEquals(anonymousSession, browser.sessionId)
        browser.me().andExpect {
            status { isOk() }
            jsonPath("$.username") { value("demo") }
        }
        Browser(anonymousSession).me().andExpectError(401, "AUTHENTICATION_REQUIRED")
        // Spring Session indexes by principal name; FIX-013 invalidates other sessions through it.
        assertEquals(
            1,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?",
                Int::class.java,
                demo.id.toString(),
            ),
        )
    }

    @Test
    fun `session cookie is HttpOnly and SameSite=Lax`() {
        val browser = Browser()
        browser.fetchCsrfToken()
        val setCookie = browser.login("demo@fixbox.local", PASSWORD).andReturn().response.getHeader("Set-Cookie")
        val header = assertNotNull(setCookie)
        assert(header.startsWith("FIXBOX_SESSION=")) { header }
        assert(header.contains("HttpOnly")) { header }
        assert(header.contains("SameSite=Lax")) { header }
    }

    @Test
    fun `wrong password and unknown email return INVALID_CREDENTIALS`() {
        val browser = Browser().apply { fetchCsrfToken() }
        browser.login("demo@fixbox.local", "WrongPassword1").andExpectError(401, "INVALID_CREDENTIALS")
        browser.login("nobody@fixbox.local", PASSWORD).andExpectError(401, "INVALID_CREDENTIALS")
        browser.me().andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `unverified user gets EMAIL_NOT_VERIFIED only with the right password`() {
        val browser = Browser().apply { fetchCsrfToken() }
        browser.login("unverified@fixbox.local", "WrongPassword1").andExpectError(401, "INVALID_CREDENTIALS")
        browser.login("unverified@fixbox.local", PASSWORD).andExpectError(403, "EMAIL_NOT_VERIFIED")
        browser.me().andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `me without a session returns 401 JSON`() {
        mockMvc.get("/api/v1/auth/me").andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `logout ends the session`() {
        val browser = Browser().apply {
            fetchCsrfToken()
            login("demo@fixbox.local", PASSWORD).andExpect { status { isOk() } }
        }
        val loggedInSession = browser.sessionId

        browser.fetchCsrfToken()
        browser.post("/api/v1/auth/logout").andExpect { status { isNoContent() } }

        Browser(loggedInSession).me().andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `logout requires a session`() {
        val browser = Browser().apply { fetchCsrfToken() }
        browser.post("/api/v1/auth/logout").andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `POST without a valid CSRF token is rejected and the token changes on login`() {
        val browser = Browser()
        browser.post("/api/v1/auth/login", loginBody("demo@fixbox.local", PASSWORD))
            .andExpectError(403, "CSRF_INVALID")

        browser.fetchCsrfToken()
        val tokenBeforeLogin = browser.csrfToken
        browser.login("demo@fixbox.local", PASSWORD).andExpect { status { isOk() } }

        // The pre-login token no longer works; the SPA refetches it after login (docs/api.md §1).
        browser.post("/api/v1/auth/logout").andExpectError(403, "CSRF_INVALID")
        browser.fetchCsrfToken()
        assertNotEquals(tokenBeforeLogin, browser.csrfToken)
        browser.post("/api/v1/auth/logout").andExpect { status { isNoContent() } }
    }

    @Test
    fun `too many login attempts return RATE_LIMITED`() {
        val browser = Browser().apply { fetchCsrfToken() }
        repeat(RateLimit.LOGIN.capacity.toInt()) {
            browser.login("demo@fixbox.local", "WrongPassword1").andExpectError(401, "INVALID_CREDENTIALS")
        }
        browser.login("demo@fixbox.local", PASSWORD).andExpectError(429, "RATE_LIMITED")
    }

    private fun createUser(username: String, email: String, verified: Boolean): UserEntity {
        val now = Instant.now()
        return users.save(
            UserEntity(
                username = username,
                email = email,
                passwordHash = passwordEncoder.encode(PASSWORD)!!,
                emailVerified = verified,
                language = Language.EN,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private fun loginBody(email: String, password: String) = """{ "email": "$email", "password": "$password" }"""

    /** Keeps the session cookie and CSRF token between requests, like the SPA in a browser. */
    private inner class Browser(var sessionId: String? = null) {
        var csrfToken: String? = null

        fun fetchCsrfToken() {
            val result = mockMvc.get("/api/v1/auth/csrf") { withSession() }
                .andExpect { status { isOk() } }
                .andReturn()
                .also(::keepSession)
            csrfToken = Regex("\"token\"\\s*:\\s*\"([^\"]+)\"").find(result.response.contentAsString)!!.groupValues[1]
        }

        fun login(email: String, password: String) = post("/api/v1/auth/login", loginBody(email, password))

        fun me() = mockMvc.get("/api/v1/auth/me") { withSession() }

        fun post(path: String, json: String? = null): ResultActionsDsl {
            val actions = mockMvc.post(path) {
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

        private fun org.springframework.test.web.servlet.MockHttpServletRequestDsl.withSession() {
            sessionId?.let { cookie(Cookie("FIXBOX_SESSION", it)) }
        }

        private fun keepSession(result: MvcResult) {
            result.response.getCookie("FIXBOX_SESSION")?.let { sessionId = it.value.ifEmpty { null } }
        }
    }

    private fun ResultActionsDsl.andExpectError(status: Int, code: String) = andExpect {
        status { isEqualTo(status) }
        content { contentTypeCompatibleWith(MediaType.APPLICATION_JSON) }
        jsonPath("$.code") { value(code) }
    }

    companion object {
        private const val PASSWORD = "Password123"
    }
}
