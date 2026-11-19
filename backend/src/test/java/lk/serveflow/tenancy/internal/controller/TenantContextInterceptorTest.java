package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

/** Reading the tenant id from the request path (ADR-02). */
class TenantContextInterceptorTest {

    private static final UUID TENANT = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");

    private static MockHttpServletRequest request(String contextPath, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.setContextPath(contextPath);
        return request;
    }

    @Test
    void readsTheSegmentAfterTenants() {
        assertThat(TenantContextInterceptor.tenantIdOf(request("", "/api/v1/tenants/" + TENANT + "/branches")))
            .contains(TENANT);
        assertThat(TenantContextInterceptor.tenantIdOf(request("", "/api/v1/tenants/" + TENANT))).contains(TENANT);
    }

    @Test
    void ignoresTheContextPath() {
        assertThat(TenantContextInterceptor.tenantIdOf(request("/app", "/app/api/v1/tenants/" + TENANT + "/branches")))
            .contains(TENANT);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/v1/tenants",
        "/api/v1/tenants/",
        "/api/v1/tenants/not-a-uuid/branches",
        "/api/v1/tenants/1-2-3-4-5/branches",
        "/api/v1/tenants/0f8fad5b-d9cb-469f-a165-70867728950e;x=1/branches",
        "/api/v1/tenants/%30f8fad5b-d9cb-469f-a165-70867728950e/branches",
        "/api/v1/tenants//0f8fad5b-d9cb-469f-a165-70867728950e/branches"
    })
    void anythingButACanonicalUuidIsEmpty(String uri) {
        assertThat(TenantContextInterceptor.tenantIdOf(request("", uri))).isEmpty();
    }
}
