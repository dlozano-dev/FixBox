package com.fixbox.project

import com.fixbox.common.security.userId
import com.fixbox.common.web.ImageUrls
import com.fixbox.storage.ImageConfirm
import com.fixbox.storage.UploadTarget
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/projects/{projectId}/images/{slot}")
class ProjectImageController(private val projectImageService: ProjectImageService) {

    @PostMapping("/upload-url")
    fun uploadUrl(
        @PathVariable projectId: UUID,
        @PathVariable slot: ImageSlot,
        authentication: Authentication,
    ): UploadTarget = projectImageService.uploadTarget(authentication.userId(), projectId, slot)

    @PutMapping
    fun confirm(
        @PathVariable projectId: UUID,
        @PathVariable slot: ImageSlot,
        @Valid @RequestBody body: ImageConfirm,
        authentication: Authentication,
    ): ImageUrls = projectImageService.confirm(authentication.userId(), projectId, slot, body)

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable projectId: UUID, @PathVariable slot: ImageSlot, authentication: Authentication) =
        projectImageService.delete(authentication.userId(), projectId, slot)
}
