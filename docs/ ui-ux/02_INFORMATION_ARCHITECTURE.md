# Serveflow — Information Architecture

**Document ID:** SF-UX-02  
**Version:** 1.0 — proposed design baseline  
**Status:** For team and Figma approval; not an assertion of existing implementation  
**Coverage:** M1–M8 (including completed-by-team M1)  
**Companion:** [`01_UI_UX_MASTER_PLAN.md`](./01_UI_UX_MASTER_PLAN.md)  
**Authoritative sources:** `docs/srs/Serveflow_SRS.md` (v1.3), especially §§2.4–2.5, 3, 5.1–5.3 and 9; `docs/ROADMAP.md`  
**Audience:** Developers A/B, Figma agent, frontend coding agent, QA

> **Scope labels.** **[SRS]** = requirement explicitly grounded in project documentation; **[PROPOSED]** = UX organization, frontend path, label, or component arrangement requiring team approval; **[EXISTING—VERIFY]** = expected from M1 milestone, but exact code/routes have not been inspected. Do not replace working M1 routes merely to match example paths.

---

## 1. Purpose and non-negotiable architecture

This document specifies **where users go**, **what they can see and do**, **how they change tenant/branch context**, and **how individual screens connect**. It is the navigation/route-design contract for Figma and implementation; detailed components and per-screen wireframes belong in later UX documents.

**Product hierarchy [SRS]:** `Platform → Tenant (business account) → Restaurant (brand) → Branch (operating location)`. One user may hold memberships in multiple tenants and different roles in each; a tenant may have multiple restaurants/branches. **Tenant ≠ Restaurant ≠ Branch.** Customer public QR ordering is anonymous. The platform administrator is separate from tenant management.

**Required interface families [SRS §5.1]:** (1) Platform Admin, (2) Restaurant Dashboard, (3) POS, (4) Kitchen Display, (5) Customer Ordering. Authentication/onboarding is a shared entry flow, not a sixth operational workspace.

**Guiding decisions [PROPOSED]:**

1. Navigation is a **role-aware projection of permitted capabilities**, not the authorization system. Backend enforcement per SRS §2.5 is mandatory.
2. All staff business views visibly show **active tenant** and **active branch when applicable**. Restaurant context is explicit on restaurant-owned menu screens.
3. The customer QR interface has **no tenant dashboard chrome**, no staff account requirement and no exposed internal identifiers.
4. Use separate layout shells for Management, POS, KDS, Public QR and Platform Admin; reuse design tokens and feedback patterns.
5. **Plan all milestones now; ship only the milestone in progress.** Hide unreleased sections rather than showing dead links.
6. Reconcile the proposed routes with the **actual M1 Next.js App Router paths before implementing changes**.

## 2. Source and authority matrix

| Concern | Source of truth | Consequence for IA |
|---|---|---|
| User roles and permissions | SRS §2.4–2.5; FR-004–008 | Nav, controls and deep-link guards are permissions-aware; API enforces the rule |
| Tenant hierarchy/membership | SRS FR-009–019; FR-070–073; BR-001–004 | Tenant chooser, restaurant/branch selectors and scoped data |
| Staff invitation lifecycle | FR-074–075; BR-036 | Separate public invitation entry, staff management pages |
| MVP features | SRS §3 and §9.1 | Only milestone-supported sections become active |
| Backend endpoint organization | SRS §5.2; ADR-02 | API under `/api/v1/tenants/{tenantId}/...`; **not necessarily mirrored in browser URL** |
| Milestone boundaries and ownership | `ROADMAP.md` M1–M8 | UI design deliveries align with the feature streams |
| Exact current frontend URLs/components | Existing repository | **Unknown here**; capture in M1 route audit |
| Proposed URLs, nav labels, page grouping | This document | Implement only after team confirms compatibility with existing M1 |

## 3. IA map — whole product

