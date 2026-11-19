import type { MetadataRoute } from "next";

/**
 * Web app manifest so staff can "Add to Home Screen" and open Serveflow full screen on tablets
 * and phones (POS, kitchen, dashboard). No service worker: offline use is out of MVP scope (SRS 9.2).
 */
export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "Serveflow",
    short_name: "Serveflow",
    description: "Restaurant management: QR ordering, POS, kitchen display and reports.",
    start_url: "/login",
    scope: "/",
    display: "standalone",
    background_color: "#f3f6fc",
    theme_color: "#ffffff",
    icons: [
      { src: "/icon-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png" },
      { src: "/icon-maskable-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
}
