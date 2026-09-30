package com.fixbox.email

import com.fixbox.config.FixboxProperties
import com.fixbox.user.Language
import jakarta.mail.MessagingException
import org.slf4j.LoggerFactory
import org.springframework.mail.MailException
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.stereotype.Service
import org.springframework.web.util.UriComponentsBuilder

/**
 * [EmailService] over Spring Mail (Mailpit locally, an SMTP provider in prod).
 * Send failures are logged and swallowed: callers answer the same way whether or not the mail went out
 * (domain.md §3, "always 204"), and the user can ask for a new mail.
 */
@Service
class SmtpEmailService(
    private val mailSender: JavaMailSender,
    private val properties: FixboxProperties,
) : EmailService {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun sendVerificationEmail(to: String, username: String, language: Language, token: String) =
        send(to, EmailTemplate.VERIFICATION, language, username, link("/verify-email", token))

    override fun sendPasswordResetEmail(to: String, username: String, language: Language, token: String) =
        send(to, EmailTemplate.PASSWORD_RESET, language, username, link("/reset-password", token))

    private fun link(path: String, token: String): String =
        UriComponentsBuilder.fromUriString(properties.appBaseUrl)
            .path(path)
            .queryParam("token", token)
            .encode()
            .build()
            .toUriString()

    private fun send(to: String, template: EmailTemplate, language: Language, username: String, link: String) {
        val email = EmailTemplates.render(template, language, mapOf("username" to username, "link" to link))
        try {
            val message = mailSender.createMimeMessage()
            MimeMessageHelper(message, false, Charsets.UTF_8.name()).apply {
                setFrom(properties.mail.from)
                setTo(to)
                setSubject(email.subject)
                setText(email.html, true)
            }
            mailSender.send(message)
        } catch (e: MailException) {
            // Never log the link: it contains the token.
            log.warn("Could not send {} email: {}", template, e.message)
        } catch (e: MessagingException) {
            // Never log the link: it contains the token.
            log.warn("Could not send {} email: {}", template, e.message)
        }
    }
}
