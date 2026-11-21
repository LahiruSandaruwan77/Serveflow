"use client";

import { useCallback, useLayoutEffect, useRef, type DependencyList, type RefObject } from "react";

/**
 * A highlight that slides between navigation items instead of jumping. The container must be
 * `position: relative`; the indicator is an absolutely positioned element inside it. It is moved
 * with `transform` (and sized with width/height on the indicator only, so nothing else reflows).
 *
 * - `selector` finds the active item inside the container (re-checked whenever `deps` change).
 * - `axis: "y"` keeps the indicator's own left/right from CSS and only moves it vertically (the
 *   sidebar, whose width animates); `"both"` also sets x and width (the bottom bar).
 * - The first placement and resizes are instant; only moves between items animate.
 * - Call `moveTo(element)` on click so the highlight moves at once, before the route changes.
 */
export function useActiveIndicator<C extends HTMLElement, I extends HTMLElement>(
  containerRef: RefObject<C | null>,
  selector: string,
  deps: DependencyList,
  axis: "y" | "both" = "y",
) {
  const indicatorRef = useRef<I>(null);
  const placed = useRef(false);

  const place = useCallback(
    (target: HTMLElement | null, animate: boolean) => {
      const indicator = indicatorRef.current;
      if (!indicator) return;
      if (!target || target.getClientRects().length === 0) {
        indicator.style.opacity = "0";
        placed.current = false;
        return;
      }
      // Skip the slide on the first placement (it would fly in from the top) and on resizes.
      indicator.style.transitionDuration = animate && placed.current ? "" : "0s";
      const x = axis === "both" ? target.offsetLeft : 0;
      indicator.style.transform = `translate3d(${x}px, ${target.offsetTop}px, 0)`;
      indicator.style.height = `${target.offsetHeight}px`;
      if (axis === "both") indicator.style.width = `${target.offsetWidth}px`;
      indicator.style.opacity = "1";
      placed.current = true;
    },
    [axis],
  );

  const find = useCallback(
    () => containerRef.current?.querySelector<HTMLElement>(selector) ?? null,
    [containerRef, selector],
  );

  useLayoutEffect(() => {
    place(find(), true);
    // eslint-disable-next-line react-hooks/exhaustive-deps -- re-measure when the caller's deps change
  }, deps);

  // Follow layout changes (rail opening, rotation, font load) without animating.
  useLayoutEffect(() => {
    const container = containerRef.current;
    if (!container || typeof ResizeObserver === "undefined") return;
    const observer = new ResizeObserver(() => place(find(), false));
    observer.observe(container);
    return () => observer.disconnect();
  }, [containerRef, find, place]);

  const moveTo = useCallback((target: HTMLElement | null) => place(target, true), [place]);

  return { indicatorRef, moveTo };
}
