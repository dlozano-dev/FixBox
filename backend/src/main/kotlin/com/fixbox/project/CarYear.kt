package com.fixbox.project

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import java.time.Clock
import java.time.Year
import kotlin.reflect.KClass

/** Car year: 1900 .. current year + 1 (domain.md §4). The upper bound follows the injected [Clock]. */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [CarYearValidator::class])
annotation class CarYear(
    val message: String = "must be between 1900 and next year",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)

/** Created by Spring's constraint validator factory, so the [Clock] bean is injected. */
class CarYearValidator(private val clock: Clock) : ConstraintValidator<CarYear, Int> {
    override fun isValid(value: Int?, context: ConstraintValidatorContext): Boolean =
        value == null || value in MIN_YEAR..Year.now(clock).value + 1

    companion object {
        const val MIN_YEAR = 1900
    }
}
