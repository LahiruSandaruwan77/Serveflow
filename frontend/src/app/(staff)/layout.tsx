import type { ReactNode } from "react";

import { Toaster } from "sonner";

import { AuthProvider } from "@/features/auth/AuthProvider";

/**
 * Staff side of the app: login, registration, restaurant dashboards and platform admin. Customer
 * QR pages (/q, /o) sit outside this group so guests never trigger a session restore.
 */
export default function StaffLayout({ children }: { children: ReactNode }) {
  return (
    <AuthProvider>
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
