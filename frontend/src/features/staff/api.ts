import { api } from "@/lib/api/client";
import { PAGE_SIZE } from "@/lib/pagination";

import type {
  Invitation,
  InvitationStatus,
  IssueInvitationRequest,
  IssuedInvitation,
  Member,
  MemberFilters,
  PageResponse,
  ResetLink,
  UpdateMemberRequest,
} from "./types";

/*
 * Staff API (SRS 5.2). OWNER, and MANAGER within Section 2.5; the server filters a manager's
 * lists and checks every change. Branch names come from `listBranches` (features/branches/api.ts).
 * Responses holding a link (issue, resend, reset) go straight to the share dialog and nowhere else.
 */

const base = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}`;

const query = (params: Record<string, string | number | undefined>) => {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) if (value !== undefined && value !== "") search.set(key, String(value));
  return search.toString();
};

export const listMembers = (
  tenantId: string,
  { page = 0, size = PAGE_SIZE, ...filters }: MemberFilters & { page?: number; size?: number } = {},
) =>
  api<PageResponse<Member>>(
    `${base(tenantId)}/members?${query({ ...filters, page, size, sort: "fullName,asc" })}`,
  );

export const updateMember = (tenantId: string, membershipId: string, body: UpdateMemberRequest) =>
  api<Member>(`${base(tenantId)}/members/${encodeURIComponent(membershipId)}`, { method: "PATCH", body });

export const createResetLink = (tenantId: string, membershipId: string) =>
  api<ResetLink>(`${base(tenantId)}/members/${encodeURIComponent(membershipId)}/password-reset`, { method: "POST" });

export const listInvitations = (
  tenantId: string,
  { page = 0, size = PAGE_SIZE, status }: { page?: number; size?: number; status?: InvitationStatus } = {},
) =>
  api<PageResponse<Invitation>>(
    `${base(tenantId)}/invitations?${query({ status, page, size, sort: "createdAt,desc" })}`,
  );

export const issueInvitation = (tenantId: string, body: IssueInvitationRequest) =>
  api<IssuedInvitation>(`${base(tenantId)}/invitations`, { method: "POST", body });

export const resendInvitation = (tenantId: string, invitationId: string) =>
  api<IssuedInvitation>(`${base(tenantId)}/invitations/${encodeURIComponent(invitationId)}/resend`, {
    method: "POST",
  });

export const revokeInvitation = (tenantId: string, invitationId: string) =>
  api<void>(`${base(tenantId)}/invitations/${encodeURIComponent(invitationId)}/revoke`, { method: "POST" });
