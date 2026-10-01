package com.fixbox.storage

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.Instant

/** Two presigned PUT URLs (full + thumb, `image/webp`), valid 10 min (docs/api.md §3). */
data class UploadTarget(
    val storageKey: String,
    val uploadUrl: String,
    val thumbStorageKey: String,
    val thumbUploadUrl: String,
    val expiresAt: Instant,
)

/** Confirms an upload of an [UploadTarget]; width/height are the full image's (longest side ≤ 3840 px = UHD, domain.md §5, D-56). */
data class ImageConfirm(
    val storageKey: String,
    val thumbStorageKey: String,
    @field:Min(1) @field:Max(IMAGE_MAX_SIDE_PX) val width: Int,
    @field:Min(1) @field:Max(IMAGE_MAX_SIDE_PX) val height: Int,
)

const val IMAGE_MAX_SIDE_PX = 3840L
