import { api } from "@/lib/api/client";

/** `BranchResponse` (FR-006, FR-012, FR-013, FR-073). Rates are fractions: 0.1 = 10%. */
export interface Branch {
  id: string;
  restaurantId: string;
  name: string;
  code: string;
  address: string | null;
  phone: string | null;
  email: string | null;
  timezone: string;
  serviceChargeRate: number;
  taxRate: number;
  qrOrderingEnabled: boolean;
  qrAutoAccept: boolean;
  status: "ACTIVE" | "INACTIVE";
}

export interface Restaurant {
  id: string;
  name: string;
  description: string | null;
  logoUrl: string | null;
  status: "ACTIVE" | "INACTIVE";
}

/** `POST /tenants/{tenantId}/branches` body (FR-012, FR-013). OWNER only. */
export interface CreateBranchRequest {
  restaurantId: string;
  name: string;
  code: string;
  address: string | null;
  phone: string | null;
  /** null → the tenant's time zone (BR-017). */
  timezone: string | null;
  serviceChargeRate: number | null;
  taxRate: number | null;
}

/**
 * `PATCH /tenants/{tenantId}/branches/{branchId}` body (`UpdateBranchRequest`). Every field is
 * optional; `null` clears `address`, `phone` and `email` only. A MANAGER may send only the four
 * operational fields (`BRANCH_FIELD_FORBIDDEN` otherwise): build it with `branchPatch`.
 */
export interface UpdateBranchRequest {
  name?: string;
  code?: string;
  address?: string | null;
  phone?: string | null;
  email?: string | null;
  timezone?: string;
  status?: Branch["status"];
  serviceChargeRate?: number;
  taxRate?: number;
  qrOrderingEnabled?: boolean;
  qrAutoAccept?: boolean;
}

const base = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}`;
const branchPath = (tenantId: string, branchId: string) =>
  `${base(tenantId)}/branches/${encodeURIComponent(branchId)}`;

export const listBranches = (tenantId: string) => api<Branch[]>(`${base(tenantId)}/branches`);
export const listRestaurants = (tenantId: string) => api<Restaurant[]>(`${base(tenantId)}/restaurants`);
export const createBranch = (tenantId: string, body: CreateBranchRequest) =>
  api<Branch>(`${base(tenantId)}/branches`, { method: "POST", body });
export const getBranch = (tenantId: string, branchId: string) => api<Branch>(branchPath(tenantId, branchId));
export const updateBranch = (tenantId: string, branchId: string, body: UpdateBranchRequest) =>
  api<Branch>(branchPath(tenantId, branchId), { method: "PATCH", body });
