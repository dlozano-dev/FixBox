package com.fixbox.email

import com.fixbox.user.Language
import org.springframework.core.io.ClassPathResource
import org.springframework.web.util.HtmlUtils

/** A rendered email, ready to send. */
data class RenderedEmail(val subject: String, val html: String)

enum class EmailTemplate(private val fileName: String, private val subjects: Map<Language, String>) {
    VERIFICATION(
        "verification",
        mapOf(Language.EN to "Verify your FixBox email", Language.ES to "Verifica tu email de FixBox"),
    ),
    PASSWORD_RESET(
        "password-reset",
        mapOf(Language.EN to "Reset your FixBox password", Language.ES to "Restablece tu contraseña de FixBox"),
    ),
    ;

    fun subject(language: Language) = subjects.getValue(language)

    fun path(language: Language) = "email/$fileName-${language.name.lowercase()}.html"
}

/**
 * Renders the plain HTML templates in `resources/email/` (no template engine, no external assets).
 * Placeholders look like `{{name}}`; every value is HTML-escaped.
 */
object EmailTemplates {
    private val placeholder = Regex("""\{\{(\w+)}}""")

    fun render(template: EmailTemplate, language: Language, values: Map<String, String>): RenderedEmail {
        val source = ClassPathResource(template.path(language)).inputStream.use { it.readAllBytes().decodeToString() }
        val html = placeholder.replace(source) { match ->
            val value = values[match.groupValues[1]]
                ?: error("Missing value for {{${match.groupValues[1]}}} in ${template.path(language)}")
            HtmlUtils.htmlEscape(value, Charsets.UTF_8.name())
        }
        return RenderedEmail(template.subject(language), html)
    }
}
