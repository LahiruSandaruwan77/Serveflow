package lk.serveflow.shared.validation;

import java.time.ZoneId;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class TimeZoneIdValidator implements ConstraintValidator<TimeZoneId, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // Region ids only; the longest is well under the 64-character timezone columns.
        return value == null || ZoneId.getAvailableZoneIds().contains(value);
    }
}
