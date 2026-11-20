# Serveflow — UI/UX Master Plan

**Document ID:** SF-UX-01  
**Version:** 1.0 (planning baseline)  
**Language:** English specification + Sinhala implementation guidance  
**Status:** Proposed UI/UX specification; requires design and product approval  
**Coverage:** M1–M8 (M0 tooling already established in roadmap)  
**Primary readers:** Two developers, UI designer, Figma agent, coding agents, QA  
**Authoritative inputs:** `docs/srs/Serveflow_SRS.md` (SRS v1.3), `docs/ROADMAP.md`, `docs/erd/erd.mmd`  
**Important:** User reports M1 is complete. This document does not independently verify the implementation or its screens.

---

## 1. Purpose and working agreement

Serveflow is a multi-tenant restaurant-management SaaS, with **Tenant → Restaurant → Branch** hierarchy. This is the master reference for planning UI across the MVP, **including existing M1**, while implementing user-facing functionality incrementally in milestone order. The document is **not** a request to build all screens immediately.

### Outcomes

1. A common information architecture for the five SRS interfaces.
2. A role/branch-aware navigation and screen inventory aligned to M1–M8.
3. A reusable visual language and component contract for both developers.
4. A specific process to audit and align *already-built M1 screens*, preserving correct behavior.
5. Screen-level implementation and review gates for each milestone.
6. Figma/AI-agent handoff rules that prohibit invented backend features.

### Core principles

- **Design whole product; ship milestone by milestone.** Freeze shared foundations and M2 flows first; progressively detail M3–M7.
- **M1 is an existing baseline, not a redesign project.** Audit login, registration, tenant switching, branch list/create and dashboard shell; only refactor UI where necessary.
- **Permission-first.** Server determines authorization. Frontend only reflects authorized actions.
- **Branch-aware.** Every branch-scoped screen must display the selected branch and handle no branch/forbidden branch state.
- **Real states, not just happy-path mockups.** Loading, empty, validation error, network error, session expiry, success, disabled and permission denied states are part of design.
- **Shared components before duplicated pages.** Each developer owns features end-to-end (UI, API, tests), following `ROADMAP.md`.
- **Accessible and responsive.** SRS NFR-019, NFR-021 and NFR-034 (WCAG 2.1 AA should).
- **Separate MVP from later scope.** Do not silently include online payment, inventory, loyalty, reservations, floor plans or offline POS in MVP.

## 2. Source of truth and decision hierarchy

| Source | Controls | Change policy |
|---|---|---|
| `Serveflow_SRS.md` | Roles, permissions, functional requirements, API conventions, business rules, MVP boundaries | If UI conflicts, revise design—not business rules. |
| `ROADMAP.md` | Sequence, issue milestones, developer A/B ownership | Track changes in GitHub issues. |
| Existing working M1 code | Implemented route names, APIs, behavior, shared components | Inspect first; do not assume this plan matches code paths. |
| This master plan | Proposed IA, UX patterns, design handoff and quality gates | Update when approved designs change. |
| Figma files | Visual implementation reference after approval | Must trace to SRS and screen inventory. |

**Known vs proposed:** The SRS explicitly specifies **five UI interfaces**, roles, permissions and the Next.js/React/Tailwind stack. Exact sidebar labels, frontend paths, screen segmentation, colors, typography and component library below are **proposals** and are not mandates from the SRS.

## 3. Product users and interfaces

| Interface (SRS §5.1) | Users | Main job | Form factor | Navigation model |
|---|---|---|---|---|
| Restaurant Dashboard | OWNER, MANAGER | Operate business, staff, menu, tables, reports | Desktop-first, tablet supported | Sidebar + contextual header |
| POS | CASHIER, MANAGER; other permitted roles per matrix | Fast order capture, QR acceptance, payment | Tablet/desktop touch-friendly | Task-focused work surface |
| Kitchen Display (KDS) | KITCHEN_STAFF; authorized manager/owner | See accepted orders, prepare, mark ready | Large display/tablet | Kanban/card board, minimal chrome |
| Customer QR Ordering | Anonymous CUSTOMER | Browse, configure items, submit, track | Mobile-first | Minimal header + sticky cart |
| Platform Admin | SUPER_ADMIN | Tenant list and suspension | Desktop-first | Separate admin navigation |

