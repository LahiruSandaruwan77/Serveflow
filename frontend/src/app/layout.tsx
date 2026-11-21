import type { ReactNode } from "react";

import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";

import { SPLASH_SCRIPT } from "@/features/auth/authMotion";

import "./globals.css";

const inter = Inter({ subsets: ["latin"], variable: "--font-inter", display: "swap" });

export const metadata: Metadata = {
  title: { default: "Serveflow", template: "%s · Serveflow" },
  description: "Restaurant management: QR ordering, POS, kitchen display and reports.",
  applicationName: "Serveflow",
  // Installed from Safari's "Add to Home Screen": full screen, light status bar.
  appleWebApp: { capable: true, title: "Serveflow", statusBarStyle: "default" },
  formatDetection: { telephone: false },
};

// viewportFit "cover" lets pages use env(safe-area-inset-*) around the notch and home bar.
// Zoom stays allowed here, so customer pages (/q, /o) meet WCAG 1.4.4 (resize text). The staff
// app turns it off in app/(staff)/layout.tsx.
export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  viewportFit: "cover",
  themeColor: "#ffffff",
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    // suppressHydrationWarning: SPLASH_SCRIPT (and some browser extensions) add attributes to
    // <html> before React hydrates.
    <html lang="en" className={inter.variable} suppressHydrationWarning>
      <head>
        {/* Before first paint: flag the auth opening splash so the form never flashes first. */}
        <script dangerouslySetInnerHTML={{ __html: SPLASH_SCRIPT }} />
      </head>
      <body className="font-sans">
        {children}
      </body>
    </html>
  );
}
