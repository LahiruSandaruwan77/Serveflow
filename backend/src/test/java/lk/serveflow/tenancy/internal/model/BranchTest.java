package lk.serveflow.tenancy.internal.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Normalisation of branch fields before they reach the database. */
class BranchTest {

    private Branch branch(String code) {
        return new Branch(UUID.randomUUID(), UUID.randomUUID(), "Colombo", code, "Asia/Colombo");
    }

    @Test
    void codeIsTrimmedAndUpperCasedInTheConstructor() {
        assertThat(branch("  cmb-03 ").getCode()).isEqualTo("CMB-03");
    }

    @Test
    void codeIsTrimmedAndUpperCasedInTheSetter() {
        Branch branch = branch("CMB");

        branch.setCode(" kdy-1\t");

        assertThat(branch.getCode()).isEqualTo("KDY-1");
    }

    @Test
    void codeUpperCasingIgnoresTheDefaultLocale() {
        // Locale.ROOT: in a Turkish default locale "i".toUpperCase() would give a dotted "İ",
        // which ck_branches_code (^[A-Z0-9-]{2,20}$) rejects.
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertThat(branch("gali-1").getCode()).isEqualTo("GALI-1");
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void emailIsNormalised() {
        Branch branch = branch("CMB");

        branch.setEmail("  Colombo@BurgerHouse.LK ");

        assertThat(branch.getEmail()).isEqualTo("colombo@burgerhouse.lk");
    }
}
