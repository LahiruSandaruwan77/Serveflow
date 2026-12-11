package lk.serveflow.menu.internal.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.menu.internal.dto.AssignModifierGroupsRequest;
import lk.serveflow.menu.internal.dto.ItemModifierGroupResponse;
import lk.serveflow.menu.internal.exception.ItemNotFoundException;
import lk.serveflow.menu.internal.exception.ModifierGroupNotFoundException;
import lk.serveflow.menu.internal.model.ItemModifierGroup;
import lk.serveflow.menu.internal.model.MenuItem;
import lk.serveflow.menu.internal.repository.ItemModifierGroupRepository;
import lk.serveflow.menu.internal.repository.MenuItemRepository;
import lk.serveflow.menu.internal.repository.ModifierGroupRepository;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.shared.persistence.ConstraintViolations;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantRole;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Which modifier groups a menu item has, and in which order (FR-078, BR-005, BR-030, decision D2, issue
 * #34). OWNER and MANAGER only (SRS 2.5), within the restaurant rule (decision D3).
 *
 * <p>Replacing an item's list locks the item row ({@code FOR UPDATE}), so two replacements of one item run
 * one after the other and the result is one of the two lists, never a mix. The item's rows are removed
 * with one bulk {@code DELETE}, run at once, and the new rows inserted after it: a delete and inserts in
 * one flush would let Hibernate insert first and hit {@code uq_item_modifier_groups}. Detaching removes
 * only the assignment row; orders keep their own modifier rows (BR-030). The item row itself is not
 * changed, so its {@code updatedAt} stays as it is.
 *
 * <p>No audit entries: FR-068 lists no assignment action.
 */
@Service
public class ItemModifierAssignmentService {

    private final TenantAccess access;
    private final MenuItemRepository items;
    private final ModifierGroupRepository groups;
    private final ItemModifierGroupRepository assignments;

    ItemModifierAssignmentService(TenantAccess access, MenuItemRepository items, ModifierGroupRepository groups,
                                  ItemModifierGroupRepository assignments) {
        this.access = access;
        this.items = items;
        this.groups = groups;
        this.assignments = assignments;
    }

    /**
     * Replaces the item's groups with {@code groupIds}, in that order (display order 1..n). An identical
     * list changes nothing.
     *
     * @throws ValidationFailedException      400 if a group id is listed twice
     * @throws ItemNotFoundException          404 if the item is not an item of this restaurant
     * @throws ModifierGroupNotFoundException 422 if an id is not a group of this restaurant (BR-005)
     */
    @Transactional
    public List<ItemModifierGroupResponse> replace(UUID restaurantId, UUID itemId, AssignModifierGroupsRequest request) {
        UUID tenantId = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER).tenantId();
        access.requireRestaurant(restaurantId);
        List<UUID> groupIds = request.groupIds();
        Set<UUID> unique = new HashSet<>(groupIds);
        if (unique.size() != groupIds.size()) {
            throw ValidationFailedException.of("groupIds", "must not contain the same group twice");
        }
        MenuItem item = items.findForUpdate(tenantId, restaurantId, itemId).orElseThrow(ItemNotFoundException::new);
        if (!unique.isEmpty() && groups.findExistingIds(tenantId, restaurantId, unique).size() != unique.size()) {
            throw new ModifierGroupNotFoundException();
        }

        if (!assignments.findGroupIds(tenantId, restaurantId, item.getId()).equals(groupIds)) {
            assignments.deleteByItem(tenantId, restaurantId, item.getId());
            List<ItemModifierGroup> rows = new ArrayList<>();
            int order = 1;
            for (UUID groupId : groupIds) {
                rows.add(new ItemModifierGroup(tenantId, restaurantId, item.getId(), groupId, order++));
            }
            try {
                assignments.saveAll(rows);
                assignments.flush();
            } catch (DataIntegrityViolationException ex) {
                // Backstop for BR-005: the service check above makes this unreachable.
                if (ConstraintViolations.isViolationOf(ex, "fk_item_modifier_groups_group")) {
                    throw new ModifierGroupNotFoundException();
                }
                throw ex;
            }
        }
        return groupsOf(tenantId, restaurantId, List.of(item.getId())).getOrDefault(item.getId(), List.of());
    }

    /**
     * The groups of each of {@code itemIds}, in each item's order, in one query (NFR-011). Items without
     * groups are absent from the map. Called by the item endpoints to fill {@code modifierGroups}.
     */
    @Transactional(readOnly = true)
    public Map<UUID, List<ItemModifierGroupResponse>> groupsOf(UUID tenantId, UUID restaurantId,
                                                               Collection<UUID> itemIds) {
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<ItemModifierGroupResponse>> byItem = new LinkedHashMap<>();
        assignments.findGroupsOfItems(tenantId, restaurantId, itemIds).forEach(row ->
            byItem.computeIfAbsent(row.itemId(), id -> new ArrayList<>()).add(ItemModifierGroupResponse.of(row)));
        return byItem;
    }
}
