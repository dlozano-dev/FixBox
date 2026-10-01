package com.fixbox.auth

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.Bucket
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Limits from docs/backend.md §5 (later tasks add theirs). Each action has its own buckets per client IP and per email. */
enum class RateLimit(val capacity: Long, val period: Duration) {
    LOGIN(10, Duration.ofMinutes(1)),
    REGISTER(5, Duration.ofHours(1)),
    RESEND_VERIFICATION(5, Duration.ofHours(1)),
    FORGOT_PASSWORD(5, Duration.ofHours(1)),
    /** Per IP only: the request carries a token, not an email (D-34). */
    RESET_PASSWORD(5, Duration.ofHours(1)),
    /** Per IP only, like reset-password (D-48). */
    INVITATION_ACCEPT(20, Duration.ofHours(1)),
}

/** In-memory Bucket4j rate limiting (single instance, D-04). Throws RATE_LIMITED when a bucket is empty. */
@Component
class RateLimiter {
    private val buckets = ConcurrentHashMap<String, Bucket>()

    fun check(limit: RateLimit, clientIp: String, email: String? = null) {
        val ipAllowed = consume("${limit.name}:ip:$clientIp", limit)
        val emailAllowed = email == null || consume("${limit.name}:email:${email.lowercase(Locale.ROOT)}", limit)
        if (!ipAllowed || !emailAllowed) throw ApiException(ErrorCode.RATE_LIMITED)
    }

    /** Tests only: every test starts with full buckets. */
    fun reset() = buckets.clear()

    private fun consume(key: String, limit: RateLimit): Boolean =
        buckets.computeIfAbsent(key) {
            Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(limit.capacity).refillIntervally(limit.capacity, limit.period).build())
                .build()
        }.tryConsume(1)
}
