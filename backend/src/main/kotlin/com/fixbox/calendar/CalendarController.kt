package com.fixbox.calendar

import com.fixbox.common.security.userId
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class CalendarController(private val calendarService: CalendarService) {

    /** Scheduled tasks of all my cars whose start is in `[from, to)`. */
    @GetMapping("/calendar")
    fun all(
        @RequestParam from: Instant,
        @RequestParam to: Instant,
        authentication: Authentication,
    ): List<CalendarEvent> = calendarService.events(authentication.userId(), null, from, to)

    @GetMapping("/projects/{projectId}/calendar")
    fun forProject(
        @PathVariable projectId: UUID,
        @RequestParam from: Instant,
        @RequestParam to: Instant,
        authentication: Authentication,
    ): List<CalendarEvent> = calendarService.events(authentication.userId(), projectId, from, to)
}
