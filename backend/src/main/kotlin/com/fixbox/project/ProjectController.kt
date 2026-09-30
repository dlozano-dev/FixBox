package com.fixbox.project

import com.fixbox.common.security.userId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/projects")
class ProjectController(private val projectService: ProjectService) {

    @GetMapping
    fun list(authentication: Authentication): List<ProjectSummary> = projectService.list(authentication.userId())

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody body: ProjectInput, authentication: Authentication): ProjectDetail =
        projectService.create(authentication.userId(), body)

    @GetMapping("/{projectId}")
    fun get(@PathVariable projectId: UUID, authentication: Authentication): ProjectDetail =
        projectService.get(authentication.userId(), projectId)

    @PutMapping("/{projectId}")
    fun update(
        @PathVariable projectId: UUID,
        @Valid @RequestBody body: ProjectInput,
        authentication: Authentication,
    ): ProjectDetail = projectService.update(authentication.userId(), projectId, body)

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable projectId: UUID, authentication: Authentication) =
        projectService.delete(authentication.userId(), projectId)
}
