package com.fixbox.task

import com.fixbox.common.security.userId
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

/** Task items; every mutation returns the full `TaskDetail` (docs/api.md §8 Items). */
@RestController
@RequestMapping("/api/v1")
class TaskItemController(private val itemService: TaskItemService) {

    @PostMapping("/tasks/{taskId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @PathVariable taskId: UUID,
        @Valid @RequestBody body: TaskItemInput,
        authentication: Authentication,
    ): TaskDetail = itemService.create(authentication.userId(), taskId, body)

    @PutMapping("/task-items/{itemId}")
    fun update(
        @PathVariable itemId: UUID,
        @Valid @RequestBody body: TaskItemInput,
        authentication: Authentication,
    ): TaskDetail = itemService.update(authentication.userId(), itemId, body)

    @PutMapping("/task-items/{itemId}/available")
    fun setAvailable(
        @PathVariable itemId: UUID,
        @RequestBody body: TaskItemAvailabilityRequest,
        authentication: Authentication,
    ): TaskDetail = itemService.setAvailable(authentication.userId(), itemId, body.available)

    @DeleteMapping("/task-items/{itemId}")
    fun delete(@PathVariable itemId: UUID, authentication: Authentication): TaskDetail =
        itemService.delete(authentication.userId(), itemId)
}
