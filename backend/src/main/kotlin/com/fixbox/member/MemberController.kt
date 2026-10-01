package com.fixbox.member

import com.fixbox.common.security.userId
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
@RequestMapping("/api/v1/projects/{projectId}")
class MemberController(private val memberService: MemberService) {

    @GetMapping("/members")
    fun list(@PathVariable projectId: UUID, authentication: Authentication): List<ProjectMember> =
        memberService.list(authentication.userId(), projectId)

    @DeleteMapping("/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun remove(@PathVariable projectId: UUID, @PathVariable userId: UUID, authentication: Authentication) =
        memberService.remove(authentication.userId(), projectId, userId)

    @PostMapping("/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun leave(@PathVariable projectId: UUID, authentication: Authentication) =
        memberService.leave(authentication.userId(), projectId)
}
