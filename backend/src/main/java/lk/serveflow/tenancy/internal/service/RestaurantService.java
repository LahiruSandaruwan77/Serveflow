package lk.serveflow.tenancy.internal.service;

import static lk.serveflow.tenancy.internal.service.BranchValues.blankToNull;

import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.dto.CreateRestaurantRequest;
import lk.serveflow.tenancy.internal.dto.RestaurantResponse;
import lk.serveflow.tenancy.internal.dto.UpdateRestaurantRequest;
import lk.serveflow.tenancy.internal.exception.RestaurantHasActiveBranchesException;
import lk.serveflow.tenancy.internal.exception.RestaurantNotFoundException;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.model.RestaurantStatus;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Restaurants (FR-011, BR-002, ADR-12, issues #16, #29): list and detail for any member; create and
 * edit for the OWNER. The tenant id always comes from the {@link TenantContext}. Nothing is deleted;
 * a restaurant is deactivated instead.
 */
@Service
public class RestaurantService {

    public static final String AUDIT_ACTION_CREATED = "RESTAURANT_CREATED";
    public static final String AUDIT_ACTION_UPDATED = "RESTAURANT_UPDATED";

    private final TenantAccess access;
    private final RestaurantRepository restaurants;
    private final BranchRepository branches;
    private final AuditLog auditLog;

    RestaurantService(TenantAccess access, RestaurantRepository restaurants, BranchRepository branches,
                      AuditLog auditLog) {
        this.access = access;
        this.restaurants = restaurants;
        this.branches = branches;
        this.auditLog = auditLog;
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> list() {
        return restaurants.findAllByTenantIdOrdered(access.current().tenantId()).stream()
            .map(RestaurantResponse::of)
            .toList();
    }

    /** Any member. @throws RestaurantNotFoundException if it is not one of this tenant's */
    @Transactional(readOnly = true)
    public RestaurantResponse get(UUID restaurantId) {
        return RestaurantResponse.of(load(access.current().tenantId(), restaurantId));
    }

    /** OWNER only (SRS 2.5). The restaurant belongs to the tenant in the context. */
    @Transactional
    public RestaurantResponse create(CreateRestaurantRequest request, InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER);
        UUID tenantId = context.tenantId();

        Restaurant restaurant = new Restaurant(tenantId, request.name().trim());
        restaurant.setDescription(blankToNull(request.description()));
        restaurants.save(restaurant);

        auditLog.record(new AuditEvent(tenantId, context.userId(), AUDIT_ACTION_CREATED, "RESTAURANT",
            restaurant.getId(),
            Map.of(
                "tenantId", tenantId.toString(),
                "restaurantId", restaurant.getId().toString(),
                "name", restaurant.getName()),
            clientIp));
        return RestaurantResponse.of(restaurant);
    }

    /**
     * OWNER only (SRS 2.5). Absent fields stay as they are; {@code description: null} clears it.
     * Writes one {@code RESTAURANT_UPDATED} audit entry listing the changed fields, or none.
     *
     * @throws RestaurantNotFoundException          if it is not one of this tenant's
     * @throws RestaurantHasActiveBranchesException 409 when setting it INACTIVE while a branch is ACTIVE
     */
    @Transactional
    public RestaurantResponse update(UUID restaurantId, UpdateRestaurantRequest request, InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER);
        UUID tenantId = context.tenantId();
        Restaurant restaurant = load(tenantId, restaurantId);

        if (request.status() != null
                && request.status().orElseThrow() == RestaurantStatus.INACTIVE
                && restaurant.getStatus() != RestaurantStatus.INACTIVE
                && branches.countByTenantIdAndRestaurantIdAndStatus(tenantId, restaurantId, BranchStatus.ACTIVE) > 0) {
            throw new RestaurantHasActiveBranchesException();
        }

        Changes changes = new Changes();
        if (request.name() != null) {
            changes.apply("name", restaurant.getName(), request.name().orElseThrow().trim(), restaurant::setName);
        }
        if (request.description() != null) {
            changes.apply("description", restaurant.getDescription(),
                blankToNull(request.description().orElse(null)), restaurant::setDescription);
        }
        if (request.status() != null) {
            changes.apply("status", restaurant.getStatus(), request.status().orElseThrow(), restaurant::setStatus);
        }

        if (!changes.isEmpty()) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("tenantId", tenantId.toString());
            details.put("restaurantId", restaurantId.toString());
            details.put("changes", changes.asMap());
            auditLog.record(new AuditEvent(tenantId, context.userId(), AUDIT_ACTION_UPDATED, "RESTAURANT",
                restaurantId, details, clientIp));
        }
        return RestaurantResponse.of(restaurant);
    }

    private Restaurant load(UUID tenantId, UUID restaurantId) {
        return restaurants.findByTenantIdAndId(tenantId, restaurantId).orElseThrow(RestaurantNotFoundException::new);
    }
}