```text
SERVEFLOW
│
├── Identity & Onboarding [M1 baseline; identity extensions as scheduled]
│   ├── Login [M1]
│   ├── Register business (owner + tenant + restaurant + branch) [M1]
│   ├── Select / switch tenant [M1]
│   ├── Session recovery / forced password change [FR-069/071; issue timing verify]
│   └── Accept staff invitation / staff credential reset [M2]
│
├── Restaurant Workspace — role/permission-aware
│   ├── Overview (shell M1; real metrics M7)
│   ├── Business structure [M1 branch list/create; M2 settings]
│   │   ├── Restaurants (FR-011; release placement verify)
│   │   └── Branches (M1 list/create; branch settings M2)
│   ├── Menu [M2]
│   │   ├── Categories
│   │   ├── Items / item editor
│   │   ├── Modifier groups / options
│   │   └── Branch pricing & availability
│   ├── People [M2]
│   │   ├── Staff / memberships / assignments
│   │   └── Invitations
│   ├── Tables & QR [M3]
│   ├── Orders [M4 list/details; M5 live monitor]
│   ├── Payments [M6; accessed primarily from orders]
│   ├── Reports [M7]
│   ├── Audit log [M7; owner only]
│   └── Settings [M2 tenant/branch; account settings as identity scope]
│
├── POS Workspace [M4 + M5 + M6]
│   ├── New POS order: catalog → cart → submit
│   ├── Incoming QR orders → accept/reject
│   ├── Active orders / history → completion/cancellation
│   └── Order payments → record/split/change [M6]
│
├── Kitchen Workspace [M5]
│   ├── Accepted/Preparing/Ready board
│   ├── Ticket details → status actions
│   └── Print ticket (should)
│
├── Anonymous QR Workspace [M3 browse; M4 transact]
│   ├── Resolve table QR token → menu
│   ├── Item configuration → cart
│   ├── Review → place order
│   └── Public order tracking via separate public order token
│
└── Platform Admin Workspace [M7]
    └── Tenant directory → tenant details → suspend/reactivate
```

**Not in MVP [SRS §9.2]:** online payment gateway, inventory, loyalty, reservations, visual floor plan and offline POS; do not add these as active navigation or fake interfaces. Restaurant creation/management is required by FR-011, but the roadmap explicitly schedules M1 *branch list/create*, not every restaurant management UI. Treat its exact screen and milestone as a planning decision, not as an already-delivered M1 page.

## 4. Context model and selectors

### 4.1 Four context levels

| Context | Definition | Examples | Who can choose it? |
|---|---|---|---|
| Platform | SaaS administration, distinct namespace | Tenant directory/status | SUPER_ADMIN with platform privileges |
| Tenant | Current company/business, membership-scoped | Staff, settings, reports | Authenticated user with active membership; OWNER all branches |
| Restaurant | Brand inside current tenant | Categories, items, modifier groups | Authorized menu managers; menu belongs to restaurant |
| Branch | Physical operating unit | Tables, POS, KDS, QR, pricing, payments | OWNER any branch; others only assigned branches |

**Backend path ≠ browser path.** SRS requires `/api/v1/tenants/{tenantId}/...` for tenant-scoped API calls. The proposed Next.js route patterns below use `[tenantId]` for clarity; changing browser paths is an IA choice, not an API requirement.

### 4.2 Tenant switching [M1; FR-070]

1. On login load `GET /me` and determine **active** memberships.
2. One permitted tenant → enter permitted landing workspace; multiple → selection or preserved valid choice.
3. Switching tenant **invalidates prior restaurant and branch selection**, tenant-scoped query cache, breadcrumbs and open editor state. Resolve only identifiers belonging to the new tenant.
4. Re-check role, assignment, tenant status and available branches; navigate to a valid landing page.
5. Never request a tenant's data until membership/access is checked by the backend.
6. Suspended tenant / inactive membership / no active membership → informative access state; do not show stale business data.

**Switching illustration [PROPOSED]:** `Tenant A / Branch A1 → Tenant B / [choose allowed branch]`; never silently keep Branch A1 selected.

### 4.3 Branch switching [M1 shell; evolves through M2–M7]

- **OWNER:** select any authorized branch, or use **All permitted branches** only in screens whose SRS semantics explicitly support aggregation (for example owner reports). Do **not** put `All branches` into POS/KDS or a single-branch order form.
- **MANAGER:** select assigned branches or all if membership explicitly grants all; not all tenant branches by default.
- **CASHIER/KITCHEN_STAFF:** selection is restricted to assigned branches; when only one branch, use a fixed label rather than a redundant selector.
- **Menu editor:** select restaurant explicitly, because categories/items belong to restaurant; branch switch applies to per-branch overrides and availability.
- **Missing/disabled branch:** show a targeted restricted/branch-unavailable state and guide back to an available branch.
- URL/context persistence and defaults are **implementation decisions** to verify against M1; do not leak a cached branch ID across tenants.

### 4.4 Context header contract [PROPOSED]

`[Workspace identity] · [Tenant switcher/label] · [Restaurant selector if relevant] · [Branch selector/label if relevant] · [User menu]`

No global branch dropdown on anonymous customer pages or Platform Admin pages. On POS and KDS, branch name is always visibly fixed/selected before transactions.

## 5. Role-based navigation and landing destinations

**Permission rules below follow SRS §2.5.** Exact landing pages and labels are proposed; the SRS does not mandate them.

