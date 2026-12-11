import type { TenantRole } from "@/features/auth/types";

/** `GET /api/v1/invitations/{token}` (FR-074): `InvitationPreviewResponse`. */
export interface InvitationPreview {
  tenantName: string;
  email: string;
  role: TenantRole;
  /** The email already has an account: the invitee logs in and joins with their session. */
  accountExists: boolean;
  /** ISO-8601 instant. */
  expiresAt: string;
}

/** `POST /api/v1/invitations/{token}/accept` body for a new account: `AcceptInvitationRequest`. */
export interface NewAccountRequest {
  fullName: string;
  password: string;
  phone: string | null;
}

/** `AcceptInvitationResponse`. Accepting never logs anyone in. */
export interface AcceptInvitationResponse {
  tenantId: string;
  tenantSlug: string;
}
