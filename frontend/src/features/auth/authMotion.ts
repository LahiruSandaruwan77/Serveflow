/*
 * Motion for the auth frame's dark overlay (AuthFrame). Two moves, both WAAPI on transform,
 * opacity and clip-path only:
 *
 * - Opening splash (once per browser session): the overlay starts full screen with the logo in
 *   the middle (its entrance is CSS, so it plays before hydration). It then shrinks to the dark
 *   band (phones, tablets) or the desktop panel while the logo flies into place, fades into the
 *   real band or panel, and the form rises in.
 * - Band dip (phones and tablets, login <-> register): the band drops to cover the screen with the
 *   logo in the middle, the route changes underneath, then it rises again onto the new form.
 *
 * The root layout's inline script sets `html[data-sf-splash]` before first paint when the splash
 * should run (see SPLASH_SCRIPT), so the form never flashes before the overlay covers it.
 */

export const SPLASH_KEY = "sf-splash-seen";

/** Runs in <head> before paint: marks the page for the splash on the first auth visit this session. */
export const SPLASH_SCRIPT = `try{var p=location.pathname;if((p==="/login"||p.indexOf("/register")===0)&&!sessionStorage.getItem("${SPLASH_KEY}")&&!matchMedia("(prefers-reduced-motion: reduce)").matches){document.documentElement.setAttribute("data-sf-splash","")}}catch(e){}`;

const EASE_OUT = "cubic-bezier(0.23, 1, 0.32, 1)"; // --sf-ease-out
const EASE_IN_OUT = "cubic-bezier(0.77, 0, 0.175, 1)"; // --sf-ease-in-out
const FULL = "inset(0px 0px 0px 0px round 0px 0px 0px 0px)";

export type OverlayParts = {
  overlay: HTMLElement;
  /** Full-screen layer that carries the logo's flight transform. */
  move: HTMLElement;
  /** The overlay's logo, centred and scaled up by CSS. */
  logo: HTMLElement;
  /** The dark band or desktop panel the overlay turns into. */
  target: HTMLElement;
  /** The real logo inside `target`. */
  targetLogo: HTMLElement;
  /** Page content revealed after the overlay leaves. */
  content: HTMLElement;
};

export const prefersReducedMotion = () =>
  matchMedia("(prefers-reduced-motion: reduce)").matches;
export const isDesktop = () => matchMedia("(min-width: 64rem)").matches;

/** clip-path that cuts the full-screen overlay down to `el`'s box, corners included. */
function clipTo(el: HTMLElement, overlay: HTMLElement) {
  const r = el.getBoundingClientRect();
  const o = overlay.getBoundingClientRect();
  const s = getComputedStyle(el);
  return `inset(${r.top - o.top}px ${o.right - r.right}px ${o.bottom - r.bottom}px ${r.left - o.left}px round ${s.borderTopLeftRadius} ${s.borderTopRightRadius} ${s.borderBottomRightRadius} ${s.borderBottomLeftRadius})`;
}

/** Transform (origin: the overlay logo's top-left) that lands the overlay logo on the real one. */
function flight({ move, logo, targetLogo }: OverlayParts) {
  const from = logo.getBoundingClientRect();
  const to = targetLogo.getBoundingClientRect();
  move.style.transformOrigin = `${from.left}px ${from.top}px`;
  return `translate3d(${to.left - from.left}px, ${to.top - from.top}px, 0) scale(${to.width / from.width})`;
}

function reveal(content: HTMLElement, delay: number) {
  return content.animate(
    [
      { opacity: 0, transform: "translate3d(0, 16px, 0)" },
      { opacity: 1, transform: "translate3d(0, 0, 0)" },
    ],
    { duration: 420, delay, easing: EASE_OUT, fill: "backwards" },
  );
}

/** Overlay (full screen) -> band or panel, then fade into it; the content rises in meanwhile. */
function uncover(parts: OverlayParts, duration: number) {
  const { overlay, move, target, content } = parts;
  overlay.style.display = "block";
  const anims = [
    overlay.animate(
      [{ clipPath: FULL }, { clipPath: clipTo(target, overlay) }],
      {
        duration,
        easing: EASE_IN_OUT,
        fill: "forwards",
      },
    ),
    move.animate([{ transform: "none" }, { transform: flight(parts) }], {
      duration,
      easing: EASE_IN_OUT,
      fill: "forwards",
    }),
    overlay.animate([{ opacity: 1 }, { opacity: 0 }], {
      duration: 160,
      delay: duration - 80,
      easing: "linear",
      fill: "forwards",
    }),
    reveal(content, duration * 0.55),
  ];
  return Promise.all(anims.map((a) => a.finished)).then(
    () => {
      overlay.style.display = "";
      anims.forEach((a) => a.cancel());
    },
    () => {},
  );
}

/** Opening splash. The logo entrance already ran in CSS; hold it briefly, then uncover. */
export function playSplash(parts: OverlayParts) {
  const root = document.documentElement;
  const hold = Math.max(120, 700 - performance.now());
  const timer = window.setTimeout(() => {
    // Measure the logo at its resting size even if its CSS entrance is still running.
    parts.logo.getAnimations({ subtree: true }).forEach((a) => a.finish());
    const done = uncover(parts, 560);
    // The overlay is now shown by its inline style; the content's reveal holds it hidden.
    root.removeAttribute("data-sf-splash");
    void done.then(() => {
      try {
        sessionStorage.setItem(SPLASH_KEY, "1");
      } catch {
        // Private mode: the splash simply plays again next visit.
      }
    });
  }, hold);
  // Keep the flag on cleanup: React's dev double-run mounts again and replays from here.
  return () => window.clearTimeout(timer);
}

/** Band dip, first half: band -> full screen, logo to the middle. Resolves when covered. */
export function coverFromBand(parts: OverlayParts) {
  const { overlay, move, target } = parts;
  overlay.style.display = "block";
  const anims = [
    overlay.animate(
      [{ clipPath: clipTo(target, overlay) }, { clipPath: FULL }],
      {
        duration: 340,
        easing: EASE_IN_OUT,
        fill: "forwards",
      },
    ),
    move.animate([{ transform: flight(parts) }, { transform: "none" }], {
      duration: 340,
      easing: EASE_IN_OUT,
      fill: "forwards",
    }),
  ];
  return Promise.all(anims.map((a) => a.finished)).then(() => {
    // Hold the covered state with plain styles so the next animations start from it.
    anims.forEach((a) => {
      a.commitStyles();
      a.cancel();
    });
  });
}

/** Band dip, second half: rise back onto the new route's band. */
export function uncoverToBand(parts: OverlayParts) {
  return uncover(parts, 440).then(() => {
    parts.overlay.style.clipPath = "";
    parts.move.style.transform = "";
  });
}
