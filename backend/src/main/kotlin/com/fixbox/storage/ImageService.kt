package com.fixbox.storage

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.web.ImageUrls
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The browser-upload image flow shared by car slots and avatars (domain.md §5, api.md §6, D-53).
 * Every image is a pair of WebP objects under one key prefix: `{prefix}/{uuid}.webp` and `{prefix}/{uuid}_thumb.webp`.
 */
@Service
class ImageService(
    private val storage: ObjectStorage,
    private val clock: Clock,
) {

    private val signedUrls = ConcurrentHashMap<String, PresignedUrl>()

    fun uploadTarget(prefix: String): UploadTarget {
        val id = UUID.randomUUID()
        val key = "$prefix/$id.webp"
        val thumbKey = "$prefix/${id}_thumb.webp"
        val upload = storage.presignPut(key, WEBP)
        val thumbUpload = storage.presignPut(thumbKey, WEBP)
        return UploadTarget(
            storageKey = key,
            uploadUrl = upload.url,
            thumbStorageKey = thumbKey,
            thumbUploadUrl = thumbUpload.url,
            expiresAt = minOf(upload.expiresAt, thumbUpload.expiresAt),
        )
    }

    /**
     * Checks that [confirm] names a key pair issued under [prefix] and that both objects were uploaded as WebP
     * within the size limits; returns the full image's size in bytes. Anything else is `IMAGE_UPLOAD_INVALID`.
     */
    fun verify(prefix: String, confirm: ImageConfirm): Long {
        val id = Regex("${Regex.escape(prefix)}/([0-9a-f-]{36})\\.webp").matchEntire(confirm.storageKey)?.groupValues?.get(1)
        if (id == null || confirm.thumbStorageKey != "$prefix/${id}_thumb.webp") invalid()
        val full = storage.head(confirm.storageKey)?.takeIf { it.isWebp() && it.sizeBytes <= FULL_MAX_BYTES } ?: invalid()
        storage.head(confirm.thumbStorageKey)?.takeIf { it.isWebp() && it.sizeBytes <= THUMB_MAX_BYTES } ?: invalid()
        return full.sizeBytes
    }

    fun urls(key: String, thumbKey: String) = ImageUrls(url = signedUrl(key), thumbUrl = signedUrl(thumbKey))

    /**
     * Presigned GET URL, reused while it is still valid for at least [MIN_REMAINING_VALIDITY]: polled responses then
     * keep the same URL and the browser cache keeps working (D-53).
     */
    fun signedUrl(key: String): String {
        val now = Instant.now(clock)
        val cached = signedUrls[key]
        if (cached != null && cached.expiresAt.isAfter(now.plus(MIN_REMAINING_VALIDITY))) return cached.url
        if (signedUrls.size >= MAX_CACHED_URLS) signedUrls.values.removeIf { !it.expiresAt.isAfter(now.plus(MIN_REMAINING_VALIDITY)) }
        return storage.presignGet(key).also { signedUrls[key] = it }.url
    }

    /** Deletes [keys] once the current transaction commits; failures are only logged (infrastructure.md §3). */
    fun deleteAfterCommit(keys: Collection<String>) {
        if (keys.isEmpty()) return
        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() = keys.forEach(::deleteQuietly)
            },
        )
    }

    private fun deleteQuietly(key: String) {
        signedUrls.remove(key)
        try {
            storage.delete(key)
        } catch (e: Exception) {
            log.warn("Could not delete stored object {}", key, e)
        }
    }

    private fun StoredObject.isWebp() = contentType == WEBP

    private fun invalid(): Nothing = throw ApiException(ErrorCode.IMAGE_UPLOAD_INVALID)

    private companion object {
        const val WEBP = "image/webp"
        const val FULL_MAX_BYTES = 10L * 1024 * 1024
        const val THUMB_MAX_BYTES = 1L * 1024 * 1024
        const val MAX_CACHED_URLS = 10_000
        val MIN_REMAINING_VALIDITY: Duration = Duration.ofMinutes(30)
        val log = LoggerFactory.getLogger(ImageService::class.java)
    }
}
