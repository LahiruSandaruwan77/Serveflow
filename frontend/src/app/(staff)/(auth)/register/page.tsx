import type { Metadata } from "next";

import { RegisterWizard } from "@/features/auth/components/RegisterWizard";

export const metadata: Metadata = { title: "Register your business" };

/** UC-01, FR-009: owner, business, restaurant and first branch in one request. */
export default function RegisterPage() {
  return <RegisterWizard />;
}
