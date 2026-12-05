package lk.serveflow.tenancy.internal.dto;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;

/**
 * {@code PATCH /api/v1/tenants/{tenantId}/members/{membershipId}} body (FR-016–FR-018, issue #32).
 * Every field is optional (SRS 5.2 PATCH semantics). Each component has three states, as in
 * {@link UpdateBranchRequest}:
 *
 * <ul>
 *   <li>Java {@code null}: the field was absent, so the value stays as it is;</li>
 *   <li>{@code Optional.empty()}: the field was JSON {@code null}. No field here can be cleared, so
 *       this fails validation (400 {@code VALIDATION_FAILED});</li>
 *   <li>a present value: the new value.</li>
 * </ul>
 *
 * <p>Rules across fields are checked by the service: role OWNER forces {@code allBranches}; when the
 * resulting {@code allBranches} is {@code true}, {@code branchIds} is ignored; otherwise the member
 * must keep or get at least one branch.
 */
public record UpdateMemberRequest(
        @Schema(description = "A MANAGER may set only CASHIER or KITCHEN_STAFF. OWNER forces allBranches")
        Optional<@NotNull MembershipRole> role,
        @Schema(description = "Switching from true to false needs branchIds in the same request")
        Optional<@NotNull Boolean> allBranches,
        @Schema(description = "Replaces the member's whole branch set: at least one active branch of the tenant, "
            + "no duplicates. Ignored when the resulting allBranches is true")
        Optional<@NotNull @Size(max = 100) List<@NotNull UUID>> branchIds,
        @Schema(description = "ACTIVE or INACTIVE. Deactivation applies from the member's next request")
        Optional<@NotNull MembershipStatus> status) {
}
