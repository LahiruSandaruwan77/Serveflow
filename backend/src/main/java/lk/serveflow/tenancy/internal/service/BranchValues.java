package lk.serveflow.tenancy.internal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Normalisation of optional branch input, shared by registration and branch creation. */
final class BranchValues {

    private BranchValues() {
    }

    /** NUMERIC(5,4); 0 when omitted (issues #14, #16). */
    static BigDecimal rate(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
