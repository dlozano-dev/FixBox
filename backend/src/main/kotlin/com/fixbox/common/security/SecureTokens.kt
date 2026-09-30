package com.fixbox.common.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Random tokens sent to users (verification, reset, invitations). Store only [hash]; never log the raw token. */
object SecureTokens {
    private const val TOKEN_BYTES = 32
    private val random = SecureRandom()

    /** 32 random bytes, base64url without padding. */
    fun generate(): String {
        val bytes = ByteArray(TOKEN_BYTES).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** SHA-256 of the raw token as sent to the user. */
    fun hash(token: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
}