| Actor | Initial destination [PROPOSED] | Visible navigation/capabilities | Must not expose |
|---|---|---|---|
| SUPER_ADMIN | Platform tenant directory (M7) | Platform tenant search/details, suspend/reactivate | Tenant orders, payments and menus unless separately an authorized tenant member |
| OWNER | Management Overview (M1 shell) | Branches, menu, staff, tables, orders/POS, kitchen actions, payments, reports, settings, audit (when released) | Other tenants' data |
| MANAGER | Management Overview / Orders (when released) | Assigned branch menu, staff within scope, tables, POS/QR acceptance, kitchen actions, payments, reports, branch settings | Tenant settings, audit log, managing OWNER/MANAGER |
| CASHIER | POS workspace (M4; interim valid M1 landing required) | POS, accept/reject QR, orders, complete, payment record, sold-out toggle for assigned branches | Staff roles, branch setup, discounts, refunds, reports, tenant settings |
| KITCHEN_STAFF | Kitchen board (M5; interim valid M1 landing required) | KDS, tickets, preparing/ready, sold-out toggle for assigned branches | POS order creation, payments, reports, tenant settings |
| CUSTOMER | QR menu via valid token | Menu (M3), cart/order/tracking (M4) | Authentication-required employee workspaces |

**Role-specific caution:** The permission matrix allows OWNER/MANAGER to move kitchen order states, even if the predominant KDS user is KITCHEN_STAFF. It also allows CASHIER and KITCHEN_STAFF to toggle branch item availability; provide a narrowly scoped **availability quick action** in an appropriate operational UI rather than granting the full menu-management area. A MANAGER can invite/manage CASHIER and KITCHEN_STAFF only within authorized branches.

### 5.1 Capability-to-interface matrix

| Module/action | OWNER | MANAGER | CASHIER | KITCHEN_STAFF | SUPER_ADMIN |
|---|---|---|---|---|---|
| Tenant settings | Edit | — | — | — | — |
| Restaurant/branch create or edit | Edit | — | — | — | — |
| Branch operational settings | Edit | Assigned branches | — | — | — |
| Menu categories/items/modifiers | Edit | Edit | — | — | — |
| Branch item price/availability | All branches | Assigned branches | Availability toggle only | Availability toggle only | — |
| Invitations/staff | All eligible roles | Cashier/kitchen staff within branch | — | — | — |
| Dining tables and QR | All | Assigned branches | — | — | — |
| POS and QR accept/reject | All | Assigned branches | Assigned branches | — | — |
| Kitchen transitions | All | Assigned branches | — | Assigned branches | — |
| Order completion, payments recorded | All | Assigned branches | Assigned branches | — | — |
| Discount / refund / void | All | Assigned branches | — | — | — |
| Cancel order | All | Assigned branches | Assigned branches, BR-022 limits | — | — |
| Reports | Tenant-wide and branches | Assigned branches | — | — | — |
| Audit viewer (should) | Yes | — | — | — | — |
| Platform tenant management | — | — | — | — | Yes |

> UI affordance does not grant access: direct-link navigation and every API mutation must be guarded server-side. A 404 for another tenant's resource avoids revealing existence (FR-007). For KITCHEN_STAFF, an order-view permission means the **kitchen view**, not full payment/order details.

## 6. Navigation systems and their behavior

### 6.1 Management desktop/tablet shell [PROPOSED]

```text
┌───────────────────────────────────────────────────────────────────────┐
│ Serveflow / Tenant ▾ / Restaurant ▾ / Branch ▾     Help?  Account ▾ │
├────────────────┬──────────────────────────────────────────────────────┤
│ Overview       │ Breadcrumb / Page title           Primary action   │
│ Business       │                                                      │
│ Menu           │ Search / filters / tabs                               │
│ Staff          │                                                      │
│ Tables & QR    │ Main content (table / cards / detail / form)         │
│ Orders         │                                                      │
│ Reports        │ Empty / error / loading / permission states           │
│ Settings       │                                                      │
│ [POS] [KDS]    │                                                      │
└────────────────┴──────────────────────────────────────────────────────┘
```

- Collapse/expand sidebar on desktop; navigation drawer on mobile. Show only shipped, permitted links.
- **Switch Workspace** actions (POS/KDS) go to separate shells; no nested POS inside a complex management sidebar.
- Primary actions stay in page header; row actions use context menus when appropriate; destructive operations require explicit confirmation.
- Sidebar groups are **proposed**, not mandatory individual routes; unavailable groups are hidden until delivered.

### 6.2 POS shell [PROPOSED; M4–M6]

