package com.fixbox.user

import com.fixbox.storage.ImageService

fun UserEntity.toCurrentUser(images: ImageService) = CurrentUserDto(
    id = id,
    username = username,
    email = email,
    language = language,
    emailVerified = emailVerified,
    avatar = avatarKey?.let { key -> avatarThumbKey?.let { images.urls(key, it) } },
)

fun UserEntity.toUserRef(images: ImageService) =
    UserRef(id = id, username = username, avatarThumbUrl = avatarThumbKey?.let(images::signedUrl))
