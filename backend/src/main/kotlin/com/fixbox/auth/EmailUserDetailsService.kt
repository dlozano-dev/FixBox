package com.fixbox.auth

import com.fixbox.user.UserRepository
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service
import java.util.Locale

/**
 * Loads users by email for the login `AuthenticationManager`. The returned username is the user id,
 * which becomes the session principal name (see `common/security/CurrentUser.kt`).
 * Email verification is checked by [AuthService.login] only after the password matched.
 */
@Service
class EmailUserDetailsService(private val users: UserRepository) : UserDetailsService {
    override fun loadUserByUsername(email: String): UserDetails {
        val user = users.findByEmail(email.lowercase(Locale.ROOT)) ?: throw UsernameNotFoundException("Unknown email")
        return User.withUsername(user.id.toString())
            .password(user.passwordHash)
            .authorities(emptyList())
            .build()
    }
}