Persistent branch and cashier identity → catalog/search/categories → cart/price review → submit. Secondary views: incoming QR orders, active orders, history, payment drawer. Fast touch targets; avoid many navigation levels. M5 adds connection state and resync; M6 adds record/split payment without hiding order status.

### 6.3 Kitchen shell [PROPOSED; M5]

Persistent branch → status columns/cards (`ACCEPTED`, `PREPARING`, `READY`) → details → one-tap allowed transition. Visible connection state, sound-alert control and printable ticket. **No financial information** in kitchen ticket by default unless SRS and implementation explicitly require it.

### 6.4 Public QR shell [PROPOSED; M3–M4]

Branch name/table context → menu browse/filter → item configuration → sticky cart CTA → review/submit → confirmation → tracking. No login, no tenant/branch selector. Distinguish invalid/rotated QR token, disabled QR ordering, suspended tenant, sold-out item and rate-limit responses.

### 6.5 Platform Admin shell [PROPOSED; M7]

Clearly labeled **Platform Administration** → tenant directory → tenant details/status → suspend/reactivate confirmation; do not imply general tenant impersonation.

## 7. Proposed frontend route map — not an existing-code inventory

The following are **candidate Next.js App Router URL patterns**; the precise current M1 paths are unknown. Square brackets are dynamic URL segments. Choose one convention, approve it, and use it consistently. These are *frontend* routes, **not** the REST API routes.

| Route [PROPOSED] | Screen ID / purpose | Milestone | Shell | Access |
|---|---|---|---|---|
| `/login` | AUTH-01 login | M1 | Auth | Guest |
| `/register` | AUTH-02 business registration | M1 | Auth | Guest |
| `/select-tenant` | AUTH-03 tenant selection | M1 | Auth | Signed in, multi-tenant |
| `/session-expired` | AUTH-04 session-recovery state (may be inline) | M1 | Auth | Session-dependent |
| `/invite/[token]` | STAFF-03 invitation acceptance | M2 | Auth/public invitation | Token bearer, with auth as necessary |
| `/reset-password/[token]` | Staff credential reset flow (exact timing verify) | M2/identity | Auth | Token bearer |
| `/t/[tenantId]` | DASH-01 overview shell; M7 analytics | M1/M7 | Management | Authorized tenant member |
| `/t/[tenantId]/branches` | BR-01 branch list | M1 | Management | OWNER for branch management |
| `/t/[tenantId]/branches/new` | BR-02 create branch (may be dialog) | M1 | Management | OWNER |
| `/t/[tenantId]/restaurants` | Restaurant list/manage (FR-011; planning gap) | TBD | Management | OWNER |
| `/t/[tenantId]/restaurants/[restaurantId]/menu/categories` | MENU-01 categories | M2 | Management | OWNER/MANAGER |
| `/t/[tenantId]/restaurants/[restaurantId]/menu/items` | MENU-02 items | M2 | Management | OWNER/MANAGER |
| `/t/[tenantId]/restaurants/[restaurantId]/menu/items/new` | MENU-03 create item (may be drawer) | M2 | Management | OWNER/MANAGER |
| `/t/[tenantId]/restaurants/[restaurantId]/menu/items/[itemId]` | MENU-03 edit item | M2 | Management | OWNER/MANAGER |
| `/t/[tenantId]/restaurants/[restaurantId]/menu/modifiers` | MENU-04 modifiers | M2 | Management | OWNER/MANAGER |
| `/t/[tenantId]/branches/[branchId]/menu` | MENU-05 branch pricing/availability | M2 | Management | OWNER/assigned MANAGER; quick toggle for allowed staff via operational UI |
| `/t/[tenantId]/staff` | STAFF-01 staff directory | M2 | Management | OWNER/authorized MANAGER |
| `/t/[tenantId]/staff/invitations` | STAFF-02 invitations and invite dialog | M2 | Management | OWNER/authorized MANAGER |
| `/t/[tenantId]/staff/[membershipId]` | STAFF-04 assignments/details | M2 | Management | OWNER/authorized MANAGER |
| `/t/[tenantId]/settings` | SET-01 tenant settings | M2 | Management | OWNER |
| `/t/[tenantId]/branches/[branchId]/settings` | SET-02 branch settings | M2 | Management | OWNER/assigned MANAGER |
| `/t/[tenantId]/branches/[branchId]/tables` | TABLE-01 table list/CRUD | M3 | Management | OWNER/assigned MANAGER |
| `/t/[tenantId]/branches/[branchId]/tables/[tableId]/qr` | TABLE-02 QR print/regen (may be dialog) | M3 | Management | OWNER/assigned MANAGER |
| `/qr/[qrToken]` | QR-01 public menu | M3 | Public QR | Anonymous valid QR token |
| `/qr/[qrToken]/cart` | QR-02 cart/review | M4 | Public QR | Anonymous valid QR token |
| `/orders/track/[publicToken]` | QR-03 order tracking | M4 | Public QR | Anonymous public order token |
| `/t/[tenantId]/b/[branchId]/pos` | POS-01 new order/catalog/cart | M4 | POS | OWNER/MANAGER/CASHIER scoped |
| `/t/[tenantId]/b/[branchId]/pos/incoming` | POS-03 QR acceptance | M4 | POS | OWNER/MANAGER/CASHIER scoped |
| `/t/[tenantId]/b/[branchId]/orders` | ORD-01 active orders | M4 | POS or management (select one) | Authorized branch staff |
| `/t/[tenantId]/b/[branchId]/orders/[orderId]` | ORD-02 details/history | M4 | POS or management | Role-specific fields/actions |
| `/t/[tenantId]/b/[branchId]/pos/live` | POS-04 live status monitor (could merge into orders) | M5 | POS | Authorized branch staff |
| `/t/[tenantId]/b/[branchId]/kitchen` | KDS-01 board | M5 | KDS | KITCHEN_STAFF/MANAGER/OWNER scoped |
| `/t/[tenantId]/b/[branchId]/kitchen/[orderId]/print` | KDS-02 printable ticket | M5 | Print | Authorized kitchen role |
| `/t/[tenantId]/b/[branchId]/orders/[orderId]/payments` | PAY-01/02 payment history/record (could be drawer) | M6 | POS/Management | Authorized branch staff |
| `/t/[tenantId]/b/[branchId]/payments/[paymentId]/refund` | PAY-03 refund/void (could be confirm dialog) | M6 | POS/Management | OWNER/assigned MANAGER |
| `/t/[tenantId]/reports` | REP-01/02 summary and reports | M7 | Management | OWNER/MANAGER (branch-restricted) |
| `/t/[tenantId]/audit` | AUD-01 audit log | M7 | Management | OWNER |
| `/platform/tenants` | PLAT-01 tenant directory | M7 | Platform | SUPER_ADMIN |
| `/platform/tenants/[tenantId]` | PLAT-01 tenant detail/status | M7 | Platform | SUPER_ADMIN |

