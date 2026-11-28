package lk.serveflow.tenancy.internal.service;

import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.tenancy.api.OrderActivityPort;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.dto.TenantResponse;
import lk.serveflow.tenancy.internal.dto.UpdateTenantRequest;
import lk.serveflow.tenancy.internal.exception.CurrencyLockedException;
import lk.serveflow.tenancy.internal.exception.TenantNotFoundException;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tenant settings (FR-010, FR-072, BR-017, issue #29). The tenant is always the one in the
 * {@link TenantContext}; {@code tenants} is a global table, so it is read by id.
 */
@Service
public class TenantService {

    public static final String AUDIT_ACTION_SETTINGS_CHANGED = "TENANT_SETTINGS_CHANGED";

    private final TenantAccess access;
    private final TenantRepository tenants;
    private final OrderActivityPort orderActivity;
    private final AuditLog auditLog;

    TenantService(TenantAccess access, TenantRepository tenants, OrderActivityPort orderActivity, AuditLog auditLog) {
        this.access = access;
        this.tenants = tenants;
        this.orderActivity = orderActivity;
        this.auditLog = auditLog;
    }

    /** Any member. */
    @Transactional(readOnly = true)
    public TenantResponse get() {
        UUID tenantId = access.current().tenantId();
        return TenantResponse.of(load(tenantId), orderActivity.tenantHasOrders(tenantId));
    }

    /**
     * OWNER only (SRS 2.5). Absent fields stay as they are; the slug never changes. The currency cannot
     * change once the tenant has orders (FR-072). A new timezone is only the default for branches
     * created later; existing branches keep theirs (BR-017). Writes one {@code TENANT_SETTINGS_CHANGED}
     * audit entry listing the changed fields, or none if nothing changed.
     *
     * @throws CurrencyLockedException 409 if the currency would change and the tenant has orders
     */
    @Transactional
    public TenantResponse update(UpdateTenantRequest request, InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER);
        UUID tenantId = context.tenantId();
        Tenant tenant = load(tenantId);
        boolean currencyLocked = orderActivity.tenantHasOrders(tenantId);

        if (request.currencyCode() != null) {
            String currency = request.currencyCode().orElseThrow();
            if (currencyLocked && !currency.equals(tenant.getCurrencyCode())) {
                throw new CurrencyLockedException();
            }
        }

        Changes changes = new Changes();
        if (request.name() != null) {
            changes.apply("name", tenant.getName(), request.name().orElseThrow().trim(), tenant::setName);
        }
        if (request.timezone() != null) {
            changes.apply("timezone", tenant.getTimezone(), request.timezone().orElseThrow(), tenant::setTimezone);
        }
        if (request.currencyCode() != null) {
            changes.apply("currencyCode", tenant.getCurrencyCode(), request.currencyCode().orElseThrow(),
                tenant::setCurrencyCode);
        }

        if (!changes.isEmpty()) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("tenantId", tenantId.toString());
            details.put("changes", changes.asMap());
            auditLog.record(new AuditEvent(tenantId, context.userId(), AUDIT_ACTION_SETTINGS_CHANGED, "TENANT",
                tenantId, details, clientIp));
        }
        return TenantResponse.of(tenant, currencyLocked);
    }

    /** The context was resolved from an existing membership, so a missing row means it just vanished. */
    private Tenant load(UUID tenantId) {
        return tenants.findById(tenantId).orElseThrow(TenantNotFoundException::new);
    }
}
