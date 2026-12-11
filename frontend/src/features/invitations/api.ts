import { api } from "@/lib/api/client";

import type { AcceptInvitationResponse, InvitationPreview, NewAccountRequest } from "./types";

/*
 * Invitee side of staff invitations (FR-074, BR-036). The token in the link is the credential: it
 * goes in the path only, and error bodies never repeat it.
 */

const path = (token: string) => `/invitations/${encodeURIComponent(token)}`;

/** Public; sent without the session, which the server ignores here anyway. */
export const previewInvitation = (token: string) => api<InvitationPreview>(path(token), { anonymous: true });

/**
 * New account. Sent anonymously: with someone else's access token on this browser the server
 * would try to add *that* user and answer `INVITATION_EMAIL_MISMATCH`.
 */
export const acceptAsNewAccount = (token: string, body: NewAccountRequest) =>
  api<AcceptInvitationResponse>(`${path(token)}/accept`, { method: "POST", body, anonymous: true });

/** Existing account: the signed-in user (whose email must be the invited one) joins. No body. */
export const acceptAsSignedInUser = (token: string) =>
  api<AcceptInvitationResponse>(`${path(token)}/accept`, { method: "POST" });
