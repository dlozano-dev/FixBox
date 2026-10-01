package com.fixbox.support

import com.fixbox.auth.RateLimiter
import com.fixbox.email.EmailService
import com.ninjasquad.springmockk.MockkBean
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistrar
import org.springframework.test.web.servlet.MockMvc
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.mysql.MySQLContainer

/**
 * Base class for integration tests: full Spring context, MockMvc, a real MySQL 8.4 and a SeaweedFS S3 server
 * (the backend creates the `fixbox-test` bucket at startup).
 * All subclasses share one Spring context and therefore one container (keep the annotations identical).
 * [emailService] is a relaxed mock declared here, not per test class, for the same reason; verify sends with MockK.
 * Rate limits are reset before every test (all MockMvc requests come from 127.0.0.1).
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

    @Autowired
    private lateinit var rateLimiter: RateLimiter

    @BeforeEach
    fun resetRateLimits() = rateLimiter.reset()

    @TestConfiguration(proxyBeanMethods = false)
    class Containers {
        @Bean
        @ServiceConnection
        fun mysql() = MySQLContainer("mysql:8.4")

        /** Same image and credentials as `seaweedfs` in docker-compose.yml (test values in application-test.yml). */
        @Bean
        fun seaweedfs(): GenericContainer<*> =
            GenericContainer("chrislusf/seaweedfs:4.48")
                .withCommand("mini", "-dir=/data")
                .withEnv("AWS_ACCESS_KEY_ID", "test")
                .withEnv("AWS_SECRET_ACCESS_KEY", "test-secret")
                .withExposedPorts(S3_PORT)
                .waitingFor(Wait.forHttp("/healthz").forPort(S3_PORT))

        @Bean
        fun storageEndpoint(seaweedfs: GenericContainer<*>) = DynamicPropertyRegistrar { registry ->
            registry.add("fixbox.storage.endpoint") { "http://${seaweedfs.host}:${seaweedfs.getMappedPort(S3_PORT)}" }
        }

        private companion object {
            const val S3_PORT = 8333
        }
    }
}
