package com.fixbox.auth

import com.fixbox.common.security.userId
import com.fixbox.user.CurrentUserDto
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy
import org.springframework.security.web.context.SecurityContextRepository
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService,
    private val sessionAuthenticationStrategy: SessionAuthenticationStrategy,
    private val securityContextRepository: SecurityContextRepository,
    private val sessionInvalidator: SessionInvalidator,
) {
    private val logoutHandler = SecurityContextLogoutHandler()

    /** Token for the `X-XSRF-TOKEN` header of every mutation (docs/api.md §1). */
    @GetMapping("/csrf", produces = [MediaType.APPLICATION_JSON_VALUE])
    fun csrf(csrfToken: CsrfToken) = CsrfTokenResponse(csrfToken.token)

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody body: RegisterRequest, request: HttpServletRequest) =
        authService.register(body, request.remoteAddr)

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun verifyEmail(@Valid @RequestBody body: VerifyEmailRequest) = authService.verifyEmail(body)

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun resendVerification(@Valid @RequestBody body: ResendVerificationRequest, request: HttpServletRequest) =
        authService.resendVerification(body, request.remoteAddr)

    /** Session handling as in docs/backend.md §5: rotate the session id and CSRF token, then store the context. */
    @PostMapping("/login")
    fun login(
        @Valid @RequestBody body: LoginRequest,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): CurrentUserDto {
        val result = authService.login(body, request.remoteAddr)
        sessionAuthenticationStrategy.onAuthentication(result.authentication, request, response)
        val context = SecurityContextHolder.createEmptyContext().apply { authentication = result.authentication }
        SecurityContextHolder.setContext(context)
        securityContextRepository.saveContext(context, request, response)
        return result.user
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(request: HttpServletRequest, response: HttpServletResponse, authentication: Authentication) =
        logoutHandler.logout(request, response, authentication)

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun forgotPassword(@Valid @RequestBody body: ForgotPasswordRequest, request: HttpServletRequest) =
        authService.forgotPassword(body, request.remoteAddr)

    /** Sessions are deleted after the password transaction has committed. */
    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun resetPassword(@Valid @RequestBody body: ResetPasswordRequest, request: HttpServletRequest) {
        val userId = authService.resetPassword(body, request.remoteAddr)
        sessionInvalidator.invalidateOtherSessions(userId, request.getSession(false)?.id)
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun changePassword(
        @Valid @RequestBody body: ChangePasswordRequest,
        request: HttpServletRequest,
        authentication: Authentication,
    ) {
        val userId = authentication.userId()
        authService.changePassword(userId, body)
        sessionInvalidator.invalidateOtherSessions(userId, request.getSession(false)?.id)
    }

    @GetMapping("/me")
    fun me(authentication: Authentication): CurrentUserDto = authService.me(authentication.userId())
}
