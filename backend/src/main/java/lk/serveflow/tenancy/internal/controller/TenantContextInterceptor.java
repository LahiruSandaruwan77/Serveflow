package lk.serveflow.tenancy.internal.controller;

import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.serveflow.identity.api.CurrentUser;
import lk.serveflow.shared.Uuids;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.internal.exception.TenantNotFoundException;
import lk.serveflow.tenancy.internal.service.TenantAccessService;
import lk.serveflow.tenancy.internal.service.TenantContextResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Resolves the {@link TenantContext} for every {@code /api/v1/tenants/{tenantId}/**} request
 * (ADR-02) and stores it on the request for {@link TenantAccessService}.
 *
 * <p><b>Interceptor, not a servlet filter.</b> It runs after Spring Security, so an unauthenticated
 * request has already been answered with 401. Exceptions thrown here go through
 * {@code GlobalExceptionHandler} like any controller exception, so every error has the same RFC 9457
 * shape and stable {@code code} (ADR-13) without a second JSON writer.
 *
 * <p>The tenant id is read from the raw path segment, not from a handler's path variable, so the
 * check applies to every handler under the prefix, whatever its variable is called. A segment that is
 * not a canonical UUID gets the same 404 as a tenant the caller does not belong to.
 */
@Component
class TenantContextInterceptor implements HandlerInterceptor {

    static final String PREFIX = "/api/v1/tenants/";

    private final CurrentUser currentUser;
    private final TenantContextResolver resolver;

    TenantContextInterceptor(CurrentUser currentUser, TenantContextResolver resolver) {
        this.currentUser = currentUser;
        this.resolver = resolver;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }
        UUID tenantId = tenantIdOf(request).orElseThrow(TenantNotFoundException::new);
        TenantContext context = resolver.resolve(tenantId, currentUser.id());
        request.setAttribute(TenantAccessService.CONTEXT_ATTRIBUTE, context);
        return true;
    }

    /** The segment after {@value #PREFIX}, if it is a canonical UUID. */
    static Optional<UUID> tenantIdOf(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(PREFIX)) {
            return Optional.empty();
        }
        String rest = path.substring(PREFIX.length());
        int slash = rest.indexOf('/');
        return Uuids.parse(slash < 0 ? rest : rest.substring(0, slash));
    }
}
