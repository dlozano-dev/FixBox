package com.fixbox.storage

import com.fixbox.project.FuelType
import com.fixbox.project.ImageSlot
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectImageRepository
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import com.jayway.jsonpath.JsonPath
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Car image slots and avatars: upload target, confirm checks, replacement and deletion cleanup (api.md §5 §6, D-53). */
class ImageApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var projectImages: ProjectImageRepository

    @Autowired
    private lateinit var storage: ObjectStorage

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val http = HttpClient.newHttpClient()

    private lateinit var owner: UserEntity
    private lateinit var friend: UserEntity
    private lateinit var car: ProjectEntity

    @BeforeEach
    fun setUp() {
        cleanUp()
        owner = user("demo")
        friend = user("friend")
        user("stranger")
        car = car(owner)
        members.save(ProjectMemberEntity(projectId = car.id, userId = friend.id, role = ProjectRole.MEMBER, joinedAt = Instant.now()))
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `owner uploads a slot image that the car detail, list and invitation preview show`() {
        val browser = loggedIn("demo")
        val target = uploadTarget(browser, slotPath(ImageSlot.MAIN))
        assertTrue(target.key.matches(Regex("projects/${car.id}/MAIN/[0-9a-f-]{36}\\.webp")))
        assertEquals(target.key.removeSuffix(".webp") + "_thumb.webp", target.thumbKey)

        upload(target)
        browser.put(slotPath(ImageSlot.MAIN), confirm(target)).andExpect {
            status { isOk() }
            jsonPath("$.url") { isString() }
            jsonPath("$.thumbUrl") { isString() }
        }

        val saved = projectImages.findByProjectIdAndSlot(car.id, ImageSlot.MAIN)!!
        assertEquals(target.key, saved.storageKey)
        assertEquals(FULL.size, saved.sizeBytes)
        assertEquals(1600, saved.width)

        val detail = browser.get("/api/v1/projects/${car.id}").andExpect {
            status { isOk() }
            jsonPath("$.images.EXTERIOR") { doesNotExist() }
        }.andReturn().response.contentAsString
        val url = JsonPath.read<String>(detail, "$.images.MAIN.url")
        assertEquals(200, download(url).statusCode())
        assertTrue(FULL.contentEquals(download(url).body()))

        // The presigned URL is reused, so polling does not defeat the browser cache (D-53).
        loggedIn("friend").get("/api/v1/projects").andExpect {
            jsonPath("$[0].mainImage.url") { value(url) }
        }

        val invitation = browser.post("/api/v1/projects/${car.id}/invitations").andReturn().response.contentAsString
        val token = JsonPath.read<String>(invitation, "$.url").substringAfterLast('/')
        Browser(mockMvc).get("/api/v1/invitations/$token").andExpect {
            jsonPath("$.project.mainImageThumbUrl") { value(JsonPath.read<String>(detail, "$.images.MAIN.thumbUrl")) }
        }
    }

    @Test
    fun `replacing a slot image deletes the old objects, confirming the same keys again changes nothing`() {
        val browser = loggedIn("demo")
        val first = uploadTarget(browser, slotPath(ImageSlot.ENGINE)).also(::upload)
        browser.put(slotPath(ImageSlot.ENGINE), confirm(first)).andExpect { status { isOk() } }
        browser.put(slotPath(ImageSlot.ENGINE), confirm(first)).andExpect { status { isOk() } }
        assertNotNull(storage.head(first.key))

        val second = uploadTarget(browser, slotPath(ImageSlot.ENGINE)).also(::upload)
        browser.put(slotPath(ImageSlot.ENGINE), confirm(second)).andExpect { status { isOk() } }

        assertEquals(second.key, projectImages.findByProjectId(car.id).single().storageKey)
        assertNull(storage.head(first.key))
        assertNull(storage.head(first.thumbKey))
        assertNotNull(storage.head(second.thumbKey))
    }

    @Test
    fun `confirm rejects missing objects, foreign keys and oversized thumbnails`() {
        val browser = loggedIn("demo")
        val target = uploadTarget(browser, slotPath(ImageSlot.EXTERIOR))
        browser.put(slotPath(ImageSlot.EXTERIOR), confirm(target)).andExpectError(422, "IMAGE_UPLOAD_INVALID")

        upload(target)
        browser.put(slotPath(ImageSlot.INTERIOR), confirm(target)).andExpectError(422, "IMAGE_UPLOAD_INVALID")
        val otherThumb = target.copy(thumbKey = "projects/${car.id}/EXTERIOR/${UUID.randomUUID()}_thumb.webp")
        browser.put(slotPath(ImageSlot.EXTERIOR), confirm(otherThumb)).andExpectError(422, "IMAGE_UPLOAD_INVALID")

        val big = uploadTarget(browser, slotPath(ImageSlot.EXTERIOR))
        upload(big, thumb = ByteArray(1024 * 1024 + 1))
        browser.put(slotPath(ImageSlot.EXTERIOR), confirm(big)).andExpectError(422, "IMAGE_UPLOAD_INVALID")

        browser.put(slotPath(ImageSlot.EXTERIOR), confirm(target, width = 2049)).andExpectError(400, "VALIDATION_ERROR")
        browser.post("/api/v1/projects/${car.id}/images/WHEELS/upload-url").andExpectError(400, "MALFORMED_REQUEST")
        assertEquals(0, projectImages.count())
    }

    @Test
    fun `only the owner manages images and strangers do not see the car`() {
        val member = loggedIn("friend")
        member.post("${slotPath(ImageSlot.MAIN)}/upload-url").andExpectError(403, "PROJECT_OWNER_REQUIRED")
        member.delete(slotPath(ImageSlot.MAIN)).andExpectError(403, "PROJECT_OWNER_REQUIRED")

        val stranger = loggedIn("stranger")
        stranger.post("${slotPath(ImageSlot.MAIN)}/upload-url").andExpectError(404, "PROJECT_NOT_FOUND")
        val target = Target("projects/${car.id}/MAIN/${UUID.randomUUID()}.webp", "x", "y", "z")
        stranger.put(slotPath(ImageSlot.MAIN), confirm(target)).andExpectError(404, "PROJECT_NOT_FOUND")
    }

    @Test
    fun `deleting a slot or the car deletes the stored objects`() {
        val browser = loggedIn("demo")
        val main = uploadTarget(browser, slotPath(ImageSlot.MAIN)).also(::upload)
        browser.put(slotPath(ImageSlot.MAIN), confirm(main)).andExpect { status { isOk() } }
        val interior = uploadTarget(browser, slotPath(ImageSlot.INTERIOR)).also(::upload)
        browser.put(slotPath(ImageSlot.INTERIOR), confirm(interior)).andExpect { status { isOk() } }

        browser.delete(slotPath(ImageSlot.MAIN)).andExpect { status { isNoContent() } }
        browser.delete(slotPath(ImageSlot.MAIN)).andExpect { status { isNoContent() } }
        assertNull(storage.head(main.key))
        assertNull(storage.head(main.thumbKey))
        browser.get("/api/v1/projects/${car.id}").andExpect {
            jsonPath("$.images.MAIN") { doesNotExist() }
            jsonPath("$.images.INTERIOR.thumbUrl") { isString() }
        }

        browser.delete("/api/v1/projects/${car.id}").andExpect { status { isNoContent() } }
        assertNull(storage.head(interior.key))
        assertNull(storage.head(interior.thumbKey))
        assertEquals(0, projectImages.count())
    }

    @Test
    fun `avatar upload shows on the current user and on member lists, replacing and deleting clean up`() {
        val browser = loggedIn("friend")
        val first = uploadTarget(browser, AVATAR).also(::upload)
        assertTrue(first.key.matches(Regex("users/${friend.id}/avatar/[0-9a-f-]{36}\\.webp")))
        browser.put(AVATAR, confirm(first)).andExpect {
            status { isOk() }
            jsonPath("$.username") { value("friend") }
            jsonPath("$.avatar.url") { isString() }
        }
        browser.me().andExpect { jsonPath("$.avatar.thumbUrl") { isString() } }
        loggedIn("demo").get("/api/v1/projects/${car.id}/members").andExpect {
            jsonPath("$[0].user.avatarThumbUrl") { doesNotExist() }
            jsonPath("$[1].user.avatarThumbUrl") { isString() }
        }

        // Another user's keys are not accepted.
        loggedIn("demo").put(AVATAR, confirm(first)).andExpectError(422, "IMAGE_UPLOAD_INVALID")

        val second = uploadTarget(browser, AVATAR).also(::upload)
        browser.put(AVATAR, confirm(second)).andExpect { status { isOk() } }
        assertNull(storage.head(first.key))
        assertEquals(second.thumbKey, users.findById(friend.id).get().avatarThumbKey)

        browser.delete(AVATAR).andExpect { status { isNoContent() } }
        browser.delete(AVATAR).andExpect { status { isNoContent() } }
        assertNull(storage.head(second.key))
        assertNull(storage.head(second.thumbKey))
        browser.me().andExpect { jsonPath("$.avatar") { value(null) } }
    }

    private data class Target(val key: String, val uploadUrl: String, val thumbKey: String, val thumbUploadUrl: String)

    private fun uploadTarget(browser: Browser, path: String): Target {
        val uploadPath = if (path == AVATAR) "$AVATAR/upload-url" else "$path/upload-url"
        val json = browser.post(uploadPath).andExpect {
            status { isOk() }
            jsonPath("$.expiresAt") { isString() }
        }.andReturn().response.contentAsString
        return Target(
            key = JsonPath.read(json, "$.storageKey"),
            uploadUrl = JsonPath.read(json, "$.uploadUrl"),
            thumbKey = JsonPath.read(json, "$.thumbStorageKey"),
            thumbUploadUrl = JsonPath.read(json, "$.thumbUploadUrl"),
        )
    }

    private fun upload(target: Target) = upload(target, THUMB)

    private fun upload(target: Target, thumb: ByteArray) {
        assertEquals(200, put(target.uploadUrl, FULL).statusCode())
        assertEquals(200, put(target.thumbUploadUrl, thumb).statusCode())
    }

    private fun confirm(target: Target, width: Int = 1600) =
        """{ "storageKey": "${target.key}", "thumbStorageKey": "${target.thumbKey}", "width": $width, "height": 900 }"""

    private fun put(url: String, bytes: ByteArray): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI(url)).header("Content-Type", "image/webp").PUT(HttpRequest.BodyPublishers.ofByteArray(bytes)).build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    private fun download(url: String): HttpResponse<ByteArray> =
        http.send(HttpRequest.newBuilder(URI(url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray())

    private fun slotPath(slot: ImageSlot) = "/api/v1/projects/${car.id}/images/$slot"

    private fun car(owner: UserEntity): ProjectEntity {
        val now = Instant.now()
        val project = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Honda", model = "Civic", year = 1996, fuelType = FuelType.PETROL,
                createdAt = now, updatedAt = now,
            ),
        )
        members.save(ProjectMemberEntity(projectId = project.id, userId = owner.id, role = ProjectRole.OWNER, joinedAt = now))
        return project
    }

    private fun user(username: String): UserEntity {
        val now = Instant.now()
        return users.save(
            UserEntity(
                username = username,
                email = "$username@fixbox.local",
                passwordHash = passwordEncoder.encode(PASSWORD)!!,
                emailVerified = true,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private fun loggedIn(username: String) = Browser(mockMvc).apply {
        fetchCsrfToken()
        login("$username@fixbox.local", PASSWORD).andExpect { status { isOk() } }
        fetchCsrfToken()
    }

    companion object {
        private const val PASSWORD = "Password123"
        private const val AVATAR = "/api/v1/users/me/avatar"
        private val FULL = "RIFF full webp".toByteArray()
        private val THUMB = "RIFF thumb".toByteArray()
    }
}
