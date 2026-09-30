package com.fixbox.user

import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Instant
import kotlin.test.assertEquals

/** `PUT /users/me/settings` (docs/api.md §5). */
class UserSettingsTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var demo: UserEntity

    @BeforeEach
    fun createUser() {
        cleanUp()
        val now = Instant.now()
        demo = users.save(
            UserEntity(
                username = "demo",
                email = "demo@fixbox.local",
                passwordHash = passwordEncoder.encode(PASSWORD)!!,
                emailVerified = true,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        users.deleteAll()
    }

    @Test
    fun `saves the language and returns the current user`() {
        val browser = loggedIn()
        browser.put(SETTINGS, """{ "language": "ES" }""").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(demo.id.toString()) }
            jsonPath("$.language") { value("ES") }
        }

        assertEquals(Language.ES, users.findById(demo.id).get().language)
        browser.me().andExpect { jsonPath("$.language") { value("ES") } }
    }

    @Test
    fun `rejects a missing or unknown language`() {
        val browser = loggedIn()
        browser.put(SETTINGS, """{ "language": "FR" }""").andExpectError(400, "MALFORMED_REQUEST")
        browser.put(SETTINGS, "{}").andExpectError(400, "MALFORMED_REQUEST")
        assertEquals(Language.EN, users.findById(demo.id).get().language)
    }

    @Test
    fun `requires a session`() {
        Browser(mockMvc).apply { fetchCsrfToken() }
            .put(SETTINGS, """{ "language": "ES" }""")
            .andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    private fun loggedIn() = Browser(mockMvc).apply {
        fetchCsrfToken()
        login("demo@fixbox.local", PASSWORD).andExpect { status { isOk() } }
        fetchCsrfToken()
    }

    companion object {
        private const val SETTINGS = "/api/v1/users/me/settings"
        private const val PASSWORD = "Password123"
    }
}
