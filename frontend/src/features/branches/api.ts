import { api } from "@/lib/api/client";

/** `GET /tenants/{tenantId}/branches` item (FR-006, FR-012). Rates are fractions: 0.1 = 10%. */
export interface Branch {
  id: string;
  restaurantId: string;
  name: string;
  code: string;
  address: string | null;
  phone: string | null;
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

const base = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}`;

export const listBranches = (tenantId: string) => api<Branch[]>(`${base(tenantId)}/branches`);
export const listRestaurants = (tenantId: string) => api<Restaurant[]>(`${base(tenantId)}/restaurants`);
export const createBranch = (tenantId: string, body: CreateBranchRequest) =>
  api<Branch>(`${base(tenantId)}/branches`, { method: "POST", body });
