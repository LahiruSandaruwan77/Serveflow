package lk.serveflow.tenancy.internal.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A user's role in a tenant ({@code tenant_memberships}, BR-003). Tenant-owned. The user is
 * referenced by id only (identity module).
 *
 * <p>BR-004 / {@code ck_tenant_memberships_owner_all}: an OWNER always has all branches. The
 * constructor and setters enforce this so the database never receives a row it would reject.
 */
@Entity
@Table(name = "tenant_memberships")
public class TenantMembership extends BaseEntity {

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private MembershipRole role;

    @Column(name = "all_branches", nullable = false)
    private boolean allBranches;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MembershipStatus status = MembershipStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantMembership() {
    }

    /** {@code allBranches} is forced to {@code true} when {@code role} is OWNER (BR-004). */
    public TenantMembership(UUID tenantId, UUID userId, MembershipRole role, boolean allBranches) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.role = Objects.requireNonNull(role, "role");
        setAllBranches(allBranches);
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getUserId() {
        return userId;
    }

    public MembershipRole getRole() {
        return role;
    }

    /** Changing the role to OWNER also sets {@code allBranches} (BR-004). */
    public void setRole(MembershipRole role) {
        this.role = Objects.requireNonNull(role, "role");
        if (role == MembershipRole.OWNER) {
            this.allBranches = true;
        }
    }

    public boolean isAllBranches() {
        return allBranches;
    }

    /** Ignored ({@code allBranches} stays {@code true}) for an OWNER (BR-004). */
    public void setAllBranches(boolean allBranches) {
        this.allBranches = allBranches || role == MembershipRole.OWNER;
    }

    public MembershipStatus getStatus() {
        return status;
    }

    public void setStatus(MembershipStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
