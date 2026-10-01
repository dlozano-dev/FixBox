package com.fixbox.storage

import com.fixbox.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs the presigned browser flow against the SeaweedFS container: PUT, head, GET, delete. */
class S3ObjectStorageTest : IntegrationTest() {

    @Autowired
    private lateinit var storage: ObjectStorage

    private val http = HttpClient.newHttpClient()
    private val bytes = "RIFF fake webp".toByteArray()

    @Test
    fun `presigned PUT uploads an object that head and presigned GET see`() {
        val key = newKey()
        val before = Instant.now()
        val upload = storage.presignPut(key, "image/webp")

        assertTrue(upload.expiresAt.isAfter(before.plus(Duration.ofMinutes(9))))
        assertTrue(upload.expiresAt.isBefore(before.plus(Duration.ofMinutes(11))))
        assertEquals(200, put(upload.url, "image/webp").statusCode())

        assertEquals(StoredObject("image/webp", bytes.size.toLong()), storage.head(key))

        val download = storage.presignGet(key)
        assertTrue(download.expiresAt.isAfter(before.plus(Duration.ofMinutes(59))))
        val response = http.send(HttpRequest.newBuilder(URI(download.url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
        assertEquals(200, response.statusCode())
        assertTrue(bytes.contentEquals(response.body()))
    }

    @Test
    fun `presigned PUT with another content type is rejected`() {
        val key = newKey()
        val upload = storage.presignPut(key, "image/webp")

        assertNotEquals(200, put(upload.url, "image/png").statusCode())
        assertNull(storage.head(key))
    }

    @Test
    fun `URLs without a signature are denied`() {
        val key = newKey()
        put(storage.presignPut(key, "image/webp").url, "image/webp")

        val unsigned = storage.presignGet(key).url.substringBefore('?')
        val response = http.send(HttpRequest.newBuilder(URI(unsigned)).GET().build(), HttpResponse.BodyHandlers.discarding())
        assertEquals(403, response.statusCode())
    }

    @Test
    fun `head of a missing object is null and delete is idempotent`() {
        val key = newKey()
        assertNull(storage.head(key))
        storage.delete(key)

        put(storage.presignPut(key, "image/webp").url, "image/webp")
        storage.delete(key)
        assertNull(storage.head(key))
        storage.delete(key)
    }

    private fun newKey() = "tests/${UUID.randomUUID()}.webp"

    private fun put(url: String, contentType: String): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI(url))
                .header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
}
