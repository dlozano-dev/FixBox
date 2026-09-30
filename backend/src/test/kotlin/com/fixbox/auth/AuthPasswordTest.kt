package com.fixbox.auth

import com.fixbox.common.security.SecureTokens
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import com.fixbox.user.Language
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import io.mockk.clearMocks
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Forgot/reset password and change password, including "other sessions invalidated" (docs/domain.md §3). */
class AuthPasswordTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var tokens: AuthTokenRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var demo: UserEntity

    @BeforeEach
    fun createUsers() {
        cleanUp()
        demo = createUser("demo", "demo@fixbox.local", verified = true)
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        tokens.deleteAll()
        users.deleteAll()
        clearMocks(emailService)
    }

    @Test
    fun `forgot-password mails a 1 h reset token in the user's language`() {
        val token = forgotAndCaptureToken("DEMO@fixbox.local")

        val stored = assertNotNull(tokens.findByTokenHashAndType(SecureTokens.hash(token), AuthTokenType.PASSWORD_RESET))
        assertEquals(demo.id, stored.userId)
        assertEquals(Duration.ofHours(1), Duration.between(stored.createdAt, stored.expiresAt))
    }

    @Test
    fun `forgot-password always answers 204 and sends nothing for an unknown email`() {
        anonymous().post("/api/v1/auth/forgot-password", """{ "email": "nobody@fixbox.local" }""")
            .andExpect { status { isNoContent() } }
        verify(exactly = 0) { emailService.sendPasswordResetEmail(any(), any(), any(), any()) }
    }

    @Test
    fun `a new forgot-password request invalidates the previous reset token`() {
        val oldToken = forgotAndCaptureToken("demo@fixbox.local")
        clearMocks(emailService)
        val newToken = forgotAndCaptureToken("demo@fixbox.local")

        reset(oldToken, NEW_PASSWORD).andExpectError(400, "INVALID_TOKEN")
        reset(newToken, NEW_PASSWORD).andExpect { status { isNoContent() } }
    }

    @Test
    fun `reset-password sets the new password, is single-use and ends every session of the user`() {
        val phone = loggedIn()
        val laptop = loggedIn()
        val token = forgotAndCaptureToken("demo@fixbox.local")

        reset(token, NEW_PASSWORD).andExpect { status { isNoContent() } }
        reset(token, "AnotherPass99").andExpectError(400, "INVALID_TOKEN")

        phone.me().andExpectError(401, "AUTHENTICATION_REQUIRED")
        laptop.me().andExpectError(401, "AUTHENTICATION_REQUIRED")
        anonymous().login("demo@fixbox.local", PASSWORD).andExpectError(401, "INVALID_CREDENTIALS")
        anonymous().login("demo@fixbox.local", NEW_PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `reset-password verifies an unverified email`() {
        createUser("unverified", "unverified@fixbox.local", verified = false)
        val token = forgotAndCaptureToken("unverified@fixbox.local")

        reset(token, NEW_PASSWORD).andExpect { status { isNoContent() } }

        assertTrue(users.findByEmail("unverified@fixbox.local")!!.emailVerified)
        anonymous().login("unverified@fixbox.local", NEW_PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `expired, unknown or verification tokens cannot reset a password`() {
        val expired = storeToken(AuthTokenType.PASSWORD_RESET, Instant.now().minusSeconds(1))
        val verification = storeToken(AuthTokenType.EMAIL_VERIFICATION, Instant.now().plusSeconds(3600))

        reset(expired, NEW_PASSWORD).andExpectError(400, "INVALID_TOKEN")
        reset(verification, NEW_PASSWORD).andExpectError(400, "INVALID_TOKEN")
        reset("unknown-token", NEW_PASSWORD).andExpectError(400, "INVALID_TOKEN")
        anonymous().login("demo@fixbox.local", PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `reset-password validates the new password`() {
        val token = forgotAndCaptureToken("demo@fixbox.local")
        reset(token, "short1").andExpectError(400, "VALIDATION_ERROR")
        reset(token, "onlyletterslong").andExpectError(400, "VALIDATION_ERROR")
        // The token was not consumed by the failed attempts.
        reset(token, NEW_PASSWORD).andExpect { status { isNoContent() } }
    }

    @Test
    fun `change-password keeps the current session and ends the others`() {
        val current = loggedIn()
        val other = loggedIn()

        current.post("/api/v1/auth/change-password", changeBody(PASSWORD, NEW_PASSWORD))
            .andExpect { status { isNoContent() } }

        current.me().andExpect { status { isOk() } }
        other.me().andExpectError(401, "AUTHENTICATION_REQUIRED")
        anonymous().login("demo@fixbox.local", NEW_PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `change-password with a wrong current password changes nothing`() {
        val current = loggedIn()
        val other = loggedIn()

        current.post("/api/v1/auth/change-password", changeBody("WrongPassword1", NEW_PASSWORD))
            .andExpectError(400, "CURRENT_PASSWORD_INVALID")
        current.post("/api/v1/auth/change-password", changeBody(PASSWORD, "tooshort1"))
            .andExpectError(400, "VALIDATION_ERROR")

        other.me().andExpect { status { isOk() } }
        anonymous().login("demo@fixbox.local", PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `change-password requires a session`() {
        anonymous().post("/api/v1/auth/change-password", changeBody(PASSWORD, NEW_PASSWORD))
            .andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `too many forgot-password or reset-password requests return RATE_LIMITED`() {
        val browser = anonymous()
        repeat(RateLimit.FORGOT_PASSWORD.capacity.toInt()) {
            browser.post("/api/v1/auth/forgot-password", """{ "email": "demo@fixbox.local" }""")
                .andExpect { status { isNoContent() } }
        }
        browser.post("/api/v1/auth/forgot-password", """{ "email": "demo@fixbox.local" }""")
            .andExpectError(429, "RATE_LIMITED")

        repeat(RateLimit.RESET_PASSWORD.capacity.toInt()) {
            reset("unknown-token", NEW_PASSWORD).andExpectError(400, "INVALID_TOKEN")
        }
        reset("unknown-token", NEW_PASSWORD).andExpectError(429, "RATE_LIMITED")
    }

    private fun anonymous() = Browser(mockMvc).apply { fetchCsrfToken() }

    private fun loggedIn() = anonymous().apply {
        login("demo@fixbox.local", PASSWORD).andExpect { status { isOk() } }
        fetchCsrfToken()
    }

    private fun forgotAndCaptureToken(email: String): String {
        anonymous().post("/api/v1/auth/forgot-password", """{ "email": "$email" }""")
            .andExpect { status { isNoContent() } }
        val token = slot<String>()
        verify(exactly = 1) {
            emailService.sendPasswordResetEmail(email.lowercase(), any(), Language.EN, capture(token))
        }
        return token.captured
    }

    private fun reset(token: String, newPassword: String) =
        anonymous().post("/api/v1/auth/reset-password", """{ "token": "$token", "newPassword": "$newPassword" }""")

    private fun changeBody(current: String, new: String) =
        """{ "currentPassword": "$current", "newPassword": "$new" }"""

    private fun storeToken(type: AuthTokenType, expiresAt: Instant): String {
        val raw = SecureTokens.generate()
        tokens.save(
            AuthTokenEntity(
                userId = demo.id,
                type = type,
                tokenHash = SecureTokens.hash(raw),
                expiresAt = expiresAt,
                createdAt = Instant.now().minusSeconds(7200),
            ),
        )
        return raw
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

    companion object {
        private const val PASSWORD = "Password123"
        private const val NEW_PASSWORD = "NewPassword456"
    }
}
