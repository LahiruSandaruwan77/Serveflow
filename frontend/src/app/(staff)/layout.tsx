import type { ReactNode } from "react";

import type { Viewport } from "next";
import { Toaster } from "sonner";

import { ZoomGuard } from "@/components/ZoomGuard";
import { AuthProvider } from "@/features/auth/AuthProvider";

/*
 * Zoom is off for staff screens only, so the POS and kitchen display behave like a native app on
 * tablets and phones (team decision, #17): no pinch zoom here, no double-tap zoom (touch-action:
 * manipulation in globals.css), and 16px inputs on phones so iOS does not zoom on focus. Trade-off:
 * WCAG 1.4.4. iOS Safari ignores user-scalable, so <ZoomGuard> blocks the pinch gesture there.
 * Next merges this with the root viewport, which keeps zoom on for customer pages.
 */
export const viewport: Viewport = { maximumScale: 1, userScalable: false };

/**
 * Staff side of the app: login, registration, restaurant dashboards and platform admin. Customer
 * QR pages (/q, /o) sit outside this group so guests never trigger a session restore.
 */
export default function StaffLayout({ children }: { children: ReactNode }) {
  return (
    <AuthProvider>
      <ZoomGuard />
      {children}
      <Toaster
        position="top-right"
        closeButton
        toastOptions={{
          classNames: {
            toast: "!rounded-control !border-line !font-sans !shadow-card",
            title: "!text-sm !font-semibold !text-ink",
            description: "!text-[13px] !text-muted",
          },
        }}
      />
    </AuthProvider>
  );
}
