package com.fixbox.config

import org.springframework.boot.session.autoconfigure.DefaultCookieSerializerCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Session cookie from docs/backend.md §5, set on Spring Session's cookie serializer directly:
 * Boot copies `server.servlet.session.cookie.*` only with an embedded server, not under MockMvc tests.
 */
@Configuration(proxyBeanMethods = false)
class SessionConfig {
    @Bean
    fun sessionCookieCustomizer(properties: FixboxProperties) = DefaultCookieSerializerCustomizer { serializer ->
        serializer.setCookieName(COOKIE_NAME)
        serializer.setUseHttpOnlyCookie(true)
        serializer.setSameSite("Lax")
        serializer.setUseSecureCookie(properties.cookieSecure)
    }

    companion object {
        const val COOKIE_NAME = "FIXBOX_SESSION"
    }
}
