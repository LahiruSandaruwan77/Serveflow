"use client";

import { useEffect } from "react";

/**
 * iOS Safari ignores `user-scalable=no`, so block its pinch gesture directly. Other browsers obey
 * the viewport meta (layout.tsx). Renders nothing.
 */
export function ZoomGuard() {
  useEffect(() => {
    const block = (event: Event) => event.preventDefault();
    const pinch = (event: TouchEvent) => {
      if (event.touches.length > 1) event.preventDefault();
    };
    document.addEventListener("gesturestart", block);
    document.addEventListener("touchmove", pinch, { passive: false });
    return () => {
      document.removeEventListener("gesturestart", block);
      document.removeEventListener("touchmove", pinch);
    };
  }, []);
  return null;
}
