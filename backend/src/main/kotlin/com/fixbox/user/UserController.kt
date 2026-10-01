package com.fixbox.user

import com.fixbox.common.security.userId
import com.fixbox.storage.ImageConfirm
import com.fixbox.storage.UploadTarget
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users/me")
class UserController(private val userService: UserService) {

    @PutMapping("/settings")
    fun updateSettings(
        @Valid @RequestBody body: UpdateSettingsRequest,
        authentication: Authentication,
    ): CurrentUserDto = userService.updateSettings(authentication.userId(), body)

    @PostMapping("/avatar/upload-url")
    fun avatarUploadUrl(authentication: Authentication): UploadTarget =
        userService.avatarUploadTarget(authentication.userId())

    @PutMapping("/avatar")
    fun confirmAvatar(@Valid @RequestBody body: ImageConfirm, authentication: Authentication): CurrentUserDto =
        userService.confirmAvatar(authentication.userId(), body)

    @DeleteMapping("/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteAvatar(authentication: Authentication) = userService.deleteAvatar(authentication.userId())
}