**Route-list decisions required:** Do not create every proposed URL as a separate page. Forms, item modifiers, QR previews and refund confirmation can be overlays; finalize in milestone wireframes. Use namespaced `/t/` and `/platform/` to avoid accidental layout mixing. Some users have both platform role and tenant memberships; choose the workspace explicitly rather than implicitly elevating privileges.

## 8. User journeys and entry/exit behavior

### 8.1 M1 — owner onboarding (UC-01)

```text
/register → validate owner + business + restaurant + branch
          → create transactional records via backend
          → login/continue per actual response contract
          → /select-tenant if needed
          → /t/[tenantId] → /t/[tenantId]/branches
```

**M1 preservation:** Registration response may or may not auto-login; inspect existing code and API contract. Keep functioning validation/error screens and route guards intact. A first login with no branch permission must not show an empty error-free workspace that implies access.

### 8.2 M1 — signed-in multi-tenant selection

`/login → /me → choose authorized tenant → resolve role and branch → permitted landing`. Switching tenant clears former context. Opening a bookmarked wrong-tenant deep link must return a safe unauthorized/not-found experience without showing data.

### 8.3 M2 — owner configures menu

`Tenant workspace → restaurant context → categories → item editor → modifiers → branch pricing/availability → verify branch-scoped public readiness`. Category/item changes are restaurant-level; branch overrides remain branch-level.

### 8.4 M2 — manager invites staff (UC-10)

`Staff → Invite → select permitted role + branch(es) → issue link → copy/share (email optional) → pending invitation list → accept/revoke/resend`. Link has single-use/72-hour semantics per FR-074/BR-036. Existing-account invitee authenticates then joins; new invitee sets password. Show invalid/expired/revoked/accepted states without leaking tenant details.

### 8.5 M3/M4 — anonymous QR journey (UC-04)

`Table QR → /qr/[qrToken] → active branch menu → item configuration → cart → server-validated submit → order number + tracking link → /orders/track/[publicToken]`. Tracking accesses **only this order** and polls as specified by ADR-05. Cart is browser-held until submission; handle QR regeneration, order submission retries and unavailability.

### 8.6 M4/M5/M6 — service journey (UC-03/05/06/07)

`POS create or QR receive → accept/reject incoming QR → accepted order visible in kitchen → preparing → ready → completed → record/split payment as applicable`. `COMPLETED` order and `PAID` payment are **different concepts**. Staff roles determine which status transitions and payments are offered. WebSocket events prompt REST refetch rather than being the sole source of truth.

