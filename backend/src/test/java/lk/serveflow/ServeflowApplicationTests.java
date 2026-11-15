package lk.serveflow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Boots the whole application against PostgreSQL, which also runs every Flyway migration. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ServeflowApplicationTests {

    @Test
    void contextLoadsAndMigrationsApply() {
    }
}
