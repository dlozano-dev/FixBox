package com.fixbox.user

import com.fixbox.common.web.ImageUrls
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

@Schema(name = "CurrentUser")
data class CurrentUserDto(
    val id: UUID,
    val username: String,
    val email: String,
    val language: Language,
    val emailVerified: Boolean,
    /** Null without an avatar. */
    val avatar: ImageUrls?,
)

data class UpdateSettingsRequest(
    val language: Language,
)

/** Another user as shown next to cars, tasks and members (docs/api.md §3). */
data class UserRef(
    val id: UUID,
    val username: String,
    /** Null without an avatar. */
    val avatarThumbUrl: String?,
)
