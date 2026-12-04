package lk.serveflow.tenancy.internal.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lk.serveflow.shared.Emails;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A staff invitation ({@code user_invitations}, FR-074, BR-036). Tenant-owned. The invitee is
 * identified by email only, stored normalised ({@link Emails#normalize}); the link's token is
 * stored only as its SHA-256 hash.
 *
 * <p>{@code branchIds} is a JSON array; it is empty when {@code allBranches} is set. An OWNER
 * invitation always has all branches (BR-004), as the membership it creates must.
 *
 * <p>Only {@link #status} and {@link #acceptedAt} change after creation; a resend creates a new row.
 */
@Entity
@Table(name = "user_invitations")
public class UserInvitation extends BaseEntity {

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "email", nullable = false, updatable = false, columnDefinition = "citext")
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, updatable = false, length = 20)
    private MembershipRole role;

    @Column(name = "all_branches", nullable = false, updatable = false)
    private boolean allBranches;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "branch_ids", nullable = false, updatable = false, columnDefinition = "jsonb")
    private List<UUID> branchIds = new ArrayList<>();

    @Column(name = "token_hash", nullable = false, updatable = false, length = 128)
    private String tokenHash;

    @Column(name = "invited_by", nullable = false, updatable = false)
    private UUID invitedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InvitationStatus status = InvitationStatus.PENDING;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserInvitation() {
    }

    /**
     * A new {@code PENDING} invitation. {@code allBranches} is forced to {@code true} for an OWNER, and
     * {@code branchIds} is stored empty whenever {@code allBranches} is {@code true}.
     *
     * @param createdAt from the application clock, so it is consistent with {@code expiresAt}
     */
    public UserInvitation(UUID tenantId, String email, MembershipRole role, boolean allBranches, List<UUID> branchIds,
                          String tokenHash, UUID invitedBy, Instant createdAt, Instant expiresAt) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.email = Objects.requireNonNull(Emails.normalize(email), "email");
        this.role = Objects.requireNonNull(role, "role");
        this.allBranches = allBranches || role == MembershipRole.OWNER;
        this.branchIds = this.allBranches ? new ArrayList<>() : new ArrayList<>(Objects.requireNonNull(branchIds));
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.invitedBy = Objects.requireNonNull(invitedBy, "invitedBy");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    /**
     * The status as every reader must see it (BR-036): a {@code PENDING} row whose expiry has passed
     * is {@code EXPIRED}, whether or not the row has been updated yet.
     */
    public InvitationStatus effectiveStatus(Instant now) {
        return status == InvitationStatus.PENDING && isExpiredAt(now) ? InvitationStatus.EXPIRED : status;
    }

    /** Usable means {@code PENDING} and {@code expires_at > now} (BR-036). */
    public boolean isUsableAt(Instant now) {
        return effectiveStatus(now) == InvitationStatus.PENDING;
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getEmail() {
        return email;
    }

    public MembershipRole getRole() {
        return role;
    }

    public boolean isAllBranches() {
        return allBranches;
    }

    /** Unmodifiable; empty when {@link #isAllBranches()}. */
    public List<UUID> getBranchIds() {
        return List.copyOf(branchIds);
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UUID getInvitedBy() {
        return invitedBy;
    }

    /** The stored status; readers want {@link #effectiveStatus}. */
    public InvitationStatus getStatus() {
        return status;
    }

    public void setStatus(InvitationStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    /** Marks the invitation {@code ACCEPTED} at {@code now}. */
    public void accept(Instant now) {
        this.status = InvitationStatus.ACCEPTED;
        this.acceptedAt = Objects.requireNonNull(now, "now");
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
