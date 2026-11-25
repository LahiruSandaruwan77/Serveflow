package lk.serveflow.tenancy.internal.service;

import java.util.List;

import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.internal.dto.RestaurantResponse;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Restaurant list for any member of the tenant (BR-002, issue #16). Create/edit is M2 (FR-011). */
@Service
public class RestaurantService {

    private final TenantAccess access;
    private final RestaurantRepository restaurants;

    RestaurantService(TenantAccess access, RestaurantRepository restaurants) {
        this.access = access;
        this.restaurants = restaurants;
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> list() {
        return restaurants.findAllByTenantIdOrdered(access.current().tenantId()).stream()
            .map(RestaurantResponse::of)
            .toList();
    }
}
