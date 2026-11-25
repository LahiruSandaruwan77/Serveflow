import type { ReactNode } from "react";

import { AuthFrame } from "@/features/auth/components/AuthFrame";

/** /login and /register share one frame, so the desktop panel can slide between them. */
export default function AuthLayout({ children }: { children: ReactNode }) {
  return <AuthFrame>{children}</AuthFrame>;
}