**SRS role caveats:** OWNER has all branches; MANAGER works within assigned branches unless granted all; CASHIER and KITCHEN_STAFF actions are constrained by assigned branches. SUPER_ADMIN is **not** automatically entitled to tenant operational data. Customers need no account in MVP. Refer to SRS §2.5 permission matrix for the exact allowed actions.

## 4. Global information architecture

```text
SERVEFLOW
├── Public / Identity (M1 + invitation flows M2)
│   ├── Business Registration [M1]
│   ├── Login [M1]
│   ├── Tenant Selection / Switcher [M1]
│   ├── Invitation Acceptance [M2]
│   └── Password Reset [M2 / identity scope; verify issue allocation]
├── Restaurant Workspace (role- and branch-aware)
│   ├── Overview / Dashboard Shell [M1 shell; M7 data-rich overview]
│   ├── Restaurants & Branches [M1 list/create; additional config M2]
│   ├── Menu [M2]
│   │   ├── Categories
│   │   ├── Items
│   │   ├── Modifiers
│   │   └── Branch Prices & Availability
│   ├── Staff [M2]
│   │   ├── Members
│   │   ├── Invitations
│   │   └── Role & Branch Assignment
│   ├── Tables & QR [M3]
│   ├── Orders / History [M4]
│   ├── Payments / Refunds [M6]
│   ├── Reports [M7]
│   ├── Audit Log [M7; OWNER]
│   └── Settings [M2 tenant/branch]
├── POS workspace [M4; M5 live orders; M6 payments]
├── Kitchen workspace [M5]
├── Public QR menu / cart / order tracking [M3–M4]
└── Platform Admin workspace [M7]
```

**Navigation rules:**
- Tenant switcher appears for eligible signed-in users with multiple tenant memberships, from `GET /me` (FR-070).
- Branch selector appears only when branch context is meaningful. Never silently carry a branch selection into a different tenant.
- Hide or disable unauthorized actions for usability; always enforce permissions on the backend.
- On unavailable/deactivated tenant or branch, present a clear access state and safe navigation, rather than an empty dashboard.
- Leave unshipped modules out of production navigation or clearly mark as unavailable; no dead-end active links.
- Separate the public ordering experience from staff authentication; no staff navigation on QR pages.

## 5. Screen inventory and milestone mapping

Screen identifiers are planning IDs. UI presentation can be a route, tab, drawer or modal. **Do not interpret each row as a mandatory separate route.**

