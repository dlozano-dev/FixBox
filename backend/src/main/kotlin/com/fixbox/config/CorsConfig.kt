package com.fixbox.config

import com.fixbox.common.web.RequestIdFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration(proxyBeanMethods = false)
class CorsConfig {
    @Bean
    fun corsConfigurationSource(properties: FixboxProperties): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            // Explicit origins only; never "*" because credentials (session cookie) are allowed.
            allowedOrigins = properties.cors.allowedOrigins
            allowedMethods = listOf("GET", "POST", "PUT", "DELETE", "OPTIONS")
            allowedHeaders = listOf("Content-Type", "Accept", SecurityConfig.CSRF_HEADER)
            exposedHeaders = listOf(RequestIdFilter.HEADER)
            allowCredentials = true
            maxAge = 3600
        }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/api/**", config)
        }
    }
}
