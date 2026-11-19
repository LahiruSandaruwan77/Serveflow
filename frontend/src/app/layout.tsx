import type { ReactNode } from "react";

import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";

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
// Zoom: double-tap zoom is off (touch-action: manipulation in globals.css) and inputs are 16px on
// phones so iOS does not zoom on focus. Pinch zoom stays available (WCAG 1.4.4).
export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  viewportFit: "cover",
  themeColor: "#ffffff",
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="en" className={inter.variable}>
      <body className="font-sans">{children}</body>
    </html>
  );
}
