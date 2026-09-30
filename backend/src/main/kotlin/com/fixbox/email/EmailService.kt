package com.fixbox.email

import com.fixbox.user.Language

/**
 * Sends the transactional emails of the auth flows. [token] is the raw token (never logged or stored);
 * implementations build the frontend link from `fixbox.app-base-url`.
 */
interface EmailService {
    fun sendVerificationEmail(to: String, username: String, language: Language, token: String)

    fun sendPasswordResetEmail(to: String, username: String, language: Language, token: String)
}
