package lk.serveflow.tenancy.internal.controller;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Applies {@link TenantContextInterceptor} to every tenant-scoped path (ADR-02). */
@Configuration
class TenantWebConfig implements WebMvcConfigurer {

    private final TenantContextInterceptor tenantContextInterceptor;

    TenantWebConfig(TenantContextInterceptor tenantContextInterceptor) {
        this.tenantContextInterceptor = tenantContextInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // "/api/v1/tenants/**" also matches "/api/v1/tenants" itself, which then gets TENANT_NOT_FOUND.
        registry.addInterceptor(tenantContextInterceptor).addPathPatterns("/api/v1/tenants/**");
    }
}
