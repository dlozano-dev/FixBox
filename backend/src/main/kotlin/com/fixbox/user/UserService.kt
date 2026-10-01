package com.fixbox.user

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.storage.ImageConfirm
import com.fixbox.storage.ImageService
import com.fixbox.storage.UploadTarget
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** The logged-in user's own settings and avatar (docs/api.md §5, D-53). */
@Service
class UserService(
    private val users: UserRepository,
    private val images: ImageService,
    private val clock: Clock,
) {

    @Transactional
    fun updateSettings(userId: UUID, request: UpdateSettingsRequest): CurrentUserDto {
        val user = load(userId)
        if (user.language != request.language) {
            user.language = request.language
            user.updatedAt = Instant.now(clock)
        }
        return user.toCurrentUser(images)
    }

    @Transactional(readOnly = true)
    fun avatarUploadTarget(userId: UUID): UploadTarget {
        load(userId)
        return images.uploadTarget(avatarPrefix(userId))
    }

    /** Sets the uploaded pair as avatar; a replaced pair is deleted from storage after commit. */
    @Transactional
    fun confirmAvatar(userId: UUID, confirm: ImageConfirm): CurrentUserDto {
        val user = load(userId)
        if (user.avatarKey == confirm.storageKey && user.avatarThumbKey == confirm.thumbStorageKey) {
            return user.toCurrentUser(images)
        }
        images.verify(avatarPrefix(userId), confirm)
        images.deleteAfterCommit(listOfNotNull(user.avatarKey, user.avatarThumbKey))
        user.avatarKey = confirm.storageKey
        user.avatarThumbKey = confirm.thumbStorageKey
        user.updatedAt = Instant.now(clock)
        return user.toCurrentUser(images)
    }

    /** Idempotent: no avatar is a no-op. */
    @Transactional
    fun deleteAvatar(userId: UUID) {
        val user = load(userId)
        if (user.avatarKey == null && user.avatarThumbKey == null) return
        images.deleteAfterCommit(listOfNotNull(user.avatarKey, user.avatarThumbKey))
        user.avatarKey = null
        user.avatarThumbKey = null
        user.updatedAt = Instant.now(clock)
    }

    private fun load(userId: UUID): UserEntity =
        users.findById(userId).orElseThrow { ApiException(ErrorCode.AUTHENTICATION_REQUIRED) }

    private fun avatarPrefix(userId: UUID) = "users/$userId/avatar"
}
