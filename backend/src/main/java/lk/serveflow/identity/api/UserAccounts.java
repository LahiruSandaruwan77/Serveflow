package lk.serveflow.identity.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Public entry point for other modules to look up and create login identities. Runs inside the
 * caller's transaction when there is one.
 */
public interface UserAccounts {

    /** Whether a user with this email exists, ignoring case and surrounding whitespace. */
    boolean emailExists(String email);

    /** The user with this id, whatever its status. */
    Optional<UserSummary> findUser(UUID id);

    /** The user with this email, ignoring case and surrounding whitespace, whatever its status. */
    Optional<UserSummary> findByEmail(String email);

    /**
     * Creates an active user. The password is hashed with the configured {@code PasswordEncoder}
     * (NFR-002); the caller must already have validated it (8+ characters, at most 72 UTF-8 bytes).
     *
     * @throws EmailTakenException if the email is already registered, including when a concurrent
     *     request registered it after an {@link #emailExists} check
     */
    UserSummary createUser(NewUser user);
}