| ID | Screen/flow | Milestone | Primary roles | Key notes |
|---|---|---|---|---|
| AUTH-01 | Login | M1 | Staff / owner | Inline validation, 401, session restoration |
| AUTH-02 | Business registration | M1 | New owner | Creates user + tenant + OWNER membership + restaurant + branch (UC-01) |
| AUTH-03 | Tenant selection/switch | M1 | Multi-tenant users | Membership-aware; reset stale branch state |
| AUTH-04 | Expired session / auth recovery | M1 | Authenticated | Silent refresh on 401, safe retry or re-login |
| DASH-01 | Restaurant dashboard shell | M1 | OWNER, MANAGER, authorized staff routes | Shared layout, permitted nav, tenant/branch context |
| BR-01 | Branch list | M1 | OWNER | Tenant scoped; permission and empty states |
| BR-02 | Create branch | M1 | OWNER | Validate and confirm creation |
| MENU-01 | Categories management | M2 | OWNER, MANAGER | CRUD |
| MENU-02 | Items list/search/filter | M2 | OWNER, MANAGER | Availability visibility |
| MENU-03 | Create/edit item | M2 | OWNER, MANAGER | Images, category, item fields |
| MENU-04 | Modifier groups/options/assignment | M2 | OWNER, MANAGER | Required/optional choice constraints |
| MENU-05 | Branch pricing/availability | M2 | OWNER, MANAGER | Scoped override, sold-out toggle |
| STAFF-01 | Staff directory | M2 | OWNER, MANAGER within authority | Branch filters, membership status |
| STAFF-02 | Invite/resend/revoke invitation | M2 | OWNER, authorized MANAGER | BR-036 invitation lifecycle |
| STAFF-03 | Invitation acceptance | M2 | Invited user | Invalid/expired/revoked states |
| STAFF-04 | Membership role/branch assignment | M2 | OWNER, authorized MANAGER | Strict permission boundaries |
| SET-01 | Tenant settings | M2 | OWNER | Currency and identity; per SRS |
| SET-02 | Branch operational settings | M2 | OWNER, assigned MANAGER | Tax, service charge and QR configuration |
| TABLE-01 | Table list/create/edit/deactivate | M3 | OWNER, MANAGER | Table identifiers and lifecycle |
| TABLE-02 | QR view/download/print/regenerate | M3 | OWNER, MANAGER | Regeneration invalidates old token |
| QR-01 | Public QR menu | M3 | CUSTOMER | Token-based branch/table resolution |
| POS-01 | Product catalog + order cart | M4 | CASHIER and authorized roles | Fast single-screen order capture |
| POS-02 | Modifier/quantity selection | M4 | CASHIER and authorized roles | Validate required groups and item availability |
| POS-03 | QR incoming order review | M4 | CASHIER, MANAGER, OWNER | Accept/reject and reason as required |
| ORD-01 | Active orders | M4 | Permitted branch staff | Status, order number, filters |
| ORD-02 | History/details/transitions/cancel | M4 | Permitted branch staff | Transition permissions, 409 conflict handling |
| QR-02 | Customer cart / order submission | M4 | CUSTOMER | Anonymous; prevent duplicate submits |
| QR-03 | Public order status | M4 | CUSTOMER | Poll via public token at 10–15 s (ADR-05) |
| KDS-01 | Kitchen board | M5 | KITCHEN_STAFF and authorized roles | Accepted → preparing → ready, single-tap actions |
| KDS-02 | Kitchen ticket print | M5 | KITCHEN_STAFF | Printable format |
| POS-04 | Live POS order monitor | M5 | Authorized branch staff | Reconnect/refetch, connection indicator |
| PAY-01 | Take/record payment | M6 | CASHIER and authorized roles | Cash, terminal card record, split payment |
| PAY-02 | Payment summary/history | M6 | Authorized branch staff | Separate order/payment statuses |
| PAY-03 | Refund/void review and confirmation | M6 | OWNER, MANAGER | Limits, reason, concurrent conflict |
| REP-01 | Metrics overview | M7 | OWNER, MANAGER | Branch and business-date filters |
| REP-02 | Sales/order/payment/top-items reports | M7 | OWNER, MANAGER | Export CSV, filtered data |
| AUD-01 | Audit log viewer | M7 | OWNER | Read-only and filtered |
| PLAT-01 | Tenant administration list/details/status | M7 | SUPER_ADMIN | Suspend/reactivate; no implicit operational data |

### M1 retrospective checklist — mandatory before visual refactoring

The team says M1 has been completed. **Validate rather than recreate:**

| Item | Inspect in existing app | Design-system alignment target |
|---|---|---|
| Login | Working authentication and error handling | Reusable fields, button, alert, loading state |
| Registration | Business + restaurant + branch onboarding workflow | Logical form grouping and inline errors |
| Tenant switching | Multiple memberships from `/me` | Clear active tenant and safe switch handling |
| Dashboard shell | Auth guards, responsive nav | Shared sidebar, topbar, breadcrumbs, account menu |
| Branch management | List/create APIs and UX | Tables, empty state, create dialog/page |
| Session behavior | Silent token refresh and logout | Non-disruptive loading, re-login fallback |
| Authorization | Forbidden and wrong-tenant scenarios | 403 screen, no cross-tenant leakage |
| Errors | Problem Details and field errors | Consistent form-level + field-level feedback |

**M1 UI exit rule:** behavior verified against implementation, no regressions, common tokens/components adopted, and core screens usable at desktop/tablet/mobile widths. M1 tests stay green. Record any gaps as new issues, not hidden assumptions.

## 6. High-priority user journeys

### Journey A — New owner onboarding (M1, UC-01)

`Register → submit owner/business/restaurant/branch details → transactional registration → authenticated access (as implemented) → workspace → branch list`. Design must follow actual API/redirect response; do not assume auto-login if not implemented.

### Journey B — Multi-tenant staff login (M1)

