package lk.serveflow;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Empties the tables written by non-{@code @Transactional} integration tests, which commit for real
 * (e.g. to observe a rollback in the code under test).
 *
 * <p>Tables are named explicitly; {@code CASCADE} only extends to tables with foreign keys to them
 * (orders, menu, payments …). {@code flyway_schema_history} has no such foreign key and is never
 * touched ({@code DatabaseCleanerTest} guards this).
 */
public final class DatabaseCleaner {

    private DatabaseCleaner() {
    }

    public static void truncateAll(JdbcTemplate jdbc) {
        jdbc.execute("""
            TRUNCATE audit_logs, branch_memberships, branches, restaurants, tenant_memberships,
                     user_invitations, refresh_tokens, password_reset_tokens, item_modifier_groups,
                     modifier_options, modifier_groups, branch_menu_items, menu_items, menu_categories, tenants,
                     users CASCADE
            """);
    }
}
