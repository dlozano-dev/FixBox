package com.fixbox.support

import com.fixbox.email.EmailService
import com.ninjasquad.springmockk.MockkBean
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.testcontainers.mysql.MySQLContainer

/**
 * Base class for integration tests: full Spring context, MockMvc and a real MySQL 8.4.
 * All subclasses share one Spring context and therefore one container (keep the annotations identical).
 * [emailService] is a relaxed mock declared here, not per test class, for the same reason; verify sends with MockK.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.Containers::class)
abstract class IntegrationTest {

    @Autowired
    protected lateinit var mockMvc: MockMvc

    @MockkBean(relaxed = true)
    protected lateinit var emailService: EmailService

    @TestConfiguration(proxyBeanMethods = false)
    class Containers {
        @Bean
        @ServiceConnection
        fun mysql() = MySQLContainer("mysql:8.4")
    }
}