`Login → GET /me → 1 membership: enter workspace / several: choose tenant → select authorized branch if needed → appropriate workspace`. Handle suspended tenant, no active memberships and expired session.

### Journey C — Menu and staff setup (M2)

`Owner creates categories/items/modifiers + branch prices → owner/manager invites staff → invitee accepts → assigned role/branch limits navigation`. Branch availability must be distinguishable from deleting an item.

### Journey D — QR discovery to order (M3–M4, UC-04)

`Scan table QR → resolve token → browse branch menu → choose modifiers/quantity → cart → submit → token-based tracking`. Invalid/expired QR, unavailable item, modified price, network failure and duplicate taps require designed recovery paths.

### Journey E — In-store order (M4–M6)

`Cashier enters POS → chooses items/modifiers → reviews backend price → creates order → accepted → kitchen prepares → ready → completed → records payment`. Order status and payment status may differ (BR-012).

### Journey F — Kitchen (M5, UC-06)

`Authorized staff enters KDS → sees accepted tickets → one tap PREPARING → one tap READY → re-fetch after events/reconnect`. Kitchen must never show another branch's orders.

### Journey G — Refund (M6, UC-08)

`Manager/owner opens payment → views refundable balance → confirms refund/void with reason → backend validates and locks → shows new totals`. Handle 409/422 and concurrent edits without misleading success.

### Journey H — Tenant suspension (M7, UC-11)

`SUPER_ADMIN filters tenant list → opens tenant → confirms status change → status reflects result`. Never grant tenant operational data access merely due to platform role.

## 7. Visual direction — proposed, not sourced from SRS

Design concept: **calm, efficient, modern operations SaaS**. Prioritize information hierarchy, speed of repeated actions, and legibility over decorative UI.

| Token | Proposed value | Usage |
|---|---|---|
| `--brand-600` | `#059669` | Primary CTA and focus accents (verify contrast) |
| `--text-900` | `#0F172A` | Main text |
| `--surface` | `#FFFFFF` | Cards, panels |
| `--canvas` | `#F8FAFC` | App backgrounds |
| `--border` | `#E2E8F0` | Dividers |
| Typography | Inter (fallback system-ui) | Interface text |
| Border radius | 8–12px | Controls and cards |
| Spacing | 4px base scale | Consistent density |
| Icons | Lucide | Consistent visual vocabulary |
| Component base | shadcn/ui approach, if compatible with existing repo | Accessible primitives; avoid unnecessary replacement |

Color roles must use semantic variables (`success`, `warning`, `danger`, `info`, `neutral`) with textual labels/icons, not color alone. Validate WCAG contrast in Figma. Support visible keyboard focus, appropriate touch targets and reduced motion preferences. These proposals must be checked against any branding already implemented in M1.

## 8. Global layout contracts

### 8.1 Restaurant shell

- Collapsible desktop sidebar; mobile drawer.
- Topbar: current tenant, selected branch when applicable, user/account actions.
- Page header: title, optional breadcrumb, primary action aligned consistently.
- Main content: responsive max-width, standard filter/table/card composition.
- Content access must match backend permissions and tenant/branch scope.

### 8.2 POS

- Tablet/desktop-first two-pane layout: menu catalog/search/categories and visible order/cart summary.
- Single primary work surface for typical order creation (NFR-020).
- Modifiers in drawer/dialog; keyboard/touch shortcuts where useful.
- Clear order creation feedback; dedupe double taps; idempotency key supported by API.
- Connection status included once real-time flows are added in M5; degraded/reconnect state.

### 8.3 Kitchen display

- Large cards and readable modifiers, quantities, elapsed time, table/takeaway identifier.
- One-tap status changes; obvious pending/error/retry and optimistic-lock conflict treatment.
- Visible socket status, sound-alert preference/control, REST refresh after events and reconnect.
- Print layout for kitchen tickets; no browser-only screenshot workflow.

### 8.4 Customer QR mobile interface

- Fast loading, image-optional menu cards, category browsing, bottom cart CTA.
- Modifier validation and complete price/charges preview as computed by backend.
- Order submission feedback, recovery from unstable connections and public-token tracking.
- No account creation required; public endpoints use QR token.

### 8.5 Platform administration

