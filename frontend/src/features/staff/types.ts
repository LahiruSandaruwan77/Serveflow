import type { TenantRole } from "@/features/auth/types";

/*
 * Staff members and invitations, inviter side (FR-016–FR-019, FR-074, FR-075). Field names follow
 * the backend records: MemberResponse, InvitationListItem, InvitationResponse,
 * PasswordResetLinkResponse and PageResponse. Instants are ISO-8601 strings.
 */

export type MemberStatus = "ACTIVE" | "INACTIVE";
export type InvitationStatus = "PENDING" | "ACCEPTED" | "REVOKED" | "EXPIRED";

/** `PageResponse<T>`: `page` is 0-based (SRS 5.2). */
export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** `MemberResponse`: one membership of the tenant with its user. */
export interface Member {
  membershipId: string;
  userId: string;
  fullName: string;
  email: string;
  phone: string | null;
  role: TenantRole;
  allBranches: boolean;
  /** Sorted; empty when `allBranches` is true. */
  branchIds: string[];
  status: MemberStatus;
  /** Last successful login in any tenant; null if never. */
  lastLoginAt: string | null;
}

/** `UpdateMemberRequest`: every field optional, none can be null. */
export interface UpdateMemberRequest {
  role?: TenantRole;
  allBranches?: boolean;
  /** Replaces the whole set; ignored when the resulting `allBranches` is true. */
  branchIds?: string[];
  status?: MemberStatus;
}

/** `PasswordResetLinkResponse`. The link is shown once and never stored. */
export interface ResetLink {
  resetUrl: string;
  expiresAt: string;
}

/** `InvitationListItem`: never carries the link. `status` is the effective status (BR-036). */
export interface Invitation {
  id: string;
  email: string;
  role: TenantRole;
  allBranches: boolean;
  branchIds: string[];
  status: InvitationStatus;
  expiresAt: string;
  createdAt: string;
  /** User id of whoever issued (or last resent) it. */
  invitedBy: string;
  acceptedAt: string | null;
}

/** `InvitationResponse` from issue and resend: the only responses with the link. */
export interface IssuedInvitation {
  id: string;
  email: string;
  role: TenantRole;
  allBranches: boolean;
  branchIds: string[];
  status: InvitationStatus;
  expiresAt: string;
  inviteUrl: string;
}

/** `IssueInvitationRequest`. `branchIds` is ignored when `allBranches` is true or the role is OWNER. */
export interface IssueInvitationRequest {
  email: string;
  role: TenantRole;
  allBranches: boolean;
  branchIds?: string[];
}

export interface MemberFilters {
  role?: TenantRole;
  status?: MemberStatus;
  branchId?: string;
}
