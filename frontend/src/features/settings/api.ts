import { api } from "@/lib/api/client";

/** `TenantResponse` (FR-010, FR-072). */
export interface Tenant {
  id: string;
  name: string;
  /** Used in links; never changes. */
  slug: string;
  status: "ACTIVE" | "SUSPENDED";
  currencyCode: string;
  /** IANA zone: the default for new branches (BR-017). */
  timezone: string;
  /** True once the tenant has orders: the currency can no longer change. */
  currencyLocked: boolean;
}

/** `PATCH /tenants/{tenantId}` body (`UpdateTenantRequest`). OWNER only; none can be cleared. */
export interface UpdateTenantRequest {
  name?: string;
  timezone?: string;
  currencyCode?: string;
}

const path = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}`;

export const getTenant = (tenantId: string) => api<Tenant>(path(tenantId));
export const updateTenant = (tenantId: string, body: UpdateTenantRequest) =>
  api<Tenant>(path(tenantId), { method: "PATCH", body });
