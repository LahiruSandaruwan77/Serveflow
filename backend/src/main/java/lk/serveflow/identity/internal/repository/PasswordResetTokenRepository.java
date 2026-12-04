package lk.serveflow.identity.internal.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.identity.internal.model.PasswordResetToken;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Password-reset links belong to a user, not a tenant. Revocation sets {@code revokedAt}. */
public interface PasswordResetTokenRepository extends Repository<PasswordResetToken, UUID> {

    <S extends PasswordResetToken> S save(S token);

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /**
     * Loads the link with {@code SELECT … FOR UPDATE}, so two concurrent redemptions of one link are
     * serialised: the second sees the link the first one marked used. Needs a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PasswordResetToken t where t.tokenHash = :tokenHash")
    Optional<PasswordResetToken> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    /** Revokes the user's links that are not used, revoked or expired; returns how many. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        update PasswordResetToken t set t.revokedAt = :now
        where t.userId = :userId and t.usedAt is null and t.revokedAt is null and t.expiresAt > :now
        """)
    int revokeUnusedForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
