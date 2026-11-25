import type { ReactNode } from "react";

/**
 * Remounts on every navigation inside this segment, so each page fades and rises in
 * (`.sf-page-enter`, transform + opacity only, off with reduced motion). The shell around it stays put.
 */
export default function Template({ children }: { children: ReactNode }) {
  return <div className="sf-page-enter">{children}</div>;
}
