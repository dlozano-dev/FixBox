package com.fixbox.task

import com.fixbox.common.security.userId
import com.fixbox.common.web.PageResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class TaskController(private val taskService: TaskService) {

    /** `status` accepts a comma list (`?status=TODO,READY`); without it COMPLETED tasks are left out. */
    @GetMapping("/projects/{projectId}/tasks")
    fun list(
        @PathVariable projectId: UUID,
        @RequestParam(required = false) category: TaskCategory?,
        @RequestParam(required = false) status: List<TaskStatus>?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "50") @Min(1) @Max(100) size: Int,
        authentication: Authentication,
    ): PageResponse<TaskSummary> =
        taskService.list(authentication.userId(), projectId, category, status, page, size)

    @PostMapping("/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @PathVariable projectId: UUID,
        @Valid @RequestBody body: TaskInput,
        authentication: Authentication,
    ): TaskDetail = taskService.create(authentication.userId(), projectId, body)

    @PutMapping("/projects/{projectId}/tasks/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reorder(
        @PathVariable projectId: UUID,
        @Valid @RequestBody body: ReorderTasksRequest,
        authentication: Authentication,
    ) = taskService.reorder(authentication.userId(), projectId, body)

    @GetMapping("/tasks/{taskId}")
    fun get(@PathVariable taskId: UUID, authentication: Authentication): TaskDetail =
        taskService.get(authentication.userId(), taskId)

    @PutMapping("/tasks/{taskId}")
    fun update(
        @PathVariable taskId: UUID,
        @Valid @RequestBody body: TaskInput,
        authentication: Authentication,
    ): TaskDetail = taskService.update(authentication.userId(), taskId, body)

    @DeleteMapping("/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable taskId: UUID, authentication: Authentication) =
        taskService.delete(authentication.userId(), taskId)
}
