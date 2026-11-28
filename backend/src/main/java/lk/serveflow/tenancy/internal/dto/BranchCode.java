package lk.serveflow.tenancy.internal.dto;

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
 * Branch code after the same normalisation as {@code Branch.setCode} (trim, upper-case) must match
 * {@code ck_branches_code}: {@code ^[A-Z0-9-]{2,20}$}. {@code null} is valid; pair with {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = BranchCodeValidator.class)
@Target({FIELD, PARAMETER, RECORD_COMPONENT, TYPE_USE})
@Retention(RUNTIME)
public @interface BranchCode {

    String message() default "must be 2-20 letters, digits or hyphens, e.g. CMB-07";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
