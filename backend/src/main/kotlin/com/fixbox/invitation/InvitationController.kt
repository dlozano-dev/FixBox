package com.fixbox.invitation

import com.fixbox.common.security.userId
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class InvitationController(private val invitationService: InvitationService) {

    @GetMapping("/projects/{projectId}/invitations")
    fun list(@PathVariable projectId: UUID, authentication: Authentication): List<InvitationSummary> =
        invitationService.listActive(authentication.userId(), projectId)

    @PostMapping("/projects/{projectId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@PathVariable projectId: UUID, authentication: Authentication): CreatedInvitation =
        invitationService.create(authentication.userId(), projectId)

    @DeleteMapping("/projects/{projectId}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun revoke(@PathVariable projectId: UUID, @PathVariable invitationId: UUID, authentication: Authentication) =
        invitationService.revoke(authentication.userId(), projectId, invitationId)

    /** Public (🌐): anonymous callers get a null [authentication]. */
    @GetMapping("/invitations/{token}")
    fun preview(@PathVariable token: String, authentication: Authentication?): InvitationPreview =
        invitationService.preview(token, authentication?.userId())

    @PostMapping("/invitations/{token}/accept")
    fun accept(
        @PathVariable token: String,
        authentication: Authentication,
        request: HttpServletRequest,
    ): AcceptedInvitation = invitationService.accept(token, authentication.userId(), request.remoteAddr)
}