- Visually distinct platform context; searchable tenant list, status badge, details and confirmation dialogs.
- Strict separation from restaurant workspace.

## 9. Reusable components backlog

| Priority | Component families | Starting milestone |
|---|---|---|
| P0 | Button, Input, Label, Textarea, Select, FormField, validation message, Spinner, Alert | M1 audit |
| P0 | AppShell, Sidebar, Topbar, TenantSwitcher, BranchSelector, Breadcrumb, RouteGuard | M1 audit |
| P0 | Dialog, ConfirmDialog, Toast, Badge, EmptyState, ErrorState, Skeleton | M1 audit / M2 |
| P1 | DataTable, pagination, search, filter bar, status chips, tabs, drawer, image uploader | M2 |
| P1 | ItemCard, category tabs, modifier selector, availability toggle | M2–M3 |
| P1 | QR preview, printable sheet, copy/download action | M3 |
| P1 | POS item grid, cart, order totals, modifier drawer, status stepper | M4 |
| P1 | Kitchen ticket card, realtime status pill, alert controls | M5 |
| P1 | Payment dialog, refund confirmation, amount breakdown | M6 |
| P2 | KPI card, date-range filters, report table, export control | M7 |

**Component contract:** Specify name, props, variants, responsive behavior, keyboard behavior, loading/disabled/error/empty states, accessibility labels, design tokens and at least one realistic screen example before implementing.

## 10. Screen specification template

Use this structure for each detailed screen specification in subsequent documents:

```md
### [SCREEN-ID] Screen name
- Milestone / owner:
- SRS references and permitted roles:
- Entry points / navigation:
- Primary user goal:
- Fields, displayed data and actions:
- Related backend API / request-response contracts:
- Tenant and branch scope:
- States: initial, loading, empty, success, validation, 401, 403, 404, 409, 422, 429, network error:
- Confirmation and destructive-action rules:
- Desktop / tablet / mobile behavior:
- Components to reuse / new components:
- Accessibility and keyboard interaction:
- Analytics (only if specifically approved):
- Acceptance tests and edge cases:
- Figma frame link / approved version:
```

## 11. UX technical rules grounded in SRS

1. Tenant-scoped APIs use `/api/v1/tenants/{tenantId}/...`; never read tenant ID solely from unsanitized client state (ADR-02).
2. Access JWT is short-lived; refresh token is an HttpOnly cookie, rotated (ADR-03). Do not design a token paste UI or store refresh token in local storage.
3. APIs respond with RFC 9457 Problem Details including `code` and field validation errors (ADR-13). Design mapping for field and page-level errors.
4. List APIs are paginated. Do not present infinite lists as if there is no paging or filtering (SRS §5.2).
5. Mutating order/payment submissions use `Idempotency-Key`; disable repeated submits and show retry/resolution states (ADR-09).
6. Order transitions may return HTTP 409 for stale versions. Re-fetch and prompt the user to retry rather than overwrite (ADR-10).
7. Staff WebSocket updates arrive only after commit; events are signals to re-fetch the authoritative resource via REST (ADR-04).
8. Customer public tracking **polls every 10–15 seconds**, not anonymous WebSocket subscriptions (ADR-05).
9. Money is shown using the tenant's currency with correctly rounded server totals; never compute final price authoritatively on client (ADR-06, BR-026).
10. Dates shown in branch context should use the appropriate timezone/business date; reports group by business date (ADR-07).
11. Deactivation of business records is generally soft, not destructive deletion (ADR-12).
12. Image upload workflow uses object storage/presigned URLs, not base64 blobs stored in DB (ADR-11).
13. OWNER/MANAGER/CASHIER/KITCHEN_STAFF actions follow SRS §2.5; interface must reflect branch restrictions.
14. State changes, sold-out items and invalid QR tokens need meaningful user-facing explanations.

## 12. Milestone-by-milestone UI delivery strategy

