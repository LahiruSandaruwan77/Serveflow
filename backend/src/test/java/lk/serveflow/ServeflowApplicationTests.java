package lk.serveflow;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;

/** Boots the whole application against PostgreSQL, which also runs every Flyway migration. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ServeflowApplicationTests {

    @Autowired
    ApplicationContext context;

    @Test
    void contextLoadsAndMigrationsApply() {
    }

    /** Issue #15: Spring Boot's generated default user and password are gone. */
    @Test
    void hasNoInMemoryOrDefaultUser() {
        assertThat(context.getBeanNamesForType(UserDetailsService.class)).isEmpty();
    }
}
