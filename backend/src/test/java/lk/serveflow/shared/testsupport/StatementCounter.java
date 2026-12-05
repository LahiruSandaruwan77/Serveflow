package lk.serveflow.shared.testsupport;

import org.hibernate.resource.jdbc.spi.StatementInspector;

/**
 * Counts the SQL statements Hibernate prepares on the current thread, for tests proving that an
 * endpoint's query count does not grow with the data (NFR-011, no N+1). Registered for every test
 * through {@code spring.jpa.properties.hibernate.session_factory.statement_inspector} in the test
 * {@code application.yml}; it never changes the SQL.
 *
 * <p>Per thread, because MockMvc handles a request on the test's thread: statements of other
 * threads (e.g. a concurrent test's) are never counted. Plain JDBC from tests ({@code JdbcTemplate})
 * does not go through Hibernate and is not counted.
 *
 * <pre>{@code
 * StatementCounter.reset();
 * mvc.perform(get(...));
 * int statements = StatementCounter.count();
 * }</pre>
 */
public class StatementCounter implements StatementInspector {

    private static final ThreadLocal<int[]> COUNT = ThreadLocal.withInitial(() -> new int[1]);

    /** Starts counting from zero on this thread. */
    public static void reset() {
        COUNT.get()[0] = 0;
    }

    /** Statements prepared on this thread since the last {@link #reset()}. */
    public static int count() {
        return COUNT.get()[0];
    }

    @Override
    public String inspect(String sql) {
        COUNT.get()[0]++;
        return sql;
    }
}
