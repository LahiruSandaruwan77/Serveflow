package lk.serveflow;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Enforces the module rule from CONTRIBUTING.md: other modules may use only another module's
 * {@code api} and {@code event} packages, never {@code internal}. Also fails on dependency cycles.
 * Static analysis of the compiled classes: no Spring context or database needed.
 */
class ModularityTest {

    @Test
    void modulesUseOnlyEachOthersPublicApi() {
        ApplicationModules.of(ServeflowApplication.class).verify();
    }
}
