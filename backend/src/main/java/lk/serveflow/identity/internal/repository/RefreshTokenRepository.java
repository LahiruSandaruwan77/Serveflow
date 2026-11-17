package lk.serveflow.identity.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.identity.internal.model.RefreshToken;
import org.springframework.data.repository.Repository;

/** Refresh tokens belong to a user, not a tenant. Revocation sets {@code revokedAt}. */
public interface RefreshTokenRepository extends Repository<RefreshToken, UUID> {

    <S extends RefreshToken> S save(S token);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findAllByFamilyId(UUID familyId);
}
