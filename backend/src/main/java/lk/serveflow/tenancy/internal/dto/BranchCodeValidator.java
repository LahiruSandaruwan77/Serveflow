package lk.serveflow.tenancy.internal.dto;

import java.util.Locale;
import java.util.regex.Pattern;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class BranchCodeValidator implements ConstraintValidator<BranchCode, String> {

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9-]{2,20}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || CODE.matcher(value.trim().toUpperCase(Locale.ROOT)).matches();
    }
}