| Milestone | Design delivery | Code delivery | Exit / review gate |
|---|---|---|---|
| **M1 — Already implemented** | Audit auth + shell + branch screens; establish tokens and app components | Targeted refactors only, preserve working APIs | M1 behavioral checks and no regressions; roles/tenant states confirmed |
| **M2** | Detailed Figma frames and screen specs for menu, staff, invitation, tenant/branch settings | A owns menu end-to-end; B owns staff/settings end-to-end | Successful CRUD and invitation lifecycle with error/permission states |
| **M3** | Tables/QR manager and public mobile menu designs | B owns tables/QR/public menu | Generated QR flow works, invalid token and print states designed/tested |
| **Before M4** | Wireframe POS, KDS, QR cart (explicit roadmap instruction) | No code implied by wireframing alone | Shared interaction design approved |
| **M4** | POS/cart/orders/tracking high-fidelity specs | A ordering with B UI support | POS + QR orders, transition/conflict/modifier states tested |
| **M5** | Kitchen board/ticket/live connection design | B kitchen + WebSocket | One-tap actions, reconnect/refetch, authorization verified |
| **M6** | Payment/refund flows and totals presentation | A payments | Split payments, permission, conflict/refund limit states verified |
| **M7** | Dashboard reports, audit and platform admin flows | A reports, B audit/admin | Branch visibility, CSV, tenant suspension flows verified |
| **M8** | UX QA checklist, responsive/accessibility audit | Both hardening, pilot | SRS §10 acceptance flows, browser/device tests, pilot feedback |

### Immediate 2-developer execution plan (next sprint)

**Shared kickoff (both):**
1. Open existing M1 app and capture the actual screens and routes; run M1 tests.
2. Compare the M1 UI against `AUTH-01..04`, `DASH-01`, `BR-01..02`; create gap tickets.
3. Agree on navigation, typography, tokens and components; avoid replacing an existing good component library.
4. Approve M2 user flows and API contracts before parallel implementation.

**Developer A — Menu stream:** categories → items → modifiers → branch price/availability. Prepare API contracts, Figma frames, error states, tests, then code UI + API.

**Developer B — Staff/settings stream:** invitations lifecycle → staff list → roles/branch assignment → tenant/branch settings. Prepare API contracts, Figma frames, error states, tests, then code UI + API.

**Review rule:** each PR references SRS IDs + issue, includes screen captures of key states, tests permissions across branch/tenant boundaries, passes CI, reviewed by other developer.

## 13. Figma project organization

```text
Serveflow / Figma
├── 00 Foundations (colors, type, spacing, grid, icons)
├── 01 Components (variants and states)
├── 02 M1 Existing UI Alignment (auth, tenant, shell, branch)
├── 03 M2 Menu & Staff (design-ready)
├── 04 M3 Tables & Public Menu
├── 05 M4 POS & Customer Ordering
├── 06 M5 Kitchen
├── 07 M6 Payments
├── 08 M7 Reports & Platform Admin
├── 09 Responsive & Accessibility
└── 10 Prototypes & Developer Handoff
```

Every relevant screen frame must include: screen ID, milestone, role, selected tenant/branch context, state, viewport, UX notes and SRS/issue link. Use component instances, Auto Layout and shared variables. Do **not** generate a working frontend inside Figma unless explicitly requested; Figma is a design/reference deliverable.

## 14. Handoff rules for coding agents

- Read SRS, roadmap, this plan and relevant per-screen spec before editing code.
- Inspect current code first; reuse existing M1 routes, auth flow, APIs and components.
- Do not change authorization rules or business logic to match an attractive mockup.
- Implement one issue at a time. Frontend and backend contracts must agree before page wiring.
- Respect Next.js 16 App Router, React 19, TypeScript and Tailwind CSS 4 from SRS; do not invent a second front-end framework.
- Keep client/server boundaries intentional; do not expose secrets or tokens in client bundles.
- Map API Problem Details to actionable error UI, include loading/empty/permission/conflict states.
- Implement responsive layout and keyboard basics; add tests as appropriate.
- Leave future-milestone navigation disabled/hidden rather than shipping fake functioning controls.
- Deliver screenshots or brief screen recordings at standard widths as PR evidence.

## 15. Design QA checklist

