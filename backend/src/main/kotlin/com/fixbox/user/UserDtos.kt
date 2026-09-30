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
    /** Null until an avatar is uploaded (FIX-061). */
    val avatar: ImageUrls?,
)

data class UpdateSettingsRequest(
    val language: Language,
)
