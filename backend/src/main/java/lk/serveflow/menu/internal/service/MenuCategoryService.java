package lk.serveflow.menu.internal.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.menu.internal.dto.CategoryResponse;
import lk.serveflow.menu.internal.dto.CreateCategoryRequest;
import lk.serveflow.menu.internal.dto.ReorderCategoriesRequest;
import lk.serveflow.menu.internal.dto.UpdateCategoryRequest;
import lk.serveflow.menu.internal.exception.InvalidOrderException;
import lk.serveflow.menu.internal.exception.MenuCategoryNotFoundException;
import lk.serveflow.menu.internal.model.MenuCategory;
import lk.serveflow.menu.internal.repository.MenuCategoryRepository;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Menu categories of a restaurant (FR-020, FR-021, BR-005, ADR-12, issue #33). OWNER and MANAGER only
 * (SRS 2.5), and the restaurant must pass {@link TenantAccess#requireRestaurant} (decision D3). The
 * tenant comes from the tenant context and the restaurant from the path, never from a body.
 *
 * <p>No audit entries: FR-068 lists no category action. Nothing is deleted; a category is deactivated,
 * and its items keep their own {@code isActive} (the public menu hides items of inactive categories).
 */
@Service
public class MenuCategoryService {

    private final TenantAccess access;
    private final MenuCategoryRepository categories;

    MenuCategoryService(TenantAccess access, MenuCategoryRepository categories) {
        this.access = access;
        this.categories = categories;
    }

    /** Every category of the restaurant, inactive ones included: display order, name, id. */
    @Transactional(readOnly = true)
    public List<CategoryResponse> list(UUID restaurantId) {
        UUID tenantId = authorize(restaurantId).tenantId();
        return responses(tenantId, restaurantId);
    }

    /** Appends the category: the highest order in the restaurant + 1 (1 for the first). */
    @Transactional
    public CategoryResponse create(UUID restaurantId, CreateCategoryRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        int order = next(categories.maxDisplayOrder(tenantId, restaurantId));
        MenuCategory category = new MenuCategory(tenantId, restaurantId, request.name(), order);
        if (request.isActive() != null) {
            category.setActive(request.isActive());
        }
        return CategoryResponse.of(categories.saveAndFlush(category));
    }

    /** Rename, activate or deactivate. A request that changes nothing writes nothing. */
    @Transactional
    public CategoryResponse update(UUID restaurantId, UUID categoryId, UpdateCategoryRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        MenuCategory category = categories.findForUpdate(tenantId, restaurantId, categoryId)
            .orElseThrow(MenuCategoryNotFoundException::new);
        boolean changed = false;
        if (request.name() != null && !request.name().orElseThrow().equals(category.getName())) {
            category.setName(request.name().orElseThrow());
            changed = true;
        }
        if (request.isActive() != null && request.isActive().orElseThrow() != category.isActive()) {
            category.setActive(request.isActive().orElseThrow());
            changed = true;
        }
        if (changed) {
            categories.saveAndFlush(category);
        }
        return CategoryResponse.of(category);
    }

    /**
     * Sets display orders 1..n in the order of {@code orderedIds}, which must be exactly the restaurant's
     * category ids, each once (422 {@code INVALID_ORDER} otherwise). The restaurant's category rows are
     * locked first (in id order), so two reorders run one after the other and never mix.
     */
    @Transactional
    public List<CategoryResponse> reorder(UUID restaurantId, ReorderCategoriesRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        List<UUID> existing = categories.lockIds(tenantId, restaurantId);
        List<UUID> ordered = request.orderedIds();
        Set<UUID> unique = new HashSet<>(ordered);
        if (unique.size() != ordered.size() || ordered.size() != existing.size() || !unique.containsAll(existing)) {
            throw new InvalidOrderException();
        }
        List<MenuCategory> all = categories.findAllOrdered(tenantId, restaurantId);
        for (MenuCategory category : all) {
            int order = ordered.indexOf(category.getId()) + 1;
            if (category.getDisplayOrder() != order) {
                category.setDisplayOrder(order);
            }
        }
        // Managed entities: the query below flushes the new orders first (auto flush).
        return responses(tenantId, restaurantId);
    }

    private TenantContext authorize(UUID restaurantId) {
        TenantContext context = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER);
        access.requireRestaurant(restaurantId);
        return context;
    }

    private List<CategoryResponse> responses(UUID tenantId, UUID restaurantId) {
        return categories.findAllOrdered(tenantId, restaurantId).stream().map(CategoryResponse::of).toList();
    }

    /** {@code max + 1}, kept within {@code integer} (ties are allowed). */
    static int next(int max) {
        return max == Integer.MAX_VALUE ? max : max + 1;
    }
}
