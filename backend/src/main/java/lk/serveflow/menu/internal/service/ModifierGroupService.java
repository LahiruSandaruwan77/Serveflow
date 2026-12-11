package lk.serveflow.menu.internal.service;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.menu.internal.dto.CreateModifierGroupRequest;
import lk.serveflow.menu.internal.dto.CreateModifierOptionRequest;
import lk.serveflow.menu.internal.dto.ModifierGroupDetailResponse;
import lk.serveflow.menu.internal.dto.ModifierGroupResponse;
import lk.serveflow.menu.internal.dto.ModifierOptionResponse;
import lk.serveflow.menu.internal.dto.ReorderOptionsRequest;
import lk.serveflow.menu.internal.dto.UpdateModifierGroupRequest;
import lk.serveflow.menu.internal.dto.UpdateModifierOptionRequest;
import lk.serveflow.menu.internal.exception.GroupMinExceedsOptionsException;
import lk.serveflow.menu.internal.exception.GroupNotFoundException;
import lk.serveflow.menu.internal.exception.InvalidOrderException;
import lk.serveflow.menu.internal.exception.OptionNotFoundException;
import lk.serveflow.menu.internal.model.ModifierGroup;
import lk.serveflow.menu.internal.model.ModifierOption;
import lk.serveflow.menu.internal.repository.ItemModifierGroupRepository;
import lk.serveflow.menu.internal.repository.ModifierGroupRepository;
import lk.serveflow.menu.internal.repository.ModifierOptionRepository;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modifier groups and their options (FR-076, FR-077, BR-005, BR-009, ADR-06, ADR-12, NFR-011, issue #34).
 * OWNER and MANAGER only (SRS 2.5), and the restaurant must pass {@link TenantAccess#requireRestaurant}
 * (decision D3). The tenant comes from the tenant context and the restaurant from the path, never from a
 * body.
 *
 * <p><b>Enough options.</b> A group always has at least {@code minSelections} active options, whether or
 * not the group itself is active, otherwise no customer could order an item that uses it. Creating a
 * group, raising its minimum and deactivating an option are refused with 422
 * {@code GROUP_MIN_EXCEEDS_OPTIONS} if they would break that. Every change to a group or one of its options
 * first locks the group row ({@code FOR UPDATE}), then counts, so two concurrent deactivations cannot both
 * pass. Locks are always taken group first, then options in id order.
 *
 * <p>Audit (FR-068): {@value MenuItemService#PRICE_CHANGED} when an option's additional price really
 * changes, with the old and new value. Nothing else here is listed in FR-068.
 */
@Service
public class ModifierGroupService {

    static final String OPTION_ENTITY_TYPE = "MODIFIER_OPTION";

    private final TenantAccess access;
    private final ModifierGroupRepository groups;
    private final ModifierOptionRepository options;
    private final ItemModifierGroupRepository assignments;
    private final AuditLog auditLog;

    ModifierGroupService(TenantAccess access, ModifierGroupRepository groups, ModifierOptionRepository options,
                         ItemModifierGroupRepository assignments, AuditLog auditLog) {
        this.access = access;
        this.groups = groups;
        this.options = options;
        this.assignments = assignments;
        this.auditLog = auditLog;
    }

    // ------------------------------------------------------------------- read

    /**
     * Every group of the restaurant with its options, inactive ones included, by name ignoring case, then
     * id. Two statements however many groups and options there are (NFR-011).
     */
    @Transactional(readOnly = true)
    public List<ModifierGroupResponse> list(UUID restaurantId) {
        UUID tenantId = authorize(restaurantId).tenantId();
        List<ModifierGroup> all = groups.findAllOrdered(tenantId, restaurantId);
        if (all.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<ModifierOptionResponse>> byGroup = new LinkedHashMap<>();
        for (ModifierOption option : options.findByGroups(tenantId, all.stream().map(ModifierGroup::getId).toList())) {
            byGroup.computeIfAbsent(option.getGroupId(), id -> new ArrayList<>()).add(ModifierOptionResponse.of(option));
        }
        return all.stream().map(group -> ModifierGroupResponse.of(group, byGroup.getOrDefault(group.getId(), List.of())))
            .toList();
    }

    /** One group with its options and the items it is attached to. */
    @Transactional(readOnly = true)
    public ModifierGroupDetailResponse get(UUID restaurantId, UUID groupId) {
        UUID tenantId = authorize(restaurantId).tenantId();
        ModifierGroup group = groups.findByTenantIdAndRestaurantIdAndId(tenantId, restaurantId, groupId)
            .orElseThrow(GroupNotFoundException::new);
        List<ModifierGroupDetailResponse.ItemSummary> usedBy = assignments.findItemsUsing(tenantId, restaurantId, groupId)
            .stream().map(item -> new ModifierGroupDetailResponse.ItemSummary(item.id(), item.name())).toList();
        return ModifierGroupDetailResponse.of(response(tenantId, group), usedBy);
    }

    // ----------------------------------------------------------------- groups

    /**
     * Creates a group with its options; the order of {@code options} becomes their display order 1..n.
     *
     * @throws ValidationFailedException       400 if {@code minSelections > maxSelections}
     * @throws GroupMinExceedsOptionsException 422 if fewer options are active than {@code minSelections}
     */
    @Transactional
    public ModifierGroupResponse create(UUID restaurantId, CreateModifierGroupRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        requireMinNotAboveMax(request.minSelections(), request.maxSelections());
        long active = request.options().stream().filter(CreateModifierOptionRequest::activeOrDefault).count();
        requireEnoughOptions(request.minSelections(), active);

        ModifierGroup group = new ModifierGroup(tenantId, restaurantId, request.name(), request.minSelections(),
            request.maxSelections());
        if (request.isActive() != null) {
            group.setActive(request.isActive());
        }
        groups.saveAndFlush(group);
        List<ModifierOption> created = new ArrayList<>();
        int order = 1;
        for (CreateModifierOptionRequest option : request.options()) {
            created.add(newOption(tenantId, group.getId(), option, order++));
        }
        options.saveAll(created);
        options.flush();
        return ModifierGroupResponse.of(group, created.stream().map(ModifierOptionResponse::of).toList());
    }

    /**
     * Applies the fields that are present and differ. min and max are checked as the resulting pair (the
     * new value if sent, else the current one). A request that changes nothing writes nothing.
     */
    @Transactional
    public ModifierGroupResponse update(UUID restaurantId, UUID groupId, UpdateModifierGroupRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        ModifierGroup group = lockGroup(tenantId, restaurantId, groupId);
        int min = request.minSelections() != null ? request.minSelections().orElseThrow() : group.getMinSelections();
        int max = request.maxSelections() != null ? request.maxSelections().orElseThrow() : group.getMaxSelections();
        requireMinNotAboveMax(min, max);
        if (min > group.getMinSelections()) {
            requireEnoughOptions(min, options.countActive(tenantId, groupId));
        }

        boolean changed = false;
        if (request.name() != null && !request.name().orElseThrow().equals(group.getName())) {
            group.setName(request.name().orElseThrow());
            changed = true;
        }
        if (min != group.getMinSelections()) {
            group.setMinSelections(min);
            changed = true;
        }
        if (max != group.getMaxSelections()) {
            group.setMaxSelections(max);
            changed = true;
        }
        if (request.isActive() != null && request.isActive().orElseThrow() != group.isActive()) {
            group.setActive(request.isActive().orElseThrow());
            changed = true;
        }
        if (changed) {
            groups.saveAndFlush(group);
        }
        return response(tenantId, group);
    }

    // ---------------------------------------------------------------- options

    /** Adds an option at the end of the group (highest display order + 1). Never breaks the minimum. */
    @Transactional
    public ModifierOptionResponse addOption(UUID restaurantId, UUID groupId, CreateModifierOptionRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        lockGroup(tenantId, restaurantId, groupId);
        int order = MenuCategoryService.next(options.maxDisplayOrder(tenantId, groupId));
        ModifierOption option = options.save(newOption(tenantId, groupId, request, order));
        options.flush();
        return ModifierOptionResponse.of(option);
    }

    /**
     * Applies the fields that are present and differ. Deactivating is refused (422) if the group would
     * then have fewer active options than its minimum. A real price change writes
     * {@value MenuItemService#PRICE_CHANGED}; orders already placed keep their price (BR-009).
     */
    @Transactional
    public ModifierOptionResponse updateOption(UUID restaurantId, UUID groupId, UUID optionId,
                                               UpdateModifierOptionRequest request, InetAddress clientIp) {
        TenantContext context = authorize(restaurantId);
        UUID tenantId = context.tenantId();
        ModifierGroup group = lockGroup(tenantId, restaurantId, groupId);
        ModifierOption option = options.findForUpdate(tenantId, groupId, optionId)
            .orElseThrow(OptionNotFoundException::new);

        boolean deactivate = request.isActive() != null && !request.isActive().orElseThrow() && option.isActive();
        if (deactivate) {
            requireEnoughOptions(group.getMinSelections(), options.countActive(tenantId, groupId) - 1);
        }

        boolean changed = false;
        if (request.name() != null && !request.name().orElseThrow().equals(option.getName())) {
            option.setName(request.name().orElseThrow());
            changed = true;
        }
        if (request.isActive() != null && request.isActive().orElseThrow() != option.isActive()) {
            option.setActive(request.isActive().orElseThrow());
            changed = true;
        }
        BigDecimal oldPrice = option.getAdditionalPrice();
        boolean priceChanged = request.additionalPrice() != null
            && request.additionalPrice().orElseThrow().compareTo(oldPrice) != 0;
        if (priceChanged) {
            option.setAdditionalPrice(request.additionalPrice().orElseThrow());
            changed = true;
        }

        if (changed) {
            options.flush();
        }
        if (priceChanged) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("tenantId", tenantId.toString());
            details.put("restaurantId", restaurantId.toString());
            details.put("groupId", groupId.toString());
            details.put("optionId", optionId.toString());
            details.put("oldPrice", oldPrice.toPlainString());
            details.put("newPrice", option.getAdditionalPrice().toPlainString());
            auditLog.record(new AuditEvent(tenantId, context.userId(), MenuItemService.PRICE_CHANGED,
                OPTION_ENTITY_TYPE, optionId, details, clientIp));
        }
        return ModifierOptionResponse.of(option);
    }

    /**
     * Sets the options' display orders 1..n in the order of {@code orderedIds}, which must be exactly the
     * group's option ids, inactive ones included, each once (422 {@code INVALID_ORDER} otherwise). The
     * group row, then its option rows (in id order), are locked first, so two reorders never mix.
     */
    @Transactional
    public ModifierGroupResponse reorderOptions(UUID restaurantId, UUID groupId, ReorderOptionsRequest request) {
        UUID tenantId = authorize(restaurantId).tenantId();
        ModifierGroup group = lockGroup(tenantId, restaurantId, groupId);
        List<UUID> existing = options.lockIds(tenantId, groupId);
        List<UUID> ordered = request.orderedIds();
        Set<UUID> unique = new HashSet<>(ordered);
        if (unique.size() != ordered.size() || ordered.size() != existing.size() || !unique.containsAll(existing)) {
            throw new InvalidOrderException("orderedIds must list every option of the group exactly once.");
        }
        for (ModifierOption option : options.findByGroups(tenantId, List.of(groupId))) {
            int order = ordered.indexOf(option.getId()) + 1;
            if (option.getDisplayOrder() != order) {
                option.setDisplayOrder(order);
            }
        }
        // Managed entities: the query in response() flushes the new orders first (auto flush).
        return response(tenantId, group);
    }

    // ---------------------------------------------------------------- helpers

    private TenantContext authorize(UUID restaurantId) {
        TenantContext context = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER);
        access.requireRestaurant(restaurantId);
        return context;
    }

    private ModifierGroup lockGroup(UUID tenantId, UUID restaurantId, UUID groupId) {
        return groups.findForUpdate(tenantId, restaurantId, groupId).orElseThrow(GroupNotFoundException::new);
    }

    private ModifierGroupResponse response(UUID tenantId, ModifierGroup group) {
        return ModifierGroupResponse.of(group, options.findByGroups(tenantId, List.of(group.getId())).stream()
            .map(ModifierOptionResponse::of).toList());
    }

    private static ModifierOption newOption(UUID tenantId, UUID groupId, CreateModifierOptionRequest request,
                                            int order) {
        ModifierOption option = new ModifierOption(tenantId, groupId, request.name(), request.priceOrZero(), order);
        option.setActive(request.activeOrDefault());
        return option;
    }

    /** 400 on {@code maxSelections}, as {@code ck_modifier_groups_selections} would refuse the pair. */
    private static void requireMinNotAboveMax(int min, int max) {
        if (min > max) {
            throw ValidationFailedException.of("maxSelections", "must be at least minSelections (" + min + ")");
        }
    }

    private static void requireEnoughOptions(int min, long activeOptions) {
        if (activeOptions < min) {
            throw new GroupMinExceedsOptionsException(min, activeOptions);
        }
    }
}
