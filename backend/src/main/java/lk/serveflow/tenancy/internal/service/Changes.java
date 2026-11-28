package lk.serveflow.tenancy.internal.service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The fields a PATCH actually changed, for applying them and for the audit entry (FR-068, issue #29).
 * {@link #apply} calls the setter only when the value differs, so an unchanged entity stays clean
 * (no UPDATE, no {@code updated_at} bump) and a request that changes nothing writes no audit row.
 *
 * <p>{@link #asMap()} gives {@code {"field": {"old": …, "new": …}}} ({@code jsonb} does not keep the
 * key order). Values are audit-friendly: enums as their name, {@code BigDecimal} as a plain string
 * (e.g. {@code "0.1800"}), and {@code null} kept, e.g. for a cleared phone.
 */
final class Changes {

    private final Map<String, Map<String, Object>> changes = new LinkedHashMap<>();

    /** Sets {@code newValue} and records the change if it differs from {@code oldValue}. */
    <T> void apply(String field, T oldValue, T newValue, Consumer<T> setter) {
        if (same(oldValue, newValue)) {
            return;
        }
        setter.accept(newValue);
        Map<String, Object> change = new LinkedHashMap<>();
        change.put("old", auditValue(oldValue));
        change.put("new", auditValue(newValue));
        changes.put(field, change);
    }

    boolean isEmpty() {
        return changes.isEmpty();
    }

    boolean contains(String field) {
        return changes.containsKey(field);
    }

    Map<String, Map<String, Object>> asMap() {
        return Collections.unmodifiableMap(changes);
    }

    /** {@code BigDecimal} by value, so {@code 0.18} and {@code 0.1800} are the same rate. */
    private static boolean same(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.equals(a, b);
    }

    private static Object auditValue(Object value) {
        if (value instanceof Enum<?> e) {
            return e.name();
        }
        if (value instanceof BigDecimal d) {
            return d.toPlainString();
        }
        return value;
    }
}
