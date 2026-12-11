import { api, setAccessToken, type TokenResponse } from "@/lib/api/client";

import type { Me } from "./types";

export async function login(email: string, password: string): Promise<void> {
  const token = await api<TokenResponse>("/auth/login", {
    method: "POST",
    body: { email, password },
  });
  setAccessToken(token.accessToken);
}

export async function logout(): Promise<void> {
  try {
    await api<void>("/auth/logout", { method: "POST" });
  } finally {
    setAccessToken(null);
  }
}

export const fetchMe = () => api<Me>("/me");

/**
 * `POST /me/password` (FR-071). Answers like login: the new access token replaces the one in
 * memory, and the response rotates the `sf_refresh` cookie. Every other session of the user ends.
 */
export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  const token = await api<TokenResponse>("/me/password", {
    method: "POST",
    body: { currentPassword, newPassword },
  });
  setAccessToken(token.accessToken);
}

/**
 * `POST /auth/password-reset/{token}` (FR-075), sent anonymously: the link is the credential and
 * whoever is logged in on this browser has nothing to do with it. Does not log anyone in.
 */
export const resetPassword = (token: string, newPassword: string) =>
  api<void>(`/auth/password-reset/${encodeURIComponent(token)}`, {
    method: "POST",
    body: { newPassword },
    anonymous: true,
  });

/** `POST /api/v1/auth/register` body (FR-009, UC-01). Rates are fractions: 0.18 = 18%. */
export interface RegisterBusinessRequest {
  owner: { fullName: string; email: string; password: string; phone: string | null };
  business: { name: string; currencyCode: string; timezone: string };
  restaurant: { name: string; description: string | null };
  branch: {
    name: string;
    code: string;
    address: string | null;
    phone: string | null;
    serviceChargeRate: number | null;
    taxRate: number | null;
  };
}

export interface RegisterBusinessResponse {
  userId: string;
  tenantId: string;
  tenantSlug: string;
  restaurantId: string;
  branchId: string;
}

export const registerBusiness = (body: RegisterBusinessRequest) =>
  api<RegisterBusinessResponse>("/auth/register", { method: "POST", body });
