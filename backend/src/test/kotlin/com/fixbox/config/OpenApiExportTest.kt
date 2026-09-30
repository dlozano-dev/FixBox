package com.fixbox.config

import com.fixbox.support.IntegrationTest
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get
import java.nio.file.Files
import java.nio.file.Path

/**
 * Writes the OpenAPI spec to `frontend/src/api/openapi.json`. Excluded from `test`; run via `./gradlew exportOpenApi`.
 */
@Tag("openapi")
class OpenApiExportTest : IntegrationTest() {

    @Test
    fun `export OpenAPI spec`() {
        val output = System.getProperty(OUTPUT_PROPERTY)
            ?: error("System property $OUTPUT_PROPERTY is not set; run ./gradlew exportOpenApi")
        val spec = mockMvc.get("/v3/api-docs")
            .andExpect { status { isOk() } }
            .andReturn().response.contentAsString
        // The pretty printer uses the platform line separator; the committed file is always LF.
        val normalized = spec.replace("\r\n", "\n").trimEnd() + "\n"
        Files.writeString(Path.of(output), normalized)
    }

    companion object {
        const val OUTPUT_PROPERTY = "fixbox.openapi.output"
    }
}
