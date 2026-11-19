import type { ReactNode } from "react";

import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";

import { ZoomGuard } from "@/components/ZoomGuard";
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
// Zoom is off so the app behaves like a native POS/kitchen app on tablets and phones (team decision,
// #17): no pinch zoom (maximumScale/userScalable), no double-tap zoom (touch-action: manipulation in
// globals.css), and 16px inputs on phones so iOS does not zoom on focus. Trade-off: WCAG 1.4.4
// (resize text). iOS Safari ignores user-scalable, so <ZoomGuard> blocks the pinch gesture there.
export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  maximumScale: 1,
  userScalable: false,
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
        <ZoomGuard />
        {children}
      </body>
    </html>
  );
}
