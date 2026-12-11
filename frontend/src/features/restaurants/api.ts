import type { Restaurant } from "@/features/branches/api";
import { api } from "@/lib/api/client";

/*
 * Restaurants (FR-011, ADR-12). Listing uses `listRestaurants` in features/branches/api.ts, which
 * the branches page already loads. Create and edit are OWNER only.
 */

/** `CreateRestaurantRequest`. */
export interface CreateRestaurantRequest {
  name: string;
  description: string | null;
}

/** `UpdateRestaurantRequest`: every field optional; `description: null` clears it. */
export interface UpdateRestaurantRequest {
  name?: string;
  description?: string | null;
  status?: Restaurant["status"];
}

const base = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}/restaurants`;

export const createRestaurant = (tenantId: string, body: CreateRestaurantRequest) =>
  api<Restaurant>(base(tenantId), { method: "POST", body });

export const updateRestaurant = (tenantId: string, restaurantId: string, body: UpdateRestaurantRequest) =>
  api<Restaurant>(`${base(tenantId)}/${encodeURIComponent(restaurantId)}`, { method: "PATCH", body });
