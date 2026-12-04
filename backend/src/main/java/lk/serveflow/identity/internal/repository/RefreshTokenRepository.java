package lk.serveflow.identity.internal.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.identity.internal.model.RefreshToken;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Refresh tokens belong to a user, not a tenant. Revocation sets {@code revokedAt}. */
public interface RefreshTokenRepository extends Repository<RefreshToken, UUID> {

    <S extends RefreshToken> S save(S token);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Loads the token with {@code SELECT … FOR UPDATE}, so two concurrent refreshes with the same
     * token are serialised: the second sees the token the first one revoked. Needs a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t where t.tokenHash = :tokenHash")
    Optional<RefreshToken> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    List<RefreshToken> findAllByFamilyId(UUID familyId);

    /** Revokes every not-yet-revoked token in the family; returns how many were revoked. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

    /**
     * Revokes every not-yet-revoked token of the user, in every family: logs the user out everywhere
     * (password change and reset). Returns how many were revoked.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
    int revokeAllForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
