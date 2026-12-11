package lk.serveflow.menu.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.menu.internal.model.ModifierOption;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Options of modifier groups (FR-077). Tenant-owned (ADR-01). Options have no restaurant column, so every
 * finder takes a group id that the caller has already resolved within the restaurant of the path (with
 * {@link ModifierGroupRepository}), plus the tenant id from the tenant context. No delete (ADR-12).
 */
public interface ModifierOptionRepository extends Repository<ModifierOption, UUID> {

    <S extends ModifierOption> S save(S option);

    <S extends ModifierOption> List<S> saveAll(Iterable<S> options);

    void flush();

    /**
     * {@code SELECT … FOR UPDATE} of one option of the group. Taken after the group's lock (always in
     * that order, so two requests cannot deadlock). Needs a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select o from ModifierOption o
        where o.tenantId = :tenantId and o.groupId = :groupId and o.id = :id
        """)
    Optional<ModifierOption> findForUpdate(@Param("tenantId") UUID tenantId, @Param("groupId") UUID groupId,
                                           @Param("id") UUID id);

    /** The options of the given groups, inactive ones included, by group, then display order, name, id. */
    @Query("""
        select o from ModifierOption o
        where o.tenantId = :tenantId and o.groupId in :groupIds
        order by o.groupId, o.displayOrder, lower(o.name), o.id
        """)
    List<ModifierOption> findByGroups(@Param("tenantId") UUID tenantId, @Param("groupIds") Collection<UUID> groupIds);

    /** The active options of the group. */
    @Query("""
        select count(o) from ModifierOption o
        where o.tenantId = :tenantId and o.groupId = :groupId and o.active = true
        """)
    long countActive(@Param("tenantId") UUID tenantId, @Param("groupId") UUID groupId);

    /** The highest {@code display_order} in the group, or 0 when it has no options. */
    @Query("""
        select coalesce(max(o.displayOrder), 0) from ModifierOption o
        where o.tenantId = :tenantId and o.groupId = :groupId
        """)
    int maxDisplayOrder(@Param("tenantId") UUID tenantId, @Param("groupId") UUID groupId);

    /**
     * Locks every option row of the group ({@code FOR UPDATE}, in id order so two requests cannot
     * deadlock) and returns their ids. Taken after the group's lock, before a reorder. Needs a
     * transaction.
     */
    @Query(value = """
        select o.id from modifier_options o
        where o.tenant_id = :tenantId and o.modifier_group_id = :groupId
        order by o.id
        for update
        """, nativeQuery = true)
    List<UUID> lockIds(@Param("tenantId") UUID tenantId, @Param("groupId") UUID groupId);
}
