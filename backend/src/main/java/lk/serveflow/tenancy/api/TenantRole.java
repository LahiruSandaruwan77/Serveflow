package lk.serveflow.tenancy.api;

/** A user's role within a tenant, as other modules see it (SRS 2.4, 2.5). */
public enum TenantRole {
    OWNER,
    MANAGER,
    CASHIER,
    KITCHEN_STAFF
}
