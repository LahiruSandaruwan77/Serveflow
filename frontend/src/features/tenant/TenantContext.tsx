"use client";

import { createContext, useContext } from "react";

import type { Me, Membership } from "@/features/auth/types";

/**
 * The tenant in the URL (ADR-02) and the caller's membership in it, resolved from `/me` by the
 * shell. The server still checks membership on every request; this only drives the UI.
 */
export interface TenantContextValue {
  tenantId: string;
  membership: Membership;
  me: Me;
  isOwner: boolean;
  /**
   * Pages call this when an API call returns a tenant-level error (`TENANT_NOT_FOUND`,
   * `TENANT_SUSPENDED`, `MEMBERSHIP_INACTIVE`), so the shell can replace the page with an
   * explanation, or `PASSWORD_CHANGE_REQUIRED`, which sends the user to the change-password page
   * (FR-071). Returns true when the error was one of those.
   */
  reportTenantError: (error: unknown) => boolean;
}

export const TenantContext = createContext<TenantContextValue | null>(null);

export function useTenant(): TenantContextValue {
  const context = useContext(TenantContext);
  if (!context) throw new Error("useTenant must be used inside the tenant shell");
  return context;
}
