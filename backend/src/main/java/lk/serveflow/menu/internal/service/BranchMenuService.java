package lk.serveflow.menu.internal.service;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.menu.event.ItemAvailabilityChanged;
import lk.serveflow.menu.internal.dto.BranchMenuItemResponse;
import lk.serveflow.menu.internal.dto.ReplaceBranchMenuItemRequest;
import lk.serveflow.menu.internal.dto.UpdateAvailabilityRequest;
import lk.serveflow.menu.internal.exception.ItemNotFoundException;
import lk.serveflow.menu.internal.model.BranchMenuItem;
import lk.serveflow.menu.internal.repository.BranchMenuItemRepository;
import lk.serveflow.menu.internal.repository.BranchMenuSearch.BranchMenuFilter;
import lk.serveflow.menu.internal.repository.BranchMenuSearch.BranchMenuOrder;
import lk.serveflow.menu.internal.repository.BranchMenuSearch.BranchMenuPage;
import lk.serveflow.menu.internal.repository.MenuItemRepository;
import lk.serveflow.menu.internal.repository.MenuItemSearch.ItemFilter;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.shared.web.PageParams;
import lk.serveflow.shared.web.PageResponse;
import lk.serveflow.tenancy.api.BranchRef;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A branch's menu: price overrides and availability (FR-024, FR-025, BR-004, BR-006, BR-009, ADR-04,
 * NFR-011, issue #35).
 *
 * <p><b>Access.</b> Any member may read the menu of a branch they may use. Prices and the full replacement
 * are for OWNER and MANAGER; the "sold out" toggle also for CASHIER and KITCHEN_STAFF (SRS 2.5). The role
 * is checked before the branch, and the branch with {@link TenantAccess#requireBranchRef}, which also gives
 * the branch's restaurant: an item must belong to it (BR-006), otherwise {@code ITEM_NOT_FOUND}. The
 * restaurant is never taken from a request. An inactive branch can still be read and edited (ADR-12).
 *
 * <p><b>Rows.</b> No {@code branch_menu_items} row means available at the base price (BR-006). A write
 * locks the row ({@code FOR UPDATE}); if there is none it inserts one with the defaults
 * ({@code ON CONFLICT DO NOTHING}, so two first writes at once never fail on the unique constraint) and
 * locks it then. Writes are idempotent; a write that changes nothing still leaves the row in place, but
 * writes no audit entry, publishes no event and leaves {@code updated_at} alone. "Sold out" stays until
 * someone switches it back (decision D1).
 *
 * <p><b>Audit (FR-068).</b> {@value #PRICE_CHANGED} when the override really changes (compared with
 * {@code compareTo}; no override counts as {@code null}) and {@value #AVAILABILITY_CHANGED} when the
 * availability really changes (no row counts as available), both with entity type {@value #ENTITY_TYPE}
 * and the old and new value. {@code AuditEvent} details cannot hold {@code null}, so a missing override is
 * a missing {@code oldPriceOverride} or {@code newPriceOverride} key. {@code "scope": "BRANCH_OVERRIDE"} tells
 * these {@code PRICE_CHANGED} entries apart from the item-level ones of {@link MenuItemService}.
 *
 * <p><b>Event (ADR-04).</b> {@link ItemAvailabilityChanged} when the availability really changed,
 * published inside the transaction so {@code AFTER_COMMIT} listeners see it only after the commit.
 */
@Service
public class BranchMenuService {

    public static final String PRICE_CHANGED = MenuItemService.PRICE_CHANGED;
    public static final String AVAILABILITY_CHANGED = "AVAILABILITY_CHANGED";
    static final String ENTITY_TYPE = "BRANCH_MENU_ITEM";
    static final String SCOPE = "BRANCH_OVERRIDE";

    /** {@code sort} values of the list; the default (no {@code sort}) is the menu order. */
    static final PageParams.Sorting SORTING = PageParams.Sorting.of("displayOrder", Sort.Direction.ASC,
        "displayOrder", "name", "effectivePrice");

    private final TenantAccess access;
    private final MenuItemRepository items;
    private final BranchMenuItemRepository rows;
    private final AuditLog auditLog;
    private final BranchMenuEvents events;

    BranchMenuService(TenantAccess access, MenuItemRepository items, BranchMenuItemRepository rows, AuditLog auditLog,
                      BranchMenuEvents events) {
        this.access = access;
        this.items = items;
        this.rows = rows;
        this.auditLog = auditLog;
        this.events = events;
    }

    // ------------------------------------------------------------------- read

    /**
     * One page of every item of the branch's restaurant, inactive ones included, with this branch's
     * price and availability.
     *
     * @throws ValidationFailedException 400 naming each invalid parameter
     */
    @Transactional(readOnly = true)
    public PageResponse<BranchMenuItemResponse> list(UUID branchId, String categoryId, String available,
                                                     String hasOverride, String active, String hasImage, String q,
                                                     String page, String size, String sort) {
        UUID tenantId = access.current().tenantId();
        BranchRef branch = access.requireBranchRef(branchId);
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
        Boolean availableFilter = parseBoolean("available", available, errors);
        Boolean overrideFilter = parseBoolean("hasOverride", hasOverride, errors);
        Boolean activeFilter = parseBoolean("active", active, errors);
        Boolean imageFilter = parseBoolean("hasImage", hasImage, errors);
        String namePattern = null;
        if (q != null && !q.isBlank()) {
            String text = q.trim();
            if (text.length() > MenuItemService.Q_MAX) {
                errors.put("q", "must be at most " + MenuItemService.Q_MAX + " characters");
            } else {
                namePattern = ItemFilter.containsPattern(text);
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        BranchMenuOrder order = sort == null || sort.isBlank() ? BranchMenuOrder.MENU : orderOf(pageable.getSort());
        long offset = (long) pageable.getPageNumber() * pageable.getPageSize();
        BranchMenuPage found = rows.search(tenantId, branch.restaurantId(), branch.id(),
            new BranchMenuFilter(categoryFilter, availableFilter, overrideFilter, activeFilter, imageFilter, namePattern),
            order, offset, pageable.getPageSize());
        int totalPages = (int) ((found.total() + pageable.getPageSize() - 1) / pageable.getPageSize());
        return new PageResponse<>(found.rows().stream().map(BranchMenuItemResponse::of).toList(),
            pageable.getPageNumber(), pageable.getPageSize(), found.total(), totalPages);
    }

    // ------------------------------------------------------------------ write

    /**
     * Full replacement of the branch's price override and availability (OWNER, MANAGER). A
     * {@code null} override means the base price; it keeps the row.
     */
    @Transactional
    public BranchMenuItemResponse replace(UUID branchId, UUID itemId, ReplaceBranchMenuItemRequest request,
                                          InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER);
        BranchRef branch = access.requireBranchRef(branchId);
        return write(context, branch, itemId, true, request.priceOverride().orElse(null), request.isAvailable(),
            clientIp);
    }

    /** The "sold out" toggle (all four roles). Never reads or changes the price. */
    @Transactional
    public BranchMenuItemResponse setAvailability(UUID branchId, UUID itemId, UpdateAvailabilityRequest request,
                                                  InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER, TenantRole.CASHIER,
            TenantRole.KITCHEN_STAFF);
        BranchRef branch = access.requireBranchRef(branchId);
        return write(context, branch, itemId, false, null, request.isAvailable(), clientIp);
    }

    private BranchMenuItemResponse write(TenantContext context, BranchRef branch, UUID itemId, boolean setPrice,
                                         BigDecimal newOverride, boolean newAvailable, InetAddress clientIp) {
        UUID tenantId = context.tenantId();
        UUID restaurantId = branch.restaurantId();
        // BR-006: only an item of the branch's own restaurant; anything else looks unknown (404).
        if (itemId == null || !items.existsByTenantIdAndRestaurantIdAndId(tenantId, restaurantId, itemId)) {
            throw new ItemNotFoundException();
        }
        BranchMenuItem row = lockOrCreate(tenantId, restaurantId, branch.id(), itemId);

        BigDecimal oldOverride = row.getPriceOverride();
        boolean oldAvailable = row.isAvailable();
        boolean priceChanged = setPrice && !sameAmount(oldOverride, newOverride);
        boolean availabilityChanged = oldAvailable != newAvailable;
        if (priceChanged) {
            row.setPriceOverride(newOverride);
        }
        if (availabilityChanged) {
            row.setAvailable(newAvailable);
        }
        if (priceChanged || availabilityChanged) {
            rows.saveAndFlush(row);
        }

        if (priceChanged) {
            Map<String, Object> details = details(tenantId, restaurantId, branch.id(), itemId);
            details.put("scope", SCOPE);
            if (oldOverride != null) {
                details.put("oldPriceOverride", oldOverride.toPlainString());
            }
            if (row.getPriceOverride() != null) {
                details.put("newPriceOverride", row.getPriceOverride().toPlainString());
            }
            auditLog.record(new AuditEvent(tenantId, context.userId(), PRICE_CHANGED, ENTITY_TYPE, row.getId(), details,
                clientIp));
        }
        if (availabilityChanged) {
            Map<String, Object> details = details(tenantId, restaurantId, branch.id(), itemId);
            details.put("oldIsAvailable", oldAvailable);
            details.put("newIsAvailable", newAvailable);
            auditLog.record(new AuditEvent(tenantId, context.userId(), AVAILABILITY_CHANGED, ENTITY_TYPE, row.getId(),
                details, clientIp));
            events.availabilityChanged(new ItemAvailabilityChanged(tenantId, branch.id(), itemId, newAvailable));
        }
        return BranchMenuItemResponse.of(rows.findRow(tenantId, restaurantId, branch.id(), itemId)
            .orElseThrow(ItemNotFoundException::new));
    }

    /**
     * The branch's row for the item, locked {@code FOR UPDATE}. Without one, inserts it with the defaults
     * (a concurrent insert of the same row makes this a no-op after waiting for it) and locks it then.
     */
    private BranchMenuItem lockOrCreate(UUID tenantId, UUID restaurantId, UUID branchId, UUID itemId) {
        return rows.findForUpdate(tenantId, branchId, itemId).orElseGet(() -> {
            rows.insertIfAbsent(UUID.randomUUID(), tenantId, restaurantId, branchId, itemId);
            return rows.findForUpdate(tenantId, branchId, itemId).orElseThrow(() ->
                new IllegalStateException("branch_menu_items row missing after insert"));
        });
    }

    // ---------------------------------------------------------------- helpers

    /** Equal amounts ignoring scale ({@code 10.0} and {@code 10.00}); {@code null} only equals {@code null}. */
    static boolean sameAmount(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static Map<String, Object> details(UUID tenantId, UUID restaurantId, UUID branchId, UUID itemId) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("tenantId", tenantId.toString());
        details.put("restaurantId", restaurantId.toString());
        details.put("branchId", branchId.toString());
        details.put("itemId", itemId.toString());
        return details;
    }

    /** {@code true} or {@code false} ignoring case and spaces; blank or absent is no filter. */
    private static Boolean parseBoolean(String name, String value, Map<String, String> errors) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (trimmed.equals("true") || trimmed.equals("false")) {
            return Boolean.valueOf(trimmed);
        }
        errors.put(name, "must be true or false");
        return null;
    }

    private static BranchMenuOrder orderOf(Sort sort) {
        Sort.Order first = sort.iterator().next();
        boolean desc = first.isDescending();
        return switch (first.getProperty()) {
            case "displayOrder" -> desc ? BranchMenuOrder.DISPLAY_ORDER_DESC : BranchMenuOrder.DISPLAY_ORDER_ASC;
            case "name" -> desc ? BranchMenuOrder.NAME_DESC : BranchMenuOrder.NAME_ASC;
            case "effectivePrice" -> desc ? BranchMenuOrder.EFFECTIVE_PRICE_DESC : BranchMenuOrder.EFFECTIVE_PRICE_ASC;
            default -> throw new IllegalStateException("Unsortable property " + first.getProperty());
        };
    }
}