### 8.7 M6 — refund/void (UC-08)

`Order details → payment history → choose successful payment → refundable balance → authorized confirmation + reason → server checks/locks → updated summary`. Display 409 conflict, 422 rule failure and updated totals accurately. Refunds belong to a payment, not an arbitrary order total.

### 8.8 M7 — reporting and platform administration

`Management → Reports → permitted branch/date filters → summary/export (should)` and separately `Platform Admin → Tenant directory → Tenant detail → confirm suspend/reactivate`. Platform staff cannot browse tenant operational orders by default.

## 9. Navigation states and edge-case routing

| Event/state | Display strategy [PROPOSED] | Navigation or security rule [SRS where noted] |
|---|---|---|
| Not logged in on protected route | Login + intended destination return where safe | Do not expose protected content |
| Access token expired | Silent refresh/hold or controlled retry | Rotate refresh token; if refresh fails, login (FR-069) |
| Inactive user/membership | Context-specific access denied | Block tenant access (FR-008) |
| Tenant suspended | Suspension notice; safe tenant switch | Tenant operations blocked (FR-096, BR-031) |
| Forbidden action within tenant | Clear `403` state, no destructive affordance | Backend is authority (FR-007) |
| Resource of another tenant | Generic not-found | `404`, avoid revealing existence (FR-007) |
| Branch not assigned | Safe branch chooser/error | Never auto-select inaccessible branch |
| No branches available | Explicit empty/access state | Only OWNER has branch creation capability |
| Loading / slow backend | Skeleton/progress and retry | No duplicate mutation on retry |
| API validation failure | Field messages and top-level summary | Problem Details with field errors (SRS §5.2) |
| Stale order version | Re-fetch latest then explain conflict | `409` transition conflict (ADR-10) |
| Sold-out item or changed price | Explain, refresh, ask reconfirmation | Server validates orders (BR-035) |
| Invalid/rotated QR token | Public invalid-code page | No accidental fallback to another table |
| QR ordering disabled | Public unavailability state | Don't show working order-submit action |
| Public rate limited | Rate-limit/retry state | `429` per public endpoints (NFR-029) |
| Socket disconnected | Connection badge and retry/refetch | POS/KDS show visible status (SRS §5.1) |
| First release of future feature | Nav entry omitted | No fake "live" feature |

## 10. Screen-to-layout/component ownership

| Shell | Persistent components | Common child patterns | Responsive priority |
|---|---|---|---|
| Auth | Logo, auth card, form feedback | Login, registration, invitation | Mobile and desktop |
| Management | Sidebar, context header, breadcrumbs, page header | Data tables, filters, forms, drawers, confirmation | Desktop-first, tablet, usable mobile |
| POS | Branch header, catalog/cart, order summary | Modifier selector, status queue, payment drawer | Touch-first tablet + desktop |
| KDS | Branch header, connectivity/status bar | Order cards, large action buttons, print view | Large screen + tablet |
| Public QR | Branch/table header, menu, sticky cart | Item customization, cart, submission, tracking | **Mobile-first** |
| Platform | Platform header, tenant directory filter | Tenant detail, status confirmation | Desktop-first |

**Shared primitives (all shells):** Button, Field, Select, Dialog, Toast, Alert, Badge, Skeleton, Empty/Error/Forbidden state, Confirm Action, responsive container, keyboard/focus patterns. Reuse existing M1 primitives where sound. See SF-UX-01 for proposed design tokens; exact component APIs are deferred to `05_COMPONENT_SPECIFICATION.md`.

## 11. Figma page and frame organization

```text
Serveflow — Figma
├── 00 Foundations
├── 01 Shared Components & States
├── 02 M1 — Existing UI Audit and Alignment
│   ├── AUTH-01 Login | Default / Error / Loading / Mobile
│   ├── AUTH-02 Register | Default / Validation / Success
│   ├── AUTH-03 Tenant Select | Single / Multi / Suspended
│   ├── DASH-01 Management Shell | Desktop / Tablet / Mobile
│   └── BR-01/02 Branches | List / Empty / Create / Denied
├── 03 M2 — Menu + Staff + Settings
├── 04 M3 — Tables, QR and Public Menu
├── 05 M4 — POS, Orders and QR Cart
├── 06 M5 — Kitchen + Realtime
├── 07 M6 — Payments
├── 08 M7 — Reporting, Audit, Platform Admin
├── 09 Role/Branch/Responsive States
└── 10 Prototypes and Developer Handoff
```

