package com.fixbox

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class FixboxApplication

fun main(args: Array<String>) {
    runApplication<FixboxApplication>(*args)
}
