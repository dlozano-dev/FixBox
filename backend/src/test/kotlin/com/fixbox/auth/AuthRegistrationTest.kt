package com.fixbox.auth

import com.fixbox.common.security.SecureTokens
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.user.Language
import com.fixbox.user.UserRepository
import io.mockk.clearMocks
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AuthRegistrationTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var tokens: AuthTokenRepository

    @BeforeEach
    @AfterEach
    fun cleanUp() {
        tokens.deleteAll()
        users.deleteAll()
        clearMocks(emailService)
    }

    @Test
    fun `csrf endpoint is public and returns a token`() {
        mockMvc.get("/api/v1/auth/csrf").andExpect {
            status { isOk() }
            jsonPath("$.token") { isNotEmpty() }
        }
    }

    @Test
    fun `register stores a lowercase unverified user and sends a verification email`() {
        register("""{ "username": "Demo_User", "email": "Demo@FixBox.Local", "password": "Password123", "language": "ES" }""")
            .andExpect {
                status { isCreated() }
                content { string("") }
            }

        val user = assertNotNull(users.findByEmail("demo@fixbox.local"))
        assertEquals("demo_user", user.username)
        assertEquals(Language.ES, user.language)
        assertFalse(user.emailVerified)
        assertTrue(user.passwordHash.startsWith("{bcrypt}"))

        val token = slot<String>()
        verify(exactly = 1) {
            emailService.sendVerificationEmail("demo@fixbox.local", "demo_user", Language.ES, capture(token))
        }
        val stored = assertNotNull(
            tokens.findByTokenHashAndType(SecureTokens.hash(token.captured), AuthTokenType.EMAIL_VERIFICATION),
        )
        // 24 h lifetime; only the hash is stored.
        assertEquals(Duration.ofHours(24), Duration.between(stored.createdAt, stored.expiresAt))
    }

    @Test
    fun `language defaults to EN`() {
        register(body()).andExpect { status { isCreated() } }
        assertEquals(Language.EN, users.findByEmail("demo@fixbox.local")?.language)
    }

    @Test
    fun `register validates username, email and password`() {
        register("""{ "username": "ab", "email": "not-an-email", "password": "short1" }""")
            .andExpectError(400, "VALIDATION_ERROR")
            .andExpect {
                jsonPath("$.details.username") { isString() }
                jsonPath("$.details.email") { isString() }
                jsonPath("$.details.password") { isString() }
            }
        register(body(username = "bad-name!")).andExpectError(400, "VALIDATION_ERROR")
        register(body(username = "a".repeat(31))).andExpectError(400, "VALIDATION_ERROR")
        register(body(password = "onlyletterslong")).andExpectError(400, "VALIDATION_ERROR")
        register(body(password = "1234567890")).andExpectError(400, "VALIDATION_ERROR")
        register(body(password = "a1".repeat(65))).andExpectError(400, "VALIDATION_ERROR")
        register("""{ "username": "demo", "email": "demo@fixbox.local" }""").andExpectError(400, "MALFORMED_REQUEST")
        register(body().replace("}", """, "language": "FR" }""")).andExpectError(400, "MALFORMED_REQUEST")

        assertEquals(0, users.count())
        verify(exactly = 0) { emailService.sendVerificationEmail(any(), any(), any(), any()) }
    }

    @Test
    fun `duplicate username or email returns 409 regardless of case`() {
        register(body()).andExpect { status { isCreated() } }
        register(body(username = "DEMO", email = "other@fixbox.local")).andExpectError(409, "USERNAME_TAKEN")
        register(body(username = "other", email = "DEMO@fixbox.local")).andExpectError(409, "EMAIL_TAKEN")
        assertEquals(1, users.count())
    }

    @Test
    fun `register requires a CSRF token`() {
        mockMvc.post("/api/v1/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = body()
        }.andExpectError(403, "CSRF_INVALID")
    }

    @Test
    fun `verify-email verifies the user and the token is single-use`() {
        val token = registerAndCaptureToken()

        verifyEmail(token).andExpect { status { isNoContent() } }
        assertTrue(users.findByEmail("demo@fixbox.local")!!.emailVerified)

        verifyEmail(token).andExpectError(400, "INVALID_TOKEN")
    }

    @Test
    fun `expired or unknown verification token is rejected`() {
        val token = registerAndCaptureToken()
        val stored = tokens.findByTokenHashAndType(SecureTokens.hash(token), AuthTokenType.EMAIL_VERIFICATION)!!
        tokens.delete(stored)
        tokens.saveAndFlush(
            AuthTokenEntity(
                userId = stored.userId,
                type = AuthTokenType.EMAIL_VERIFICATION,
                tokenHash = stored.tokenHash,
                expiresAt = Instant.now().minusSeconds(1),
                createdAt = stored.createdAt,
            ),
        )

        verifyEmail(token).andExpectError(400, "INVALID_TOKEN")
        verifyEmail("unknown-token").andExpectError(400, "INVALID_TOKEN")
        assertFalse(users.findByEmail("demo@fixbox.local")!!.emailVerified)
    }

    @Test
    fun `a password reset token cannot verify an email`() {
        registerAndCaptureToken()
        val user = users.findByEmail("demo@fixbox.local")!!
        val raw = SecureTokens.generate()
        tokens.save(
            AuthTokenEntity(
                userId = user.id,
                type = AuthTokenType.PASSWORD_RESET,
                tokenHash = SecureTokens.hash(raw),
                expiresAt = Instant.now().plusSeconds(3600),
                createdAt = Instant.now(),
            ),
        )
        verifyEmail(raw).andExpectError(400, "INVALID_TOKEN")
    }

    @Test
    fun `resend-verification sends a new token and invalidates the old one`() {
        val oldToken = registerAndCaptureToken()
        clearMocks(emailService)

        resend("DEMO@fixbox.local").andExpect { status { isNoContent() } }

        val newToken = slot<String>()
        verify(exactly = 1) {
            emailService.sendVerificationEmail("demo@fixbox.local", "demo", Language.EN, capture(newToken))
        }
        verifyEmail(oldToken).andExpectError(400, "INVALID_TOKEN")
        verifyEmail(newToken.captured).andExpect { status { isNoContent() } }
    }

    @Test
    fun `resend-verification always answers 204 and only mails unverified users`() {
        resend("nobody@fixbox.local").andExpect { status { isNoContent() } }

        val token = registerAndCaptureToken()
        verifyEmail(token).andExpect { status { isNoContent() } }
        clearMocks(emailService)
        resend("demo@fixbox.local").andExpect { status { isNoContent() } }

        verify(exactly = 0) { emailService.sendVerificationEmail(any(), any(), any(), any()) }
    }

    private fun body(
        username: String = "demo",
        email: String = "demo@fixbox.local",
        password: String = "Password123",
    ) = """{ "username": "$username", "email": "$email", "password": "$password" }"""

    private fun registerAndCaptureToken(): String {
        register(body()).andExpect { status { isCreated() } }
        val token = slot<String>()
        verify { emailService.sendVerificationEmail(any(), any(), any(), capture(token)) }
        return token.captured
    }

    private fun register(json: String) = post("/api/v1/auth/register", json)

    private fun verifyEmail(token: String) = post("/api/v1/auth/verify-email", """{ "token": "$token" }""")

    private fun resend(email: String) = post("/api/v1/auth/resend-verification", """{ "email": "$email" }""")

    /**
     * Real CSRF token, not `csrf()`: that post-processor swaps the shared CsrfFilter's repository for one with
     * the default header name, which breaks real-token tests running later in the same context.
     */
    private fun post(path: String, json: String) = Browser(mockMvc).apply { fetchCsrfToken() }.post(path, json)

    private fun ResultActionsDsl.andExpectError(status: Int, code: String) = andExpect {
        status { isEqualTo(status) }
        jsonPath("$.code") { value(code) }
    }
}