- [ ] User can identify current tenant and branch on every applicable screen.
- [ ] Roles see only the actions authorized in SRS §2.5.
- [ ] M1 login, registration, switch and branch create flows still work.
- [ ] All forms indicate required fields and show field-specific validation.
- [ ] Loading, empty, success, error, expired-session and offline/retry states are present.
- [ ] The app remains usable on narrow mobile, tablet and desktop widths.
- [ ] Focus, labels, semantic controls and contrast are checked.
- [ ] Every destructive action clearly identifies scope and asks for confirmation where required.
- [ ] Orders/payments cannot double-submit on accidental retry.
- [ ] Kitchen/POS live updates show connection state; recovering clients refetch data.
- [ ] Public QR pages are fast and do not force authentication.
- [ ] No design implies post-MVP features are already implemented.
- [ ] Figma frames and GitHub issues link back to exact SRS requirements.

## 16. Risks and open decisions

| Question | Current treatment | Decision owner |
|---|---|---|
| Do current M1 components/styles already exist? | **Unknown until repository inspection**; audit before replacing | Both developers |
| What are actual frontend route paths? | **Not established by docs.zip**; inventory in current Next.js app | Both developers |
| Brand assets and approved visual identity? | Proposed emerald/slate theme; not yet approved | Product team |
| Which staff pages are separate routes vs dialogs? | Determine in M2 wireframes based on task frequency | Designer + developers |
| When is password reset shipped? | SRS identity requirement; confirm exact issue assignment | Product owner |
| Should certain workspace navigation be available to staff? | Follow SRS permission matrix; role-specific landing destinations need validation | Both developers |
| Localization and multi-language menus? | Later scope per SRS §9.2; English baseline for MVP unless requirements change | Product owner |
| Tax/service-charge default values? | Open business decision; UI must not hard-code policy | Product owner |
| Hosting, production UI domain, email vendor? | External choices; defer until relevant implementation | Product owner |

## 17. Next documents in sequence

1. `02_INFORMATION_ARCHITECTURE.md` — definitive nav trees, role/branch-aware route map, screen/route matrix.
2. `03_USER_ROLES_AND_FLOWS.md` — happy paths and edge cases for each actor with transitions.
3. `04_DESIGN_SYSTEM.md` — design variables, primitives, typography, responsiveness, accessible variants.
4. `05_COMPONENT_SPECIFICATION.md` — reusable component API and state matrix.
5. `06_DASHBOARD_LAYOUTS.md` — layout and navigation standards across staff workspaces.
6. `07_SCREEN_INVENTORY.md` — exhaustive IDs, permissions, forms, API dependencies and acceptance tests.
7. `08_M2_MENU_AND_STAFF_UI.md` — first implementation-ready milestone screen specifications and Figma handoff.
8. M3–M7 milestone-specific UI documents.
9. `14_FRONTEND_IMPLEMENTATION_GUIDE.md` — conventions, component placement, PR acceptance checklist.

---

## 18. සිංහලෙන් — දැන් ප්‍රායෝගිකව කරන්න ඕනේ දේ

**M1 අවසන් නිසා ඒක නැවත හදන්න එපා.** Login, register, tenant switching, branch creation සහ dashboard shell එක browser එකෙන් test කරලා, ඒවාට අදාළ screenshots, routes සහ reusable components ලැයිස්තුගත කරන්න. මේ document එකේ `M1 retrospective checklist` එක පුරවන්න.

ඊළඟට දෙන්නාම **එකම design system** (colors, typography, spacing, buttons, forms, tables, dialogs, feedback states) approve කරන්න. Figma වල M1 frames දාන්නේ existing UI එක document/refine කරන්නයි; අලුත් backend features invent කරන්න නෙවෙයි.

ඉන්පසු **M2 detailed UI එක පළමුව design කරන්න**: Developer A සඳහා Menu/Categories/Modifiers/Branch Pricing; Developer B සඳහා Staff/Invitations/Assignments/Settings. Screens design වෙද්දීම role permissions, backend API contracts, error states සහ responsive behavior තීරණය කරන්න. ඒ දෙක parallel implement කරලා PR review හරහා integrate කරන්න.

**සම්පූර්ණ product එකේ map එක දැන් plan කරනවා. සම්පූර්ණ product එකේ frontend එක දැන් build කරන්නේ නැහැ.** M3 onwards detailed design පසුව milestone අනුව finalize කරනවා. M4 පටන් ගන්න කලින් POS, Kitchen සහ QR Cart wireframes අනිවාර්යයෙන් සකස් කරන්න.
