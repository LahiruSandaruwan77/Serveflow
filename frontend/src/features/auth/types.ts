/** `GET /api/v1/me` (FR-070). Only ACTIVE memberships are listed. */
export type TenantRole = "OWNER" | "MANAGER" | "CASHIER" | "KITCHEN_STAFF";
export type TenantStatus = "ACTIVE" | "SUSPENDED";
export type PlatformRole = "SUPER_ADMIN" | null;

export interface Membership {
  tenantId: string;
  tenantName: string;
  tenantSlug: string;
  tenantStatus: TenantStatus;
  role: TenantRole;
  allBranches: boolean;
  /** Assigned branches when `allBranches` is false; empty otherwise. */
  branchIds: string[];
}

export interface Me {
  id: string;
  email: string;
  fullName: string;
  platformRole: PlatformRole;
  mustChangePassword: boolean;
  memberships: Membership[];
}

export const roleLabels: Record<TenantRole, string> = {
  OWNER: "Owner",
  MANAGER: "Manager",
  CASHIER: "Cashier",
  KITCHEN_STAFF: "Kitchen staff",
};
