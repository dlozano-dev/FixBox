package com.fixbox.email

import com.fixbox.config.FixboxProperties
import com.fixbox.user.Language
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import jakarta.mail.Session
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.Test
import org.springframework.mail.MailSendException
import org.springframework.mail.javamail.JavaMailSender
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SmtpEmailServiceTest {

    private val properties = FixboxProperties(
        appBaseUrl = "http://localhost:5173",
        cors = FixboxProperties.Cors(listOf("http://localhost:5173")),
        mail = FixboxProperties.Mail("FixBox <no-reply@fixbox.test>"),
        storage = FixboxProperties.Storage("http://localhost:9000", "us-east-1", "b", "k", "s"),
    )
    private val mailSender = mockk<JavaMailSender>()
    private val sent = slot<MimeMessage>()
    private val service = SmtpEmailService(mailSender, properties)

    init {
        every { mailSender.createMimeMessage() } answers { MimeMessage(null as Session?) }
        every { mailSender.send(capture(sent)) } returns Unit
    }

    private fun MimeMessage.html() = content as String

    @Test
    fun `verification email in English has the verify link`() {
        service.sendVerificationEmail("ana@example.com", "ana", Language.EN, "abc-DEF_123")

        val message = sent.captured
        assertEquals("Verify your FixBox email", message.subject)
        assertEquals(listOf(InternetAddress("ana@example.com")), message.allRecipients.toList())
        assertEquals(InternetAddress("FixBox <no-reply@fixbox.test>"), message.from.single())
        message.saveChanges() // JavaMailSender does this on send; it sets the Content-Type header
        assertContains(message.contentType, "text/html")
        assertContains(message.html(), """<html lang="en">""")
        assertContains(message.html(), "Hi ana,")
        assertContains(message.html(), """href="http://localhost:5173/verify-email?token=abc-DEF_123"""")
        assertFalse(message.html().contains("{{"))
    }

    @Test
    fun `verification email in Spanish has the verify link`() {
        service.sendVerificationEmail("ana@example.com", "ana", Language.ES, "abc-DEF_123")

        val message = sent.captured
        assertEquals("Verifica tu email de FixBox", message.subject)
        assertContains(message.html(), """<html lang="es">""")
        assertContains(message.html(), "Hola ana,")
        assertContains(message.html(), "24 horas")
        assertContains(message.html(), """href="http://localhost:5173/verify-email?token=abc-DEF_123"""")
    }

    @Test
    fun `password reset email in English has the reset link`() {
        service.sendPasswordResetEmail("ana@example.com", "ana", Language.EN, "tok_EN")

        val message = sent.captured
        assertEquals("Reset your FixBox password", message.subject)
        assertContains(message.html(), "Hi ana,")
        assertContains(message.html(), "1 hour")
        assertContains(message.html(), """href="http://localhost:5173/reset-password?token=tok_EN"""")
    }

    @Test
    fun `password reset email in Spanish has the reset link`() {
        service.sendPasswordResetEmail("ana@example.com", "ana", Language.ES, "tok_ES")

        val message = sent.captured
        assertEquals("Restablece tu contraseña de FixBox", message.subject)
        assertContains(message.html(), "Hola ana,")
        assertContains(message.html(), "1 hora")
        assertContains(message.html(), """href="http://localhost:5173/reset-password?token=tok_ES"""")
    }

    @Test
    fun `values are HTML-escaped`() {
        service.sendVerificationEmail("ana@example.com", "<b>ana</b>", Language.EN, "t")

        assertContains(sent.captured.html(), "Hi &lt;b&gt;ana&lt;/b&gt;,")
    }

    @Test
    fun `send failures are swallowed`() {
        every { mailSender.send(any<MimeMessage>()) } throws MailSendException("SMTP down")

        service.sendPasswordResetEmail("ana@example.com", "ana", Language.EN, "t")

        verify { mailSender.send(any<MimeMessage>()) }
    }
}
