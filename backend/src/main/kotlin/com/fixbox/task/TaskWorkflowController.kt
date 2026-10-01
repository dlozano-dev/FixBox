package com.fixbox.task

import com.fixbox.common.security.userId
import jakarta.validation.Valid
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Status changes of a task; every one returns the full `TaskDetail` (docs/api.md §8 Workflow and participants). */
@RestController
@RequestMapping("/api/v1/tasks/{taskId}")
class TaskWorkflowController(private val workflowService: TaskWorkflowService) {

    @PostMapping("/schedule")
    fun schedule(
        @PathVariable taskId: UUID,
        @Valid @RequestBody body: ScheduleTaskRequest,
        authentication: Authentication,
    ): TaskDetail = workflowService.schedule(authentication.userId(), taskId, body)

    @DeleteMapping("/schedule")
    fun unschedule(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        workflowService.unschedule(authentication.userId(), taskId)

    @PostMapping("/start")
    fun start(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        workflowService.start(authentication.userId(), taskId)

    @PostMapping("/stop")
    fun stop(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        workflowService.stop(authentication.userId(), taskId)

    @PostMapping("/complete")
    fun complete(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        workflowService.complete(authentication.userId(), taskId)
}
