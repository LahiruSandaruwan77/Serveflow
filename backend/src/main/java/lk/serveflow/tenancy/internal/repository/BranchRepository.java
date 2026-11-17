package lk.serveflow.tenancy.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Branch;
import org.springframework.data.repository.Repository;

/**
 * Tenant-owned (ADR-01): every finder takes the tenant id from the resolved tenant context,
 * never from request input. No delete (ADR-12).
 */
public interface BranchRepository extends Repository<Branch, UUID> {

    <S extends Branch> S save(S branch);

    Optional<Branch> findByTenantIdAndId(UUID tenantId, UUID id);

    List<Branch> findAllByTenantId(UUID tenantId);

    List<Branch> findAllByTenantIdAndRestaurantId(UUID tenantId, UUID restaurantId);
}
