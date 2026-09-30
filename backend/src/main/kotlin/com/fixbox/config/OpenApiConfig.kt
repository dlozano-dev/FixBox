package com.fixbox.config

import com.fixbox.common.error.ErrorResponse
import io.swagger.v3.core.converter.ModelConverters
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.servers.Server
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** springdoc setup. The spec is exported to the frontend by `./gradlew exportOpenApi` (docs/backend.md §8). */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    @Bean
    fun openApi(): OpenAPI = OpenAPI()
        .info(Info().title("FixBox API").version("v1"))
        // Fixed server so the exported spec does not depend on the request host; paths already start with /api/v1.
        .servers(listOf(Server().url("/")))

    /** Publishes the error body (docs/api.md §2) so the frontend gets `ErrorResponse` and `ErrorCode` types. */
    @Bean
    fun errorSchemaCustomizer() = OpenApiCustomizer { openApi ->
        val components = openApi.components ?: Components().also { openApi.components = it }
        // OpenAPI 3.1 instance, the one springdoc itself uses (it carries the Kotlin nullability support).
        ModelConverters.getInstance(true).readAll(ErrorResponse::class.java)
            .forEach { (name, schema) -> components.addSchemas(name, schema) }
    }
}
