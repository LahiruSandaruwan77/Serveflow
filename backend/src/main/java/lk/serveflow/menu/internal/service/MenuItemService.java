package lk.serveflow.menu.internal.service;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.menu.internal.dto.CreateItemRequest;
import lk.serveflow.menu.internal.dto.ItemModifierGroupResponse;
import lk.serveflow.menu.internal.dto.ItemResponse;
import lk.serveflow.menu.internal.dto.UpdateItemRequest;
import lk.serveflow.menu.internal.exception.CategoryNotFoundException;
import lk.serveflow.menu.internal.exception.InvalidImageUrlException;
import lk.serveflow.menu.internal.exception.ItemNotFoundException;
import lk.serveflow.menu.internal.model.MenuItem;
import lk.serveflow.menu.internal.repository.MenuCategoryRepository;
import lk.serveflow.menu.internal.repository.MenuItemRepository;
import lk.serveflow.menu.internal.repository.MenuItemSearch.ItemFilter;
import lk.serveflow.menu.internal.repository.MenuItemSearch.ItemOrder;
import lk.serveflow.menu.internal.repository.MenuItemSearch.ItemPage;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.shared.persistence.ConstraintViolations;
import lk.serveflow.shared.web.PageParams;
import lk.serveflow.shared.web.PageResponse;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Menu items of a restaurant (FR-022, FR-023, BR-005, BR-009, ADR-06, ADR-12, NFR-011, issue #33). OWNER
 * and MANAGER only (SRS 2.5), and the restaurant must pass {@link TenantAccess#requireRestaurant}
 * (decision D3). The tenant comes from the tenant context and the restaurant from the path; an item's
 * category must be a category of the same restaurant (422 {@code CATEGORY_NOT_FOUND}), which
 * {@code fk_menu_items_category} also enforces in the database.
 *
 * <p>Audit (FR-068): {@value #PRICE_CHANGED} when the base price really changes, with the old and new
 * value. FR-068's "availability changes" are the branch-level availability of FR-024, not this
 * {@code isActive}, so no other item action is audited.
 */
@Service
public class MenuItemService {

    public static final String PRICE_CHANGED = "PRICE_CHANGED";
    static final String ENTITY_TYPE = "MENU_ITEM";
    static final int Q_MAX = 100;

    /** {@code sort} values of the list; the default (no {@code sort}) is the menu order. */
    static final PageParams.Sorting SORTING = PageParams.Sorting.of("displayOrder", Sort.Direction.ASC,
        "displayOrder", "name", "basePrice", "updatedAt");

    private final TenantAccess access;
    private final MenuItemRepository items;
    private final MenuCategoryRepository categories;
    private final ItemModifierAssignmentService modifierGroups;
    private final AuditLog auditLog;

    MenuItemService(TenantAccess access, MenuItemRepository items, MenuCategoryRepository categories,
                    ItemModifierAssignmentService modifierGroups, AuditLog auditLog) {
        this.access = access;
        this.items = items;
        this.categories = categories;
        this.modifierGroups = modifierGroups;
        this.auditLog = auditLog;
    }

    // ------------------------------------------------------------------- read

    @Transactional(readOnly = true)
    public ItemResponse get(UUID restaurantId, UUID itemId) {
        UUID tenantId = authorize(restaurantId).tenantId();
        return response(tenantId, restaurantId, items.findByTenantIdAndRestaurantIdAndId(tenantId, restaurantId, itemId)
            .orElseThrow(ItemNotFoundException::new));
    }

    /**
     * One page of the restaurant's items, inactive ones included.
     *
     * @throws ValidationFailedException 400 naming each invalid parameter
     */
    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> list(UUID restaurantId, String categoryId, String active, String q,
                                           String page, String size, String sort) {
        UUID tenantId = authorize(restaurantId).tenantId();
        Map<String, String> errors = new LinkedHashMap<>();
        Pageable pageable = null;
        try {
            pageable = PageParams.parse(page, size, sort, SORTING);
        } catch (ValidationFailedException ex) {
            errors.putAll(ex.getErrors());
        }
        UUID categoryFilter = null;
        if (categoryId != null && !categoryId.isBlank()) {
            categoryFilter = Uuids.parse(categoryId.trim()).orElse(null);
            if (categoryFilter == null) {
                errors.put("categoryId", "must be a category id");
            }
        }
        Boolean activeFilter = null;
        if (active != null && !active.isBlank()) {
            String value = active.trim().toLowerCase(Locale.ROOT);
            if (value.equals("true") || value.equals("false")) {
                activeFilter = Boolean.valueOf(value);
            } else {
                errors.put("active", "must be true or false");
            }
        }
        String namePattern = null;
        if (q != null && !q.isBlank()) {
            String text = q.trim();
            if (text.length() > Q_MAX) {
                errors.put("q", "must be at most " + Q_MAX + " characters");
            } else {
                namePattern = ItemFilter.containsPattern(text);
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        ItemOrder order = sort == null || sort.isBlank() ? ItemOrder.MENU : orderOf(pageable.getSort());
        long offset = (long) pageable.getPageNumber() * pageable.getPageSize();
        ItemPage found = items.search(tenantId, restaurantId, new ItemFilter(categoryFilter, activeFilter, namePattern),
            order, offset, pageable.getPageSize());
        int totalPages = (int) ((found.total() + pageable.getPageSize() - 1) / pageable.getPageSize());
        // One more statement for the whole page's modifier groups, however many items (NFR-011).
        Map<UUID, List<ItemModifierGroupResponse>> groups = modifierGroups.groupsOf(tenantId, restaurantId,
            found.items().stream().map(MenuItem::getId).toList());
        return new PageResponse<>(found.items().stream()
            .map(item -> ItemResponse.of(item, groups.getOrDefault(item.getId(), List.of()))).toList(),
            pageable.getPageNumber(), pageable.getPageSize(), found.total(), totalPages);
    }

    // ------------------------------------------------------------------ write

    /** Creates an item; without {@code displayOrder} it goes to the end of its category. */
    @Transactional
    public ItemResponse create(UUID restaurantId, CreateItemRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        requireCategory(tenantId, restaurantId, request.categoryId());
        if (request.imageUrl() != null) {
            throw new InvalidImageUrlException();
        }
        int order = request.displayOrder() != null ? request.displayOrder()
            : MenuCategoryService.next(items.maxDisplayOrder(tenantId, restaurantId, request.categoryId()));
        MenuItem item = new MenuItem(tenantId, restaurantId, request.categoryId(), request.name(),
            request.basePrice(), order);
        item.setDescription(blankToNull(request.description()));
        if (request.isActive() != null) {
            item.setActive(request.isActive());
        }
        // A new item has no modifier groups yet.
        return ItemResponse.of(saveAndFlush(item), List.of());
    }

    /**
     * Applies the fields that are present and differ. Moving to another category without
     * {@code displayOrder} puts the item at the end of the new category; other items are never
     * shifted. A request that changes nothing leaves {@code updatedAt} alone and writes no audit entry.
     */
    @Transactional
    public ItemResponse update(UUID restaurantId, UUID itemId, UpdateItemRequest request, InetAddress clientIp) {
        TenantContext context = authorize(restaurantId);
        UUID tenantId = context.tenantId();
        MenuItem item = items.findForUpdate(tenantId, restaurantId, itemId).orElseThrow(ItemNotFoundException::new);
        if (request.imageUrl() != null && request.imageUrl().isPresent()) {
            throw new InvalidImageUrlException();
        }

        boolean changed = false;
        if (request.categoryId() != null && !request.categoryId().orElseThrow().equals(item.getCategoryId())) {
            UUID newCategory = request.categoryId().orElseThrow();
            requireCategory(tenantId, restaurantId, newCategory);
            item.setCategoryId(newCategory);
            if (request.displayOrder() == null) {
                item.setDisplayOrder(MenuCategoryService.next(items.maxDisplayOrder(tenantId, restaurantId, newCategory)));
            }
            changed = true;
        }
        if (request.displayOrder() != null && request.displayOrder().orElseThrow() != item.getDisplayOrder()) {
            item.setDisplayOrder(request.displayOrder().orElseThrow());
            changed = true;
        }
        if (request.name() != null && !request.name().orElseThrow().equals(item.getName())) {
            item.setName(request.name().orElseThrow());
            changed = true;
        }
        if (request.description() != null) {
            String description = blankToNull(request.description().orElse(null));
            if (!Objects.equals(description, item.getDescription())) {
                item.setDescription(description);
                changed = true;
            }
        }
        if (request.imageUrl() != null && item.getImageUrl() != null) {
            item.setImageUrl(null);   // only null is accepted until issue 9
            changed = true;
        }
        if (request.isActive() != null && request.isActive().orElseThrow() != item.isActive()) {
            item.setActive(request.isActive().orElseThrow());
            changed = true;
        }
        BigDecimal oldPrice = item.getBasePrice();
        boolean priceChanged = request.basePrice() != null
            && request.basePrice().orElseThrow().compareTo(oldPrice) != 0;
        if (priceChanged) {
            item.setBasePrice(request.basePrice().orElseThrow());
            changed = true;
        }

        if (changed) {
            saveAndFlush(item);
        }
        if (priceChanged) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("tenantId", tenantId.toString());
            details.put("restaurantId", restaurantId.toString());
            details.put("itemId", item.getId().toString());
            details.put("oldPrice", oldPrice.toPlainString());
            details.put("newPrice", item.getBasePrice().toPlainString());
            auditLog.record(new AuditEvent(tenantId, context.userId(), PRICE_CHANGED, ENTITY_TYPE, item.getId(),
                details, clientIp));
        }
        return response(tenantId, restaurantId, item);
    }

    // ---------------------------------------------------------------- helpers

    /** The item with its modifier groups (one more statement). */
    private ItemResponse response(UUID tenantId, UUID restaurantId, MenuItem item) {
        return ItemResponse.of(item, modifierGroups.groupsOf(tenantId, restaurantId, List.of(item.getId()))
            .getOrDefault(item.getId(), List.of()));
    }

    private TenantContext authorize(UUID restaurantId) {
        TenantContext context = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER);
        access.requireRestaurant(restaurantId);
        return context;
    }

    /** BR-005: a category of this restaurant; unknown and foreign ones look the same (422). */
    private void requireCategory(UUID tenantId, UUID restaurantId, UUID categoryId) {
        if (!categories.existsByTenantIdAndRestaurantIdAndId(tenantId, restaurantId, categoryId)) {
            throw new CategoryNotFoundException();
        }
    }

    /** The database backstop for BR-005 surfaces as 422 too, never 500. */
    private MenuItem saveAndFlush(MenuItem item) {
        try {
            return items.saveAndFlush(item);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.isViolationOf(ex, "fk_menu_items_category")) {
                throw new CategoryNotFoundException();
            }
            throw ex;
        }
    }

    private static ItemOrder orderOf(Sort sort) {
        Sort.Order first = sort.iterator().next();
        boolean desc = first.isDescending();
        return switch (first.getProperty()) {
            case "displayOrder" -> desc ? ItemOrder.DISPLAY_ORDER_DESC : ItemOrder.DISPLAY_ORDER_ASC;
            case "name" -> desc ? ItemOrder.NAME_DESC : ItemOrder.NAME_ASC;
            case "basePrice" -> desc ? ItemOrder.BASE_PRICE_DESC : ItemOrder.BASE_PRICE_ASC;
            case "updatedAt" -> desc ? ItemOrder.UPDATED_AT_DESC : ItemOrder.UPDATED_AT_ASC;
            default -> throw new IllegalStateException("Unsortable property " + first.getProperty());
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
