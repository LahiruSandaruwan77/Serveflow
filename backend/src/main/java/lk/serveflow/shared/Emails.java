package lk.serveflow.shared;

import java.util.Locale;

/**
 * Canonical form for email addresses: trimmed and lower-cased with {@link Locale#ROOT}.
 *
 * <p>Emails are normalised in Java before they are stored or looked up, so equality checks never
 * depend on how the JDBC driver binds parameters against {@code citext} columns. The {@code citext}
 * type in the schema stays as the safety net for case-insensitive uniqueness.
 */
public final class Emails {

    private Emails() {
    }

    /** Returns the normalised email, or {@code null} if {@code email} is {@code null}. */
    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
