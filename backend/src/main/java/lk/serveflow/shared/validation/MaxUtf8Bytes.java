package lk.serveflow.shared.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The string must be at most {@link #value()} bytes when UTF-8 encoded. {@code null} is valid.
 *
 * <p>Used for passwords: BCrypt only reads the first 72 bytes and Spring Security rejects longer
 * input, and Sinhala or Tamil characters take 3 bytes each.
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
public @interface MaxUtf8Bytes {

    int value();

    String message() default "must be at most {value} bytes (non-English characters count as more than one)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
