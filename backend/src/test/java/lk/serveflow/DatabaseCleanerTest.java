package lk.serveflow;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseCleanerTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void neverTruncatesFlywaySchemaHistory() {
        int before = jdbc.queryForObject("select count(*) from flyway_schema_history", Integer.class);

        DatabaseCleaner.truncateAll(jdbc);

        assertThat(before).isPositive();
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history", Integer.class)).isEqualTo(before);
    }
}
