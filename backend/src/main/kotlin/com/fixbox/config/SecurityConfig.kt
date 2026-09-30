package com.fixbox.config

import com.fixbox.common.error.ErrorCode
import com.fixbox.common.error.ErrorResponseWriter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.ProviderManager
import org.springframework.security.authentication.dao.DaoAuthenticationProvider
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.security.web.context.SecurityContextRepository
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy
import org.springframework.security.web.csrf.CsrfTokenRepository
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository
import org.springframework.security.web.savedrequest.NullRequestCache

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        errorWriter: ErrorResponseWriter,
        csrfRepository: CsrfTokenRepository,
        securityContextRepository: SecurityContextRepository,
    ): SecurityFilterChain {
        http
            .cors(Customizer.withDefaults())
            .csrf {
                it.csrfTokenRepository(csrfRepository)
                // Plain token (no BREACH masking): the SPA reads it from GET /auth/csrf.
                it.csrfTokenRequestHandler(CsrfTokenRequestAttributeHandler())
            }
            .authorizeHttpRequests {
                it.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                PUBLIC_ROUTES.forEach { (method, path) -> it.requestMatchers(method, path).permitAll() }
                // springdoc; the endpoints themselves are disabled in prod (application-prod.yml).
                it.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                it.requestMatchers("/error").permitAll()
                it.anyRequest().authenticated()
            }
            // An API never redirects to a login page, so don't store the request (and don't create a session for it).
            .requestCache { it.requestCache(NullRequestCache()) }
            // AuthController.login saves the context into the same repository.
            .securityContext { it.securityContextRepository(securityContextRepository) }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            // Login and logout are endpoints in AuthController.
            .logout { it.disable() }
            .exceptionHandling {
                it.authenticationEntryPoint { request, response, _ ->
                    errorWriter.write(request, response, ErrorCode.AUTHENTICATION_REQUIRED)
                }
                it.accessDeniedHandler { request, response, _ ->
                    // With no role rules, the only 403 Spring Security raises here is a CSRF failure.
                    errorWriter.write(request, response, ErrorCode.CSRF_INVALID)
                }
            }
        return http.build()
    }

    @Bean
    fun csrfTokenRepository(): CsrfTokenRepository = HttpSessionCsrfTokenRepository().apply { setHeaderName(CSRF_HEADER) }

    @Bean
    fun securityContextRepository(): SecurityContextRepository = HttpSessionSecurityContextRepository()

    /** Applied by AuthController.login: new session id (no fixation) and a new CSRF token. */
    @Bean
    fun sessionAuthenticationStrategy(csrfRepository: CsrfTokenRepository): SessionAuthenticationStrategy =
        CompositeSessionAuthenticationStrategy(
            listOf(ChangeSessionIdAuthenticationStrategy(), CsrfAuthenticationStrategy(csrfRepository)),
        )

    /** Email + password against `users` (EmailUserDetailsService). Used only by AuthService.login. */
    @Bean
    fun authenticationManager(userDetailsService: UserDetailsService, passwordEncoder: PasswordEncoder): AuthenticationManager =
        ProviderManager(DaoAuthenticationProvider(userDetailsService).apply { setPasswordEncoder(passwordEncoder) })

    /** BCrypt behind a `{id}` prefix, so the algorithm can change later (D-05). */
    @Bean
    fun passwordEncoder(): PasswordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder()

    companion object {
        const val CSRF_HEADER = "X-XSRF-TOKEN"

        /** Routes marked 🌐 in docs/api.md. Everything else requires a session. */
        val PUBLIC_ROUTES = listOf(
            HttpMethod.GET to "/api/v1/auth/csrf",
            HttpMethod.POST to "/api/v1/auth/register",
            HttpMethod.POST to "/api/v1/auth/verify-email",
            HttpMethod.POST to "/api/v1/auth/resend-verification",
            HttpMethod.POST to "/api/v1/auth/login",
            HttpMethod.POST to "/api/v1/auth/forgot-password",
            HttpMethod.POST to "/api/v1/auth/reset-password",
            HttpMethod.GET to "/api/v1/invitations/*",
        )
    }
}
