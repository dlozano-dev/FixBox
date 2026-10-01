package com.fixbox.task

import com.fixbox.common.security.userId
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Join / leave a task as the current user (docs/api.md §8 Workflow and participants). */
@RestController
@RequestMapping("/api/v1/tasks/{taskId}/participants/me")
class TaskParticipantController(private val participantService: TaskParticipantService) {

    @PostMapping
    fun join(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        participantService.join(authentication.userId(), taskId)

    @DeleteMapping
    fun leave(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        participantService.leave(authentication.userId(), taskId)
}
