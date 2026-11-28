package lk.serveflow.shared.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A region-based time-zone id known to {@link java.time.ZoneId}, e.g. {@code Asia/Colombo}
 * (BR-017). Fixed offsets such as {@code +05:30} are rejected because they ignore daylight
 * saving. {@code null} is valid, so callers can apply a default.
 */
@Documented
@Constraint(validatedBy = TimeZoneIdValidator.class)
@Target({FIELD, PARAMETER, RECORD_COMPONENT, TYPE_USE})
@Retention(RUNTIME)
public @interface TimeZoneId {

    String message() default "must be a time-zone id, e.g. Asia/Colombo";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
