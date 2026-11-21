---
name: demo-ui-reference
description: Serveflow's Figma-made Demo UI (design/demo-ui) is the design source of truth. Use before building or changing ANY frontend component, page, dashboard or screen — look the design up there first and port it into the Next.js frontend; if it is not there, build it in the same design language using the Demo UI tokens.
metadata:
  project: serveflow
  version: "1.0.0"
---

# Demo UI Reference (Serveflow design source of truth)

`design/demo-ui/` is a Vite + React prototype exported from Figma Make. It holds the
approved Serveflow look: the Phase 1 component library and the Phase 2 Owner/Manager
dashboards. It is **reference only** — never import from it, never run it as part of the
app, never edit it to "fix" the real app.

## The rule: Demo UI first

For every frontend task (new component, page, screen, dashboard, state, dialog):

1. **Look it up first.** Search `design/demo-ui/src/App.tsx` (index below) and the CSS.
2. **Found it →** port that design into `frontend/` faithfully: same layout, spacing,
   radius, colors, typography, icon, states (hover, active, disabled, loading, empty, error)
   and responsive behaviour. Only change what Next.js, accessibility or real data requires.
3. **Not found →** build it in the same design language: reuse the `--sf-*` tokens, the
   existing primitives (Button, Badge, StatusPill, Card, Table…) and the nearest similar
   Demo UI pattern. Do not introduce a new palette, font, radius scale or visual style.
4. **Say which case it was** in the PR description: "ported from Demo UI: `<Component>`"
   or "new, follows Demo UI pattern of `<Component>`".

Other design skills (`impeccable`, `ui-ux-pro-max`, `design-taste-frontend`, animation
skills) still apply for polish, accessibility and motion — but they never override the
Demo UI look. If they conflict, Demo UI wins; raise the conflict in the PR.

## Where things are

| File | What it holds |
|---|---|
| `design/demo-ui/src/App.tsx` | All components and screens (one ~6,300-line file) |
| `design/demo-ui/src/index.css` | Tokens (`:root`), base styles, component library CSS |
| `design/demo-ui/src/dashboard.css` | Phase 2 dashboard layout and responsive rules |

This copy in the repo is the **only** Demo UI to reference — not any folder outside the
repo. To view it: `cd design/demo-ui && npm install && npm run dev` → http://localhost:5173.
The app has a switcher: **Phase 1 · Components** and **Phase 2 · Dashboard**.

Find a component quickly:

```bash
grep -n "^function " design/demo-ui/src/App.tsx
grep -n "\.status-pill" design/demo-ui/src/index.css
```

## Index of App.tsx (approximate line numbers — grep to confirm)

### Primitives (lines ~125–190, ~3724)
- `Icon` (inline SVG set: grid, layers, store, user, lock, monitor, chef, phone, shield,
  bell, route, code, search, plus, check, arrow, clock, wifi, cart, alert, receipt)
- `Logo`, `Badge` (`neutral | blue | green | emerald | amber | red | indigo | purple`)
- `Btn` (`primary | outline | ghost | light | dark | danger`, optional icon)
- `StatusPill` (tones `success | warning | error | blue | indigo | orange | complete | refund`, sizes `sm | md`, optional dot/icon)

### Phase 1 — Component library (`PhaseOneLibrary`, ~2898–5160) — **current, preferred**
| Section | Function |
|---|---|
| Buttons | `ButtonLibrary` |
| Form components | `FormLibrary`, `FieldLabel` |
| Dropdowns & selection | `DropdownLibrary` |
| Navigation | `NavigationLibrary` |
| Cards | `CardLibrary` |
| Data tables | `TableLibrary` |
| Status badges | `BadgeLibrary` |
| Modals & dialogs | `DialogLibrary` |
| Toasts & alerts | `FeedbackLibrary` |
| Loading, empty & error states | `StateLibrary` |
| Specialized Serveflow components | `SpecializedLibrary` — food item card, availability toggle, modifier selector, order item, order summary, price breakdown, order type selector, incoming order, kitchen ticket + elapsed timer, live indicator, notification counter, payment method, cash change, payment summary/history, refund, QR table card, status timeline, stepper |

### Phase 2 — Owner & Manager dashboard (`PhaseTwoShowcase`, ~5161–6328) — **current, preferred**
`DashboardSidebar`, `DashboardHeader`, `DashboardKpi`, `SalesAnalytics`, `OrderAnalytics`,
`OperationalOverview`, `RecentOrders`, `QuickActions`, `DashboardContent`,
`DashboardScreen` (role `OWNER | MANAGER`), `ResponsiveDashboards` (tablet/mobile),
`DashboardStates`, `DashboardNotifications`.

