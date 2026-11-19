import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  // Dev-only "N" badge: bottom left, so it doesn't sit on the floating action button.
  devIndicators: { position: "bottom-left" },
};

export default nextConfig;
