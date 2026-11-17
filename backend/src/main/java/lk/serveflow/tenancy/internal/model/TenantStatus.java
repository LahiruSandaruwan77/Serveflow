package lk.serveflow.tenancy.internal.model;

/** Matches {@code ck_tenants_status}. A suspended tenant cannot operate (BR-031). */
public enum TenantStatus {
    ACTIVE,
    SUSPENDED
}