**Frame annotation contract:** `[SCREEN-ID] | [Role] | [Tenant/Restaurant/Branch] | [State] | [Viewport] | [Milestone]`. Link each frame to SRS FR/BR/UC and GitHub issue. Use auto-layout, components/variants, semantic tokens and named interaction links. **Do not build the working frontend in Figma**; deliver screens and clickable prototypes for developers.

## 12. M1 integration strategy (already completed per team)

The roadmap file still contains unchecked M1 boxes; **the team reports M1 complete**, which this document accepts as project status **without claiming code verification**.

### 12.1 Audit the existing implementation before changing routes

Create a worksheet/table with these columns:

| Screen ID | Actual Next.js path | Existing components | API dependencies | Roles | Visual gaps | Behavior verified? |
|---|---|---|---|---|---|---|
| AUTH-01 | _Inspect repo_ | _Inspect repo_ | Login/refresh | Guest | _TBD_ | _TBD_ |
| AUTH-02 | _Inspect repo_ | _Inspect repo_ | Register | Guest | _TBD_ | _TBD_ |
| AUTH-03 | _Inspect repo_ | _Inspect repo_ | `/me` | Member | _TBD_ | _TBD_ |
| DASH-01 | _Inspect repo_ | _Inspect repo_ | `/me`, tenant guards | Member | _TBD_ | _TBD_ |
| BR-01/02 | _Inspect repo_ | _Inspect repo_ | Branch list/create | OWNER | _TBD_ | _TBD_ |

**Do not:** rename established routes, change token handling, discard tested guards, rebuild components from scratch or introduce extra authorization assumptions merely for visual consistency.

### 12.2 M1 visual alignment tasks

1. Inspect live M1 screenshots and current Tailwind/shared components; inventory real colors/fonts/spacing.
2. Approve a unified context header, sidebar, auth form fields, loading/empty/error/forbidden states.
3. Convert to shared tokens/components **incrementally**, preserving functional flows.
4. Test login, registration, multiple memberships, tenant switch, branch list/create, token refresh and 403/404 behavior.
5. Record mismatches as GitHub issues; accept M1 visual alignment when tests remain green and no regressions appear.

### 12.3 M1 → M2 handoff

**Both developers:** approve proposed nav tree, route aliases and header context; define shared component ownership. **A:** M2 restaurant menu screens and branches' price/availability overlay. **B:** staff/invitation/branch settings screens. Split work by **end-to-end feature**, consistent with roadmap, not by global frontend-vs-backend role.

## 13. Milestone navigation release plan

| Milestone | Navigation exposed after implementation | IA check before release | Primary owner from roadmap |
|---|---|---|---|
| **M1 (reported done)** | Auth, tenant chooser, overview shell, branch list/create | Preserve actual URLs, guards, switch/refresh states | Both |
| **M2** | Menu, Staff/Invitations, Settings | Restaurant vs branch scopes, manager invitation restrictions | A Menu / B Staff |
| **M3** | Tables & QR + anonymous Menu | QR printable/regenerate, rate limits, public invalid tokens | B |
| **M4** | POS, Incoming QR, Orders + public Cart/Tracking | Permission, status transitions, idempotency, pricing | A with B UI |
| **M5** | Kitchen, live POS status, print | STOMP auth, reconnect/refetch, branch isolation | B |
| **M6** | Payment record/summary/refund actions | Separate order/payment status; refund authorization | A |
| **M7** | Reports, Audit, Platform Admin | Branch-level reporting, owner audit, separate admin scope | A Reports / B Audit/Admin |
| **M8** | No new modules; refine all released navigation | Mobile, accessibility, security, E2E, pilot | Both |

**Roadmap caveat:** M2 explicitly includes tenant/branch settings, while password reset and restaurant management are specified in the SRS without an equally explicit milestone checkbox for their UI. Raise issue(s) to confirm scheduling instead of declaring these finished or silently omitting requirements.

## 14. Figma agent instructions (paste into a UI-design handoff)

> Design the Serveflow information architecture from `02_INFORMATION_ARCHITECTURE.md`, the approved `01_UI_UX_MASTER_PLAN.md`, `Serveflow_SRS.md` and `ROADMAP.md`. Begin by visually documenting **existing M1** screens: login, registration, tenant switching, dashboard shell and branch list/create; do not invent their implementation status or rewrite the backend flow. Create a shared navigation model and separate layout frames for Restaurant Management, POS, Kitchen Display, Anonymous QR Ordering and Platform Administration. Render only actions authorized by SRS §2.5 for the role and selected branch. Annotate all screens using screen IDs, milestone, role, context, state and viewport. Use reusable components/variants and demonstrate desktop, tablet and mobile where relevant. For M2, detail Menu, Staff/Invitations and Tenant/Branch Settings including loading, empty, validation, forbidden and confirmation states. For M3–M7, produce IA-level navigation and representative layout frames now, but defer full detailed flow design until each milestone. Label browser route patterns as **proposed**. Do not generate a working frontend; output Figma designs/prototypes only.