### Earlier draft screens (~194–2900) — not rendered, use with care
`Auth` (login/register), `Shell`, `Dashboard`, `MenuManagement`, `POS`, `KDS` (kitchen
display), `Customer` / `MenuPhone` / `ItemPhone` / `TrackPhone` (QR ordering and tracking),
`Platform` (super admin), `States`, `Responsive`, `Flows`, `Handoff`, `ThemeGuide`.
These are the only reference for POS, kitchen, customer QR and platform admin screens. Use
their **layout and flow**, but take colors, radius and components from Phase 1 tokens and
primitives where the two differ.

## Design tokens (from `index.css` `:root`)

| Token | Value | Use |
|---|---|---|
| `--sf-brand-primary` | `#2563eb` | Primary actions, active nav |
| `--sf-brand-primary-hover` | `#1d4ed8` | Hover |
| `--sf-brand-accent` | `#3b82f6` | Accents, charts |
| `--sf-brand-soft` | `#dbeafe` | Soft fills, selected rows |
| `--sf-brand-subtle` | `#eff6ff` | Subtle backgrounds |
| `--sf-surface-canvas` | `#f3f6fc` | Page background |
| `--sf-surface-primary` | `#ffffff` | Cards, panels |
| `--sf-surface-secondary` | `#f8fafc` | Inset areas |
| `--sf-text-primary` | `#0f172a` | Body text |
| `--sf-text-secondary` | `#64748b` | Muted text |
| `--sf-border-default` | `#e2e8f0` | Borders |
| `--sf-success` / `--sf-warning` / `--sf-error` | `#16a34a` / `#d97706` / `#dc2626` | Status |
| `--sf-gradient-primary` | `linear-gradient(135deg, #3b82f6, #2563eb, #1d4ed8)` | Hero / highlight |
| `--sf-radius-control` / `-card` / `-modal` | `10px` / `18px` / `20px` | Radius scale |
| `--sf-shadow-card` | `0 6px 20px rgba(37,99,235,.06)` | Card shadow |
| Dashboard | sidebar `190px`, header `61px` (tablet `64px`, mobile `56px`), canvas radius `30px` | Layout (artboard scale) |
| App shell (real size) | sidebar `248px` open / rail `80px` (`--sf-dashboard-rail-width`), content max `1600px` (`--sf-dashboard-content-max`), header `72px` (tablet `64px`, mobile `56px`), canvas radius `30px` | `frontend/src/app/globals.css`; rail from `1024px`, bottom bar + right drawer below |

- **Type scale in the app:** Demo UI artboards use very small text (5–12px). The app keeps the
  layout, control heights (42–44px), colors and radii, but sets readable sizes: body and inputs
  14px (16px on phones to stop iOS zoom), labels and helper text 13px, page titles 24–28px.
- **Font:** Inter, then `ui-sans-serif, system-ui, -apple-system, "Segoe UI", sans-serif`.
- **Breakpoints:** `1150px`, `1024px`, `760px`, `560px` (max-width). Respect
  `prefers-reduced-motion`.

## Porting into the Next.js frontend

The real app is `frontend/` (Next.js 16, React 19, TypeScript, Tailwind 4). When porting:

1. **Tokens once.** Copy the `--sf-*` variables into `frontend/src/app/globals.css` under
   `:root` and expose them to Tailwind via `@theme` (e.g. `--color-brand: var(--sf-brand-primary)`).
   Load Inter with `next/font`. Do this the first time; afterwards reuse.
2. **Primitives** go to `frontend/src/components/ui/` (`Button.tsx`, `Badge.tsx`,
   `StatusPill.tsx`, `Card.tsx`, `Icon.tsx`…), typed props, same variant names as Demo UI.
3. **Feature components** (order summary, kitchen ticket, payment method…) go to
   `frontend/src/features/<feature>/components/`.
4. **Convert the CSS:** Demo UI uses plain class names (`.btn.primary`, `.status-pill.success`).
   Rewrite as Tailwind utilities using the tokens, or a CSS module when the styling is
   complex. Do not copy the global class names into `globals.css`.
5. **Next.js rules:** server components by default; add `"use client"` only for
   interaction (`useState`, handlers). Replace hard-coded demo data with props/API data
   via `src/lib/api/client.ts`. Prices and totals come from the backend.
6. **Accessibility:** real `<button>`/`<a>`, labels on inputs, focus rings, contrast AA —
   the prototype sometimes skips these; the port must not.
