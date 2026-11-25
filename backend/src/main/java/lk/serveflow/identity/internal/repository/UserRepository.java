package lk.serveflow.identity.internal.repository;

import java.util.Optional;
import java.util.UUID;

import lk.serveflow.identity.internal.model.User;
import org.springframework.data.repository.Repository;

/**
 * Users are a global table (not tenant-owned). No delete: users are deactivated (ADR-12).
 *
 * <p>Email parameters must already be normalised with {@link lk.serveflow.shared.Emails#normalize}.
 * The lookup is a plain equality on the stored (normalised) value; it does not rely on
 * {@code citext} comparison semantics.
 */
public interface UserRepository extends Repository<User, UUID> {

    <S extends User> S save(S user);

    /** Saves and flushes, so a duplicate email surfaces here as {@code DataIntegrityViolationException}. */
    <S extends User> S saveAndFlush(S user);

    Optional<User> findById(UUID id);

    /** @param normalizedEmail email already passed through {@code Emails.normalize} */
    Optional<User> findByEmail(String normalizedEmail);

    /** @param normalizedEmail email already passed through {@code Emails.normalize} */
    boolean existsByEmail(String normalizedEmail);
}
