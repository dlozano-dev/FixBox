package com.fixbox.storage

import java.time.Duration
import java.time.Instant

/**
 * Private S3-compatible bucket (SeaweedFS locally, Cloudflare R2 in production; docs/infrastructure.md §3).
 * Browsers upload and download directly with presigned URLs; the backend only signs, inspects and deletes.
 */
interface ObjectStorage {
    /** URL for one `PUT` of [key]; the client must send exactly [contentType] as `Content-Type`. */
    fun presignPut(key: String, contentType: String, validity: Duration = UPLOAD_URL_VALIDITY): PresignedUrl

    fun presignGet(key: String, validity: Duration = DOWNLOAD_URL_VALIDITY): PresignedUrl

    /** Metadata of [key], or null when the object does not exist. */
    fun head(key: String): StoredObject?

    /** Deletes [key]; a missing object is not an error. */
    fun delete(key: String)

    companion object {
        /** docs/api.md `UploadTarget`. */
        val UPLOAD_URL_VALIDITY: Duration = Duration.ofMinutes(10)

        /** docs/api.md `ImageUrls`. */
        val DOWNLOAD_URL_VALIDITY: Duration = Duration.ofHours(1)
    }
}

data class PresignedUrl(val url: String, val expiresAt: Instant)

data class StoredObject(val contentType: String?, val sizeBytes: Long)