7. **Check widths:** customer pages at phone width; POS and kitchen at tablet width and
   1366×768; dashboards at 1440 and the Demo UI breakpoints.
8. **Compare side by side** with the running Demo UI before opening the PR.

## Serveflow app style (agreed with the team)

How the app applies Demo UI. New pages and components follow it by default.

**Process**
- Before a UI change, read this skill, then `impeccable`: run `scripts/impeccable context`, the
  matching command (`distill`, `layout`, `adapt`, `polish`…) and `reference/craft-floor.md`. Run
  `scripts/impeccable detect --json <files>` before committing.
- If a design direction is unclear, or two tweaks have missed, show 2–3 variants with previews
  and build the one that is picked. Don't keep guessing.

**Look: simple and quiet**
- Remove decoration that doesn't help the task: no initials tiles on list rows, no boxes around
  each value, no nested cards, no border on icon buttons (they get a grey background on hover
  or while open).
- Show each thing once. The page title is in the header only, never repeated in the canvas
  (keep an `sr-only` `<h1>`; `PageHeader` does this). The tenant shows once, in the header
  pill. The account (avatar, name, log out) is only in the sidebar footer.
- Keep copy short: no helper text or descriptions that restate the label.
- Phone lists: one white grouped list with dividers. Each row has:
  - the name (17px semibold) and the status pill;
  - a muted line under it (code and similar);
  - key numbers as large figures (22px bold) with small uppercase grey labels.

  Rows have about 20px vertical padding.

**Shell** (`TenantShell`, `Header`, `Sidebar`, `BottomNav`)
- Below 1024px:
  - Header: logo mark left, page name centred, notifications bell right.
  - Bottom nav: four slots plus "More", which opens the sidebar as a drawer from the right.
  - The primary add action is a `Fab` above the bottom nav.
- From 1024px:
  - An 80px icon rail that opens to 248px and pushes the content over (no overlay).
  - Header: breadcrumb and title left, tenant pill and bell right.
  - Content max width 1600px.
- Active navigation items use one sliding highlight (`useActiveIndicator`).
- Every loading state is a skeleton shaped like the real content (`Skeleton`).

**Auth screens** (`AuthFrame` in `features/auth/components/AuthFrame.tsx`, mounted by the
`(auth)` layout so it stays put between /login and /register)
- Desktop (1024px+): a floating dark panel takes 40% of the width. On /login it sits left of
  the form (one short line + "Create a business account"); on /register it slides across to the
  right (transform, ease-in-out, 560ms) and shows the steps as a vertical list + "Log in". The
  form slides in from the side the panel just left.
- Phones and tablets (<1024px, iPad Mini and Surface included): the mobile layout. A dark band
  on top (logo, "Log in" link, step progress bar) with the canvas curve, and the form on white
  below; on tablets the band content lines up with the form column.
- Opening splash, once per browser session (`features/auth/authMotion.ts`): full-screen navy
  with the logo in the middle (its bars grow in), which then shrinks into the band (phones,
  tablets) or the desktop panel while the logo flies into place and the form rises in (~1.3s).
  A head script sets `html[data-sf-splash]` before first paint so the form never flashes.
- Phones and tablets, login <-> register: "band dip". The band drops to cover the screen with
  the logo, the route changes underneath, and it rises onto the new form (`AuthSwitchLink`).
  Reduced motion skips both.
- Pages render only their form; non-form screens (loading, workspace picker, no access) call
  `useAuthFramePlain()`. Fields enter one after another (`.sf-stagger`); completed steps pop a
  check mark and fill the connecting line.

**Forms and controls**
- Never ship a native browser widget's look. Use the themed primitives. For example, every
  dropdown uses `components/ui/Select.tsx` through `SelectField`; it is searchable for long
  lists.
- Pick smart defaults instead of asking. For example, time zone fields pre-select the device's
  zone (`lib/timezone.ts`).
- Phones get bottom sheets (`Dialog`), with no close X; desktop gets centred modals.

**Motion:** `transform` and `opacity` only, short (140–320ms, the `--sf-duration-*` tokens),
and off under `prefers-reduced-motion`. App-like touch: no zoom, hidden scrollbars on touch.

## Don'ts

- Don't import anything from `design/demo-ui` into `frontend/`.
- Don't add a UI kit (MUI, Chakra, Bootstrap) that brings its own look.
- Don't invent new colors, fonts, shadows or radii — extend the token table here instead,
  and update this skill in the same PR.
- Don't change `design/demo-ui` to match the app. If the design must change, update it
  deliberately in its own PR and note it.
