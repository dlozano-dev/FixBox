package com.fixbox.auth

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.security.SecureTokens
import com.fixbox.email.EmailService
import com.fixbox.storage.ImageService
import com.fixbox.user.Language
import com.fixbox.user.UserEntity
import com.fixbox.user.CurrentUserDto
import com.fixbox.user.UserRepository
import com.fixbox.user.toCurrentUser
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.AuthenticationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.time.Instant
import java.util.Locale
import java.util.UUID

/** A successful login: the principal to store in the session, and the response body. */
class LoginResult(val authentication: Authentication, val user: CurrentUserDto)

/** Registration, email verification and login (domain.md §3). */
@Service
class AuthService(
    private val users: UserRepository,
    private val tokens: AuthTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val emailService: EmailService,
    private val authenticationManager: AuthenticationManager,
    private val rateLimiter: RateLimiter,
    private val images: ImageService,
    private val clock: Clock,
) {

    @Transactional
    fun register(request: RegisterRequest, clientIp: String) {
        rateLimiter.check(RateLimit.REGISTER, clientIp, request.email)
        val username = request.username.lowercase(Locale.ROOT)
        val email = normalizeEmail(request.email)
        if (users.existsByUsername(username)) throw ApiException(ErrorCode.USERNAME_TAKEN)
        if (users.existsByEmail(email)) throw ApiException(ErrorCode.EMAIL_TAKEN)

        val now = Instant.now(clock)
        val user = UserEntity(
            username = username,
            email = email,
            passwordHash = passwordEncoder.encode(request.password)!!,
            language = request.language ?: Language.EN,
            createdAt = now,
            updatedAt = now,
        )
        try {
            users.saveAndFlush(user)
        } catch (e: DataIntegrityViolationException) {
            // Lost a race with a concurrent registration of the same username or email.
            throw ApiException(if (users.existsByUsername(username)) ErrorCode.USERNAME_TAKEN else ErrorCode.EMAIL_TAKEN)
        }
        sendVerification(user, now)
    }

    @Transactional
    fun verifyEmail(request: VerifyEmailRequest) {
        val now = Instant.now(clock)
        val token = tokens.findByTokenHashAndType(SecureTokens.hash(request.token), AuthTokenType.EMAIL_VERIFICATION)
            ?.takeIf { it.isUsable(now) }
            ?: throw ApiException(ErrorCode.INVALID_TOKEN)
        token.usedAt = now
        val user = users.findById(token.userId).orElseThrow { ApiException(ErrorCode.INVALID_TOKEN) }
        if (!user.emailVerified) {
            user.emailVerified = true
            user.updatedAt = now
        }
    }

    /** Always succeeds: the caller must not learn whether the email exists or is already verified. */
    @Transactional
    fun resendVerification(request: ResendVerificationRequest, clientIp: String) {
        rateLimiter.check(RateLimit.RESEND_VERIFICATION, clientIp, request.email)
        val user = users.findByEmail(normalizeEmail(request.email)) ?: return
        if (user.emailVerified) return
        val now = Instant.now(clock)
        tokens.invalidateOpenTokens(user.id, AuthTokenType.EMAIL_VERIFICATION, now)
        sendVerification(user, now)
    }

    /** Checks the password first, so EMAIL_NOT_VERIFIED is only revealed to someone who knows it. */
    @Transactional(readOnly = true)
    fun login(request: LoginRequest, clientIp: String): LoginResult {
        rateLimiter.check(RateLimit.LOGIN, clientIp, request.email)
        val authenticated = try {
            authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email, request.password),
            )
        } catch (e: AuthenticationException) {
            throw ApiException(ErrorCode.INVALID_CREDENTIALS)
        }
        val user = users.findById(UUID.fromString(authenticated.name))
            .orElseThrow { ApiException(ErrorCode.INVALID_CREDENTIALS) }
        if (!user.emailVerified) throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED)
        // Only the user id goes into the session: no password hash, no UserDetails to keep serializable.
        val principal = UsernamePasswordAuthenticationToken.authenticated(user.id.toString(), null, emptyList())
        return LoginResult(principal, user.toCurrentUser(images))
    }

    /** Always succeeds: the caller must not learn whether the email exists. Unverified users get a link too. */
    @Transactional
    fun forgotPassword(request: ForgotPasswordRequest, clientIp: String) {
        rateLimiter.check(RateLimit.FORGOT_PASSWORD, clientIp, request.email)
        val user = users.findByEmail(normalizeEmail(request.email)) ?: return
        val now = Instant.now(clock)
        tokens.invalidateOpenTokens(user.id, AuthTokenType.PASSWORD_RESET, now)
        val raw = createToken(user, AuthTokenType.PASSWORD_RESET, now)
        val (to, username, language) = Triple(user.email, user.username, user.language)
        afterCommit { emailService.sendPasswordResetEmail(to, username, language, raw) }
    }

    /**
     * Sets the new password and returns the user id, whose other sessions the caller then ends.
     * The mailed link proves inbox ownership, so it also verifies the email (D-34).
     */
    @Transactional
    fun resetPassword(request: ResetPasswordRequest, clientIp: String): UUID {
        rateLimiter.check(RateLimit.RESET_PASSWORD, clientIp)
        val now = Instant.now(clock)
        val token = tokens.findByTokenHashAndType(SecureTokens.hash(request.token), AuthTokenType.PASSWORD_RESET)
            ?.takeIf { it.isUsable(now) }
            ?: throw ApiException(ErrorCode.INVALID_TOKEN)
        val user = users.findById(token.userId).orElseThrow { ApiException(ErrorCode.INVALID_TOKEN) }
        tokens.invalidateOpenTokens(user.id, AuthTokenType.PASSWORD_RESET, now)
        user.passwordHash = passwordEncoder.encode(request.newPassword)!!
        user.emailVerified = true
        user.updatedAt = now
        return user.id
    }

    @Transactional
    fun changePassword(userId: UUID, request: ChangePasswordRequest) {
        val user = users.findById(userId).orElseThrow { ApiException(ErrorCode.AUTHENTICATION_REQUIRED) }
        if (!passwordEncoder.matches(request.currentPassword, user.passwordHash)) {
            throw ApiException(ErrorCode.CURRENT_PASSWORD_INVALID)
        }
        user.passwordHash = passwordEncoder.encode(request.newPassword)!!
        user.updatedAt = Instant.now(clock)
    }

    @Transactional(readOnly = true)
    fun me(userId: UUID): CurrentUserDto =
        users.findById(userId).orElseThrow { ApiException(ErrorCode.AUTHENTICATION_REQUIRED) }.toCurrentUser(images)

    private fun sendVerification(user: UserEntity, now: Instant) {
        val raw = createToken(user, AuthTokenType.EMAIL_VERIFICATION, now)
        val (to, username, language) = Triple(user.email, user.username, user.language)
        afterCommit { emailService.sendVerificationEmail(to, username, language, raw) }
    }

    /** Stores the hash of a new token and returns the raw token (only ever sent by email). */
    private fun createToken(user: UserEntity, type: AuthTokenType, now: Instant): String {
        val raw = SecureTokens.generate()
        tokens.save(
            AuthTokenEntity(
                userId = user.id,
                type = type,
                tokenHash = SecureTokens.hash(raw),
                expiresAt = now.plus(type.lifetime),
                createdAt = now,
            ),
        )
        return raw
    }

    private fun normalizeEmail(email: String) = email.lowercase(Locale.ROOT)

    /** Emails go out only once the token is committed, and SMTP never holds the transaction open. */
    private fun afterCommit(action: () -> Unit) {
        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() = action()
            },
        )
    }
}
