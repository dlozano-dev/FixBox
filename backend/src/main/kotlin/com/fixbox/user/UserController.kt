package com.fixbox.user

import com.fixbox.common.security.userId
import jakarta.validation.Valid
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users/me")
class UserController(private val userService: UserService) {

    @PutMapping("/settings")
    fun updateSettings(
        @Valid @RequestBody body: UpdateSettingsRequest,
        authentication: Authentication,
    ): CurrentUserDto = userService.updateSettings(authentication.userId(), body)
}
