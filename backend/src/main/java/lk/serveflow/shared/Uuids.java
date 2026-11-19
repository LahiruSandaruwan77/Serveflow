package lk.serveflow.shared;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Strict parsing of UUIDs taken from request paths. */
public final class Uuids {

    // Canonical 8-4-4-4-12 hex form only. UUID.fromString also accepts forms such as "1-2-3-4-5".
    private static final Pattern CANONICAL =
        Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private Uuids() {
    }

    /** The UUID in {@code value}, or empty if it is {@code null} or not in canonical form. */
    public static Optional<UUID> parse(String value) {
        if (value == null || !CANONICAL.matcher(value).matches()) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(value));
    }
}
