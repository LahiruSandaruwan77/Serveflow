package lk.serveflow.menu.internal.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.menu.internal.model.BranchMenuItem;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * A branch's price overrides and availability (FR-024, FR-025, BR-006). Tenant-owned (ADR-01): every query
 * takes the tenant id from the tenant context, and the restaurant id from the branch (via the tenancy
 * module), never from a request body. No delete (ADR-12). The paged list is {@link BranchMenuSearch#search}.
 */
public interface BranchMenuItemRepository extends Repository<BranchMenuItem, UUID>, BranchMenuSearch {

    <S extends BranchMenuItem> S save(S row);

    /** Saves and flushes, so a constraint violation surfaces here. */
    <S extends BranchMenuItem> S saveAndFlush(S row);

    void flush();

    /** {@code SELECT … FOR UPDATE} of the branch's row for the item, so old values in the audit are exact. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from BranchMenuItem r
        where r.tenantId = :tenantId and r.branchId = :branchId and r.menuItemId = :itemId
        """)
    Optional<BranchMenuItem> findForUpdate(@Param("tenantId") UUID tenantId, @Param("branchId") UUID branchId,
                                           @Param("itemId") UUID itemId);

    /**
     * Inserts the row with the schema defaults (available, no override) unless the branch already has one
     * for the item: {@code ON CONFLICT (branch_id, menu_item_id) DO NOTHING}. If another transaction is
     * inserting the same row, this waits for it and then does nothing, so two first requests at once
     * never turn {@code uq_branch_menu_items} into an error. Lock the row with {@link #findForUpdate}
     * afterwards.
     *
     * @return 1 if this call inserted the row, 0 if it existed
     */
    @Modifying
    @Query(nativeQuery = true, value = """
        insert into branch_menu_items (id, tenant_id, restaurant_id, branch_id, menu_item_id)
        values (:id, :tenantId, :restaurantId, :branchId, :itemId)
        on conflict (branch_id, menu_item_id) do nothing
        """)
    int insertIfAbsent(@Param("id") UUID id, @Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                       @Param("branchId") UUID branchId, @Param("itemId") UUID itemId);
}
