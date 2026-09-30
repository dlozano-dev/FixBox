package com.fixbox.auth

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.security.SecureTokens
import com.fixbox.email.EmailService
import com.fixbox.user.Language
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.time.Instant
import java.util.Locale

/** Registration and email verification (domain.md §3). */
@Service
class AuthService(
    private val users: UserRepository,
    private val tokens: AuthTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val emailService: EmailService,
    private val clock: Clock,
) {

    @Transactional
    fun register(request: RegisterRequest) {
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
    fun resendVerification(request: ResendVerificationRequest) {
        val user = users.findByEmail(normalizeEmail(request.email)) ?: return
        if (user.emailVerified) return
        val now = Instant.now(clock)
        tokens.invalidateOpenTokens(user.id, AuthTokenType.EMAIL_VERIFICATION, now)
        sendVerification(user, now)
    }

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
