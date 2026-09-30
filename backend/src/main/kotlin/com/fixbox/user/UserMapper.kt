package com.fixbox.user

// TODO(FIX-061): presign the avatar keys into ImageUrls.
fun UserEntity.toCurrentUser() = CurrentUserDto(
    id = id,
    username = username,
    email = email,
    language = language,
    emailVerified = emailVerified,
    avatar = null,
)

// TODO(FIX-061): presign the avatar thumb key.
fun UserEntity.toUserRef() = UserRef(id = id, username = username, avatarThumbUrl = null)
