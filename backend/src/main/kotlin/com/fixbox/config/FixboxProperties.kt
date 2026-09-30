package com.fixbox.config

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

/** All custom `fixbox.*` settings. Values come from environment variables (see root `.env.example`). */
@Validated
@ConfigurationProperties(prefix = "fixbox")
data class FixboxProperties(
    /** Frontend origin used to build links in emails and invitations. */
    @field:NotBlank val appBaseUrl: String,
    val cookieSecure: Boolean = false,
    @field:Valid val cors: Cors,
    @field:Valid val mail: Mail,
    @field:Valid val storage: Storage,
) {
    data class Cors(
        @field:NotEmpty val allowedOrigins: List<String>,
    )

    data class Mail(
        @field:NotBlank val from: String,
    )

    data class Storage(
        @field:NotBlank val endpoint: String,
        @field:NotBlank val region: String,
        @field:NotBlank val bucket: String,
        @field:NotBlank val accessKey: String,
        @field:NotBlank val secretKey: String,
        /** Local only: create the bucket at startup. */
        val createBucket: Boolean = false,
    ) {
        override fun toString() = "Storage(endpoint=$endpoint, region=$region, bucket=$bucket, createBucket=$createBucket)"
    }
}
