package lk.serveflow.tenancy.internal.model;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;

/**
 * Restricts a tenant membership to one branch ({@code branch_memberships}, BR-004). Only used
 * when the membership does not have {@code allBranches}. Tenant-owned; the table has no
 * timestamps.
 */
@Entity
@Table(name = "branch_memberships")
public class BranchMembership extends BaseEntity {

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "membership_id", nullable = false, updatable = false)
    private UUID membershipId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    protected BranchMembership() {
    }

    public BranchMembership(UUID tenantId, UUID membershipId, UUID branchId) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.membershipId = Objects.requireNonNull(membershipId, "membershipId");
        this.branchId = Objects.requireNonNull(branchId, "branchId");
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getMembershipId() {
        return membershipId;
    }

    public UUID getBranchId() {
        return branchId;
    }
}