## 15. Approval checklist / definition of done for this IA

- [ ] Every interface named in SRS §5.1 has a distinct workspace shell.
- [ ] Tenant → restaurant → branch hierarchy is clear in selectors and menu ownership.
- [ ] Navigation is bounded by role *and* actual branch assignment; matrix checked against SRS §2.5.
- [ ] OWNER, MANAGER, CASHIER, KITCHEN_STAFF, SUPER_ADMIN and guest QR have valid landing paths.
- [ ] M1 live route list is captured and aligned; nothing is renamed without a migration decision.
- [ ] Tenant switching clears outdated branch/restaurant data; no cross-tenant stale display.
- [ ] Proposed frontend paths are not confused with SRS-defined API paths.
- [ ] Mobile QR, touch POS and large-screen KDS have task-specific layouts.
- [ ] Every navigation item corresponds to a shipped capability or is intentionally hidden.
- [ ] Errors and loading/forbidden/QR-invalid/conflict/disconnection states are designed.
- [ ] Restaurant-management URL / release timing and password reset timing are assigned as decisions.
- [ ] Figma page/frame conventions and screen IDs are approved by both developers.

## 16. Open decisions and owner action

| Decision | Why needed | Suggested next action |
|---|---|---|
| Actual Next.js M1 route structure | Prevent breaking finished M1 | Developer A+B: inspect repository, fill §12.1 |
| One management dashboard vs role-targeted landing variants | Avoid empty features for cashier/kitchen users pre-M4/M5 | Define interim access/landing policy |
| Restaurant creation UI milestone | FR-011 demands it; M1 roadmap emphasizes branches | Raise product/roadmap issue |
| Password change/reset scheduling | FR-071/075 present; checklist doesn't clearly place all UX | Add milestone issues |
| Branch selector global vs page-specific persistence | Existing M1 may already implement context | Adopt measured behavior, then standardize |
| Staff assignment as separate page or drawer | Both valid designs | Decide in M2 wireframe review |
| Order detail as POS view or Management view | Avoid duplicate screens/logic | Share detail component; choose navigation ownership |
| Public QR cart as route vs local overlay | Mobile UX impacts browsing | Prototype and user test before M4 |
| Brand system / component library | Master plan tokens are suggestions | Approve after M1 UI audit |

---

## 17. සිංහලෙන් — Developers දෙන්නාට ක්‍රියාත්මක කිරීමේ මාර්ගෝපදේශය

**දැනට M1 අවසන් බව ඔයාලා කියලා තියෙන නිසා, මේ document එකෙන් M1 නැවත build කරන්න කියන්නේ නැහැ.** මුලින් existing app එකේ Login, Register, Tenant Switch, Dashboard සහ Branch pages වල actual URL සහ UI components ලියාගන්න. §7 routes කියන්නේ *proposed* examples; code එකේ දැනට තිබෙන route එක working නම් අනිවාර්යයෙන්ම වෙනස් කරන්න අවශ්‍ය නැහැ.

**Tenant, Restaurant, Branch වෙනස් concepts තුනක්.** ඒ නිසා menu design කරද්දී restaurant එකේ items/categories manage කරන screen එකයි, branch එකේ price/availability manage කරන screen එකයි පැහැදිලිව වෙන් කරන්න. Staff permissions සහ branch selection සැමවිටම SRS permission matrix එකෙන් තීරණය කරන්න.

**M2 සඳහා Developer A:** Menu Categories → Items → Modifiers → Branch Price & Availability. **Developer B:** Staff Directory → Invitations → Role/Branch Assignment → Tenant/Branch Settings. දෙන්නාම shared header, navigation, buttons, forms සහ dialogs භාවිත කරන්න. Figma frames වල screen ID, role, tenant/branch, responsive width සහ error states සලකුණු කරන්න.

**POS, Kitchen සහ QR Ordering එකම dashboard layout එකට බලෙන් දාන්න එපා.** ඒවාට task-specific layouts යෝජනා කරලා තියෙන්නේ ඒ නිසා. M3–M7 එකේ navigation දැන්ම plan කරනවා; details සහ coding roadmap sequence අනුව කරනවා.

**මීළඟ ලේඛනය:** `03_USER_ROLES_AND_FLOWS.md` — role එකින් role එකට user journeys, decision points, permissions සහ failure/recovery flows විස්තරාත්මකව සකස් කරමු.
