package lk.serveflow.identity.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.identity.internal.model.User;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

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

    /** One {@code IN} query for several users, e.g. a staff list (NFR-011). */
    List<User> findAllByIdIn(Collection<UUID> ids);

    /**
     * Loads the user with {@code SELECT … FOR UPDATE}, so two concurrent password changes are
     * serialised and the second sees the hash the first one wrote. Needs a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForUpdateById(@Param("id") UUID id);

    /** @param normalizedEmail email already passed through {@code Emails.normalize} */
    Optional<User> findByEmail(String normalizedEmail);

    /** @param normalizedEmail email already passed through {@code Emails.normalize} */
    boolean existsByEmail(String normalizedEmail);
}
