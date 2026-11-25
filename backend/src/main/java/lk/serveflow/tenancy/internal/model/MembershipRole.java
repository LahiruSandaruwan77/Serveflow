package lk.serveflow.tenancy.internal.model;

/** Role of a user within a tenant. Matches {@code ck_tenant_memberships_role} (SRS 2.4, 2.5). */
public enum MembershipRole {
    OWNER,
    MANAGER,
    CASHIER,
    KITCHEN_STAFF
}
