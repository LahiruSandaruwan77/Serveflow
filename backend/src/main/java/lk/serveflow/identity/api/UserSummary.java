package lk.serveflow.identity.api;

import java.util.UUID;

/** A user as other modules see it. Never carries the password hash. */
public record UserSummary(UUID id, String email, String fullName) {
}
