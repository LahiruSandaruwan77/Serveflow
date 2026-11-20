# Serveflow — User Roles and Flows

**Document ID:** SF-UX-03  
**Version:** 1.0 · **Status:** Proposed UI/UX specification for review  
**Scope:** M1–M8 (M1 is reported complete by the development team)  
**Companion documents:** `01_UI_UX_MASTER_PLAN.md`, `02_INFORMATION_ARCHITECTURE.md`  
**Primary source of truth:** `docs/srs/Serveflow_SRS.md` (SRS v1.3), `docs/ROADMAP.md` from `docs.zip`.

> **How to read this document:** **[SRS]** denotes a required behavior stated in the source SRS; **[ROADMAP]** denotes milestone placement; **[PROPOSED]** denotes a UX decision requiring team approval. Frontend URLs below come from `02_INFORMATION_ARCHITECTURE.md` and are *candidate* routes, not verified existing routes or backend endpoints. Never use a Figma prototype as evidence that a backend capability exists.

---

## 1. Purpose and delivery contract

Define who uses Serveflow, what context they operate in, how they move among screens, how successful/failed journeys behave, and how the flows incrementally ship. This specification is intended for Figma designers, both feature-owning developers and QA.

**Objectives**

1. Preserve the existing M1 login, registration, tenant selection, dashboard shell and branch-management behavior while evaluating their UX.
2. Treat tenant and branch boundaries as part of *every* protected user journey.
3. Make key actions, confirmations, loading states, validation, permission states and recovery paths designable and testable.
4. Provide milestone-aware, screen-level flow maps without prematurely implementing M3–M7 functionality.
5. Keep consistent reusable flow patterns across management, POS, kitchen, public QR and platform admin.

**Non-goals:** a final visual design/token system (`04_DESIGN_SYSTEM.md`), exhaustive component API (`05_COMPONENT_SPECIFICATION.md`), approved final route names, or claims that M2+ features already exist.

## 2. Source map and terminology

| Source | Used for |
|---|---|
| SRS §§2.4–2.5 | Roles, scope and capability matrix |
| SRS §§3.1–3.12 | Functional flows (FR-001–FR-096 as applicable) |
| SRS §4 | Business rules BR-001–BR-036, order and payment lifecycle |
| SRS §5 | UI, REST, WebSocket interface expectations |
| SRS §7 | UC-01–UC-11 canonical actor journeys |
| SRS §§6, 10 | Non-functional and release acceptance criteria |
| `ROADMAP.md` | M0–M8 sequencing, assignments, validation gates |
| `01_UI_UX_MASTER_PLAN.md` | Overall design direction, UX milestones |
| `02_INFORMATION_ARCHITECTURE.md` | Shell boundaries, candidate frontend routes, navigation contexts |

**Terms:** *tenant* = restaurant business account; *restaurant* = brand/business restaurant entity belonging to tenant; *branch* = physical outlet; *membership* = user’s role within a tenant; *branch assignment* = allowed operational locations. *Customer* is an anonymous QR guest, not an authenticated tenant member in MVP. A SUPER_ADMIN is a platform role and is not automatically authorized to tenant operational data. [SRS §§2.4, 4]

## 3. Actors, boundaries and entry points

| Actor | Goal | Scope / authority [SRS] | Typical entry [PROPOSED] | Main shell |
|---|---|---|---|---|
| Prospective OWNER | Create business | Not authenticated until onboarding | `/register` | Auth |
| OWNER | Manage entire tenant | All tenant branches; settings, staff, orders, finance, reporting and audit | `/t/[tenantId]` | Management (POS/KDS when needed) |
| MANAGER | Operate assigned branches | Branch-scoped management, staff invitation for cashier/kitchen, refunds/reports | `/t/[tenantId]` | Management / POS / KDS |
| CASHIER | Create/manage orders and record payments | Assigned branches; restricted cancellation; no refunds/discounts | `/t/[tenantId]/b/[branchId]/pos` | POS |
| KITCHEN_STAFF | Prepare orders | Assigned branches; limited order view and status transitions | `/t/[tenantId]/b/[branchId]/kitchen` | Kitchen |
| CUSTOMER | Order at dining table | Anonymous; valid branch/table QR token; no tenant portal | `/qr/[qrToken]` | Public QR |
| SUPER_ADMIN | Manage SaaS tenants | Platform account/status only unless separately a tenant member | `/platform/tenants` | Platform |

**Important nuance [SRS §2.5]:** CASHIER and KITCHEN_STAFF may toggle item availability within assigned branches, even though only OWNER/MANAGER manage item definitions or branch pricing. Expose this in an appropriate quick-action operational UI, not full menu-edit forms. MANAGER may manage menus/categories/modifiers; tenant-wide data modification needs backend authorization and restaurant/branch scope checks.

## 4. Global context, access and navigation rules

### 4.1 Context hierarchy

```mermaid
flowchart TD
  User[Authenticated User] --> Membership{Active tenant memberships?}
  Membership -->|None| NoAccess[No workspace / account state]
  Membership -->|One| Tenant[Active Tenant]
  Membership -->|Multiple| Switch[Choose Tenant]
  Switch --> Tenant
  Tenant --> Restaurant[Restaurant scope if relevant]
  Restaurant --> Branch[Authorized branch selection]
  Branch --> Workspace[Permitted screen and action]
  User -->|SUPER_ADMIN role| Platform[Separate Platform Workspace]
```

**[SRS]** Validate active user, active membership, tenant status, role and allowed branches on the server (FR-004–FR-008, BR-001, BR-004, BR-031). OWNER can access all tenant branches; MANAGER/CASHIER/KITCHEN_STAFF are limited by assignment unless a membership explicitly grants all branches. Tenant switching does not require re-login (FR-070). An unauthorized in-tenant action returns 403; a different tenant's resource returns 404 to avoid disclosing existence (FR-007).

**[PROPOSED]** On tenant switch: clear tenant/branch-specific cached data, reset selection to a permitted branch, update breadcrumb/context header, and return to an allowed landing page. Do not persist a previous tenant's cart, filters, PII or websocket subscription into another tenant. On branch switch, clear branch-specific order/payment drafts or request explicit confirmation before discarding.

### 4.2 Global session lifecycle (M1)

```mermaid
flowchart LR
  A[Open protected page] --> B{Valid access session?}
  B -->|Yes| C[Validate tenant/member/branch]
  B -->|Expired access token| D[Single controlled silent refresh]
  D -->|Success| C
  D -->|Failure| E[Login / session expired]
  C -->|Allowed| F[Workspace]
  C -->|Forbidden| G[403 / safe landing]
  C -->|Other tenant resource| H[404 generic not found]
```

- **Login:** email + password, field errors, credential failure state, account restrictions (FR-001/003/008).
- **Refresh:** rotating refresh tokens; revoked family on reuse is server behavior (FR-069). Client should avoid concurrent refresh storms and repeat unsafe mutations only with their idempotency semantics.
- **Logout:** revoke refresh token; clear private workspace data; return to login (FR-002).
- **Must-change-password:** force password change when flagged (FR-071); existing implementation and exact route to be verified.
- **[PROPOSED]** Preserve safe intended route after login, but re-check membership/permissions; never redirect to an unvalidated external URL.

### 4.3 Standard states shared by all flows

| State | User-facing behavior [PROPOSED] | Grounding |
|---|---|---|
| Initial loading | Relevant skeleton/spinner, no false empty state | Usability requirements |
| Empty dataset | Explain reason, show action only if role permits | Capability matrix |
| Invalid form | Inline fields + accessible error summary; preserve values | Problem-details/validation convention, SRS §5.2 |
| Successful mutation | Toast/inline confirmation; current data refresh; avoid duplicate submit | Reliability |
| 401 / lost session | Controlled refresh or login; protect drafts appropriately | FR-069 |
| 403 | Explicit denied state; avoid presenting restricted buttons | FR-007 |
| Other-tenant resource | Generic 404, no details | FR-007 |
| Tenant suspended | Block operational actions; explain; safe tenant switch | BR-031 |
| 409 conflict | Show changed state, reload, preserve explainable user intent | BR-011, invitation rules |
| 410 expired/revoked invitation | Inactive/expired link explanation and return path | BR-036 |
| 422 order validation | Identify unavailable item/invalid modifier; refresh/reconfirm | BR-030/035 |
| 429 public throttling | Friendly retry state | NFR-029 |
| WebSocket disconnected | Visible warning; reconnect and refetch | SRS §5.3, M5 roadmap |
| Network timeout | Retry with idempotency where supported; do not create duplicate orders | M4 roadmap |

## 5. M1 foundation journeys — existing functionality to audit, not rebuild

> Team reports M1 complete. Route names, exact screens and whether optional identity flows exist remain unverified until current frontend/backend are inspected. The flows below are the target contract from SRS and roadmap, not a claim about current code.

### FLOW-M1-01 — Register business (OWNER; UC-01; FR-009–FR-013)

**Start:** anonymous person chooses “Register business”.  
**Happy path:** details (name, email, password, business, currency, timezone) → validation/email uniqueness → create user + tenant + OWNER membership → create first restaurant → create first branch (code/address/rates) → signed-in dashboard with “set up menu / tables” next steps.  
**End:** authorized OWNER workspace with valid restaurant + branch.  
**Failure/edge states:** duplicate email, invalid currency/timezone, conflicting slug/branch code, network error, partially filled form. The server-side transaction/consistency strategy must match existing implementation and SRS UC-01.  
**[PROPOSED] Design:** multi-step progress indicator, Back that preserves entered data, explicit final success card, no fake seeded data.

```mermaid
flowchart TD
  R[Registration] --> V{Validate}
  V -->|Invalid| R
  V -->|Valid| T[Create user + tenant + OWNER]
  T --> E[First restaurant]
  E --> B[First branch]
  B --> D[Authenticated dashboard]
```

**M1 audit checklist:** current route, field schema, validation/error format, whether first restaurant and branch exist, tenant membership, cross-tenant denial, 401 refresh, mobile layout.

### FLOW-M1-02 — Sign in, choose tenant, switch tenant (FR-001, FR-069–FR-070)

1. Sign in → receive valid session → load `GET /me` memberships.
2. Zero active memberships: show account/no-workspace state; do not invent a tenant.
3. One membership: continue to authorized tenant workspace.
4. Multiple memberships: choose tenant; load its authorized scope.
5. Switch tenant from context selector → clear stale workspace state → load allowed landing page.
6. Logout → revoke refresh token and clear local protected state.

**Alternative:** Suspended tenant / inactive membership cannot enter protected operations. SUPER_ADMIN sees an explicitly separated platform-workspace entry if applicable; it must not imply tenant membership.

### FLOW-M1-03 — Branch list and creation (OWNER; FR-011–FR-013)

**Start:** management shell in authorized tenant.  
**Happy path:** Branches → view list → Add branch → choose restaurant and enter required details → validate branch code uniqueness within tenant → save → list/detail refreshed and branch selectable.  
**Restricted path:** non-OWNER cannot create/manage restaurants/branches; show read-only or no entry as appropriate to actual granted capabilities.  
**[PROPOSED]** Empty state “Create first branch” only for OWNER, contextual validation, success toast, branch switcher refresh.

### FLOW-M1-04 — M1 design alignment and release gate

- Inventory existing components, screenshots, routes and auth/session flows before proposing visual refactors.
- Preserve existing API payloads, token/refresh logic, authorization and tenant-scoped query behavior.
- Mark M1 screen frames as **existing / needs polish / missing** after implementation audit.
- Check keyboard navigation, responsive layout, toasts, empty/loading/error states and no unauthorized menus.
- **Pass gate:** M1 acceptance suite remains green after UI alignment; no new route breaks.

## 6. M2 restaurant management journeys — Menu (Developer A)

### FLOW-M2-01 — Create and publish category/item (OWNER, MANAGER; FR-020–FR-023, UC-02)

**Preconditions:** active membership with menu permission; correct restaurant chosen.  
**Entry:** `/t/[tenantId]/restaurants/[restaurantId]/menu/items` [PROPOSED].  
**Happy path:** choose/create category → Add item → name, description, base price, optional image, display order, active status → optionally attach modifier groups → save → see item in management list → visibility in public branch menu depends on branch activation/availability.  
**Errors:** invalid price, upload failure, missing category, unauthorized tenant/restaurant, duplicate submission.  
**UX:** distinguish saved item from visible/available-at-branch; item draft/status badge; image upload progress and fallback.

### FLOW-M2-02 — Configure modifiers (OWNER, MANAGER; FR-076–FR-079)

1. Open modifier groups → create group with name, `min_selections`, `max_selections`.
2. Add/reorder options with additive prices (may be zero).
3. Attach group(s) to applicable menu item in defined order.
4. Preview customer/item customization and required vs optional selections.
5. Save and verify group/item association; prevent inconsistent min/max in the UI, but backend is authoritative.

**Critical [SRS BR-030]:** user may choose only currently active options in groups assigned to the item; at most one occurrence per option and within min/max counts. Prices/names are sourced from server, not trusted from client. UI must explain `422` and allow cart correction when menu changes.

### FLOW-M2-03 — Branch override and “sold out” (OWNER, MANAGER; operational toggle also CASHIER/KITCHEN_STAFF)

**Happy path:** select permitted branch → menu availability/price table → owner or manager changes branch price and enabled flag → save → public menu reflects eligible branch price and active state. Assigned cashier/kitchen staff can use a narrowly scoped **sold-out toggle** (not general price editing).  
**Errors:** missing branch assignment, inactive item, 403, stale data.  
**[PROPOSED]** Show inherited base price vs branch override, branch badge, last-updated indicator and quick availability action. Item updates do not rewrite historical order price snapshots (BR-009/016).

## 7. M2 staff management journeys — Staff (Developer B)

### FLOW-M2-04 — Invite staff (OWNER or assigned MANAGER; FR-015–FR-018, FR-074, UC-10)

```mermaid
flowchart TD
  A[Staff > Invite] --> B[Email + permitted role + permitted branches]
  B --> C{Server validation}
  C -->|Existing member or active invitation| X[409: explain / offer resend when allowed]
  C -->|Valid| D[Generate single-use invitation]
  D --> E[Copy link; email if configured]
  E --> F[Invitee opens link]
  F --> G{Existing account?}
  G -->|Yes| H[Sign in]
  G -->|No| I[Set password / create account]
  H --> J[Accept invitation]
  I --> J
  J --> K[Membership and branches assigned]
```

- OWNER may invite/manage roles including OWNER/MANAGER; MANAGER may invite CASHIER/KITCHEN_STAFF within allowed branches only. [SRS §2.5]
- Invitation token single-use, valid **72 hours**; copyable link required; email optional if delivery configured. [FR-074]
- Invitation must be `PENDING` **and** unexpired to be usable. [BR-036]
- Invitee with an existing account signs in instead of creating a duplicate account.
- **[PROPOSED]** Never display a full invitation secret on unrelated list screens; show copy action during issuance/resend.

### FLOW-M2-05 — Resend, revoke, expire and accept invitations (BR-036)

| Action / condition | Required result | UX response [PROPOSED] |
|---|---|---|
| Issue to active member | 409 | Explain already a member, link to staff record |
| Issue while valid PENDING invitation exists | 409 `INVITATION_PENDING` | Offer resend option, do not mint duplicate |
| Resend | Old token revoked/expired; new token + 72h lifetime | Warn that old link stops working, copy new link |
| Revoke | PENDING becomes REVOKED | Confirmation; remove accept action |
| Accept expired PENDING | Set EXPIRED, return 410 `INVITATION_EXPIRED` | “Link expired; request new invite” |
| Accept revoked/accepted | 410 `INVITATION_NOT_ACTIVE` | Non-sensitive invalid-link message |
| Branch deactivated before accept | Acceptance rejected | Contact inviter to issue updated invitation |
| Concurrent accept/issue | Only one effective membership/invitation | Do not show two success records |

**[SRS]** No background sweep is necessary for correctness: expiration is checked at read/accept time. Flow must be designed for these errors, not only a happy-path modal.

### FLOW-M2-06 — Staff membership and branch assignments (FR-016–FR-019, FR-075)

**Start:** Staff directory → find member → view membership details → modify role/branch assignments within inviter's permission → save and confirm.  
**Related actions:** deactivate membership; issue permitted staff password-reset link; later reactivate if supported by the API.  
**Checks:** staff may belong to several tenants with different roles; editing one must not change others; MANAGER must not self-escalate or grant out-of-scope branches.  
**[PROPOSED]** Before role/branch changes warn about impact on active sessions, but backend revocation/re-evaluation semantics must be verified.

### FLOW-M2-07 — Tenant and branch operational settings (FR-072–FR-073)

- OWNER: tenant name, timezone, currency; currency must not change after orders exist.
- OWNER / authorized MANAGER: assigned branch's service charge rate, tax rate, QR-enabled and QR-auto-accept settings.
- **[PROPOSED]** Group tenant-wide vs branch-scoped settings in separate sections, explain QR enable/disable effect on public flow, confirm sensitive changes and display precise save/error feedback.

## 8. M3 tables, QR and public menu journeys — Developer B

### FLOW-M3-01 — Create table, QR, download and regenerate (FR-027–FR-031, FR-080–FR-081)

**Actor:** OWNER or MANAGER in permitted branch.  
**Steps:** Tables → create/activate table → generate random QR token → preview QR → download PNG / printable sheet → print and place at table. Re-generation invalidates prior token; UI must ask for confirmation and explain that printed codes need replacement.  
**Security:** token must be URL-safe, random, at least 128 bits entropy; must not reveal entity IDs (BR-015).  
**Errors:** invalid/inactive table, insufficient permission, token rotation, QR disabled, suspension.

### FLOW-M3-02 — Open public menu from QR (CUSTOMER; FR-026, FR-043–FR-044)

```mermaid
flowchart TD
  Scan[Scan table QR] --> Resolve{Token / branch / tenant valid?}
  Resolve -->|No| Invalid[Friendly unavailable QR state]
  Resolve -->|Yes| Menu[Branch-specific public menu]
  Menu --> Browse[Browse active and available items]
  Browse --> More[M4: item selection and cart]
```

**[SRS]** Public menu is anonymous, branch/table-scoped. Inactive tokens, inactive tables, suspended tenants or disabled QR ordering cannot produce a valid ordering journey. Only active/available branch items appear and branch price overrides apply. Public endpoints require rate limiting (NFR-029).

**M3 release limit:** menu browsing works; cart/order submission belongs to M4. The public-menu design may show M4 prototypes in Figma, but do not pretend ordering is live in M3.

## 9. M4 order journeys — Developer A with B on UI

### FLOW-M4-01 — POS create order (OWNER, MANAGER, CASHIER; UC-03; FR-032–FR-038)

1. Select authorized branch in POS; choose order type `DINE_IN`, `TAKEAWAY`, or `PICKUP`.
2. For dine-in select table; for other types follow applicable rules.
3. Search/browse available branch menu; select items, quantities, assigned modifier options and instructions.
4. Review **estimated** subtotal, discount if authorized, service charge, tax and total.
5. Confirm once; client sends idempotency key.
6. Backend validates availability, modifiers and prices, calculates final amounts, creates order directly as `ACCEPTED` and returns branch order number.
7. Show success, details and next actions (including payment when M6 ships).

**Errors:** `422` sold-out/changed item or modifier configuration; `409` status conflict if applicable; disconnected request with uncertain outcome → query/retrieve existing order rather than blindly duplicate.  
**[SRS]** Prices are tax-exclusive; service charge is dine-in only; component rounding is HALF_UP to two decimals (BR-026). CASHIER cannot apply discounts. Historical snapshots are immutable.

### FLOW-M4-02 — QR cart, submit and track (CUSTOMER; UC-04; FR-045–FR-049)

**Steps:** public branch menu → item customization and required modifier groups → cart → check quantities, instructions and estimated total → optionally customer name/phone → submit with idempotency → backend creates `NEW` order (unless configured `qr_auto_accept`, then `ACCEPTED`) → receipt/order number → public-token tracking screen.  
**[SRS]** Each order is independently payable, even if multiple active orders share a table (BR-032). Tracking is public polling in MVP; staff live updates use WebSocket.  
**[PROPOSED]** Sticky mobile cart, accessible modifier validation, explicit “order sent / awaiting acceptance,” and a retry state that prevents accidental duplicate orders.

### FLOW-M4-03 — Accept or reject incoming QR (OWNER, MANAGER, CASHIER; UC-05; FR-082–FR-083)

```mermaid
flowchart TD
  New[QR order: NEW] --> Review[Authorized staff review]
  Review -->|Accept| Accepted[ACCEPTED: visible to kitchen]
  Review -->|Reject with reason| Cancelled[CANCELLED: tracking reflects rejection]
  New -->|Branch auto-accept enabled| Accepted
```

**[SRS]** A `NEW` QR order is not visible on kitchen display until accepted; acceptance may be automatic if branch setting enables it (BR-019). Reject requires reason and results in cancellation. UI must present incoming order count and a clear distinguishable status.

### FLOW-M4-04 — Order history, discount and cancellation (FR-039–FR-041, FR-084)

- Search/filter by order number, business date, status, payment status, type, source and table, with pagination.
- OWNER/MANAGER can discount per applicable rules; CASHIER cannot.
- CASHIER cancellation: only `NEW`/`ACCEPTED`, with **no successful payments** (BR-022).
- OWNER/MANAGER cancellation: any non-terminal status, mandatory reason; if net paid is positive, fully refund first.
- No in-place edit of order items; submit new order for extras (BR-021).
- **[PROPOSED]** A danger confirmation dialog includes reason field, order reference, financial restriction messaging and an explicit irreversible action.

### FLOW-M4-05 — Status machine and actor control (BR-011)

| Transition | Actor(s) | Screen |
|---|---|---|
| Customer QR creates `NEW` | Customer | QR submit |
| POS creates `ACCEPTED` | OWNER/MANAGER/CASHIER | POS |
| `NEW → ACCEPTED` | OWNER/MANAGER/CASHIER | Incoming QR |
| `ACCEPTED → PREPARING` | OWNER/MANAGER/KITCHEN_STAFF | Kitchen |
| `PREPARING → READY` | OWNER/MANAGER/KITCHEN_STAFF | Kitchen |
| `READY → COMPLETED` | OWNER/MANAGER/CASHIER | POS/orders |
| `NEW/ACCEPTED/PREPARING/READY → CANCELLED` | Per BR-022 | Orders |

**Forbidden:** skip `ACCEPTED → READY`, modify terminal `COMPLETED`/`CANCELLED`, have KITCHEN_STAFF complete an order, or permit CASHIER refunds/discounts. Invalid transitions yield HTTP 409. [SRS]

## 10. M5 kitchen and live operational journeys — Developer B

### FLOW-M5-01 — Kitchen process an accepted order (KITCHEN_STAFF; UC-06; FR-050–FR-055)

**Entry:** selected authorized branch kitchen board.  
**Happy path:** receive accepted order after commit → show order number/type/table/elapsed time/items/modifiers/instructions → `Start preparing` → `PREPARING` → `Mark ready` → `READY` → POS notified; authorized cashier/manager/owner later marks completed.  
**Filtering:** only `ACCEPTED`, `PREPARING`, `READY` on kitchen board (BR-034); status filters supported.

**Live-failure path:** clear connection-status badge, reconnect and refetch server state (do not trust a missed WebSocket event). Show an alert if a previously displayed order is cancelled.  
**Printing:** browser-printable 80 mm thermal ticket is a **should** requirement (FR-087).

### FLOW-M5-02 — POS live order updates

Order acceptance/preparation/readiness updates must reach authorized branch POS. Subscribe only to authorized destinations; on reconnect, refetch canonical order state and resolve stale local selections. STOMP CONNECT and SUBSCRIBE authorization are required [SRS §5.3, ADR-04]. Event publication must occur after successful commit [ROADMAP M5].

## 11. M6 payments and refunds — Developer A

### FLOW-M6-01 — Record cash/card or split payment (OWNER, MANAGER, CASHIER; UC-07; FR-056–FR-060, FR-088/090)

```mermaid
flowchart TD
  Order[Open non-cancelled order] --> Balance[Show total / paid / refunded / outstanding]
  Balance --> Method{Choose method}
  Method -->|CASH| Tender[Amount and optional amount tendered]
  Method -->|CARD| Terminal[Amount and optional terminal reference]
  Tender --> Validate[Backend validates payment limits]
  Terminal --> Validate
  Validate -->|Success| Updated[Record payment + derived status]
  Updated -->|Outstanding > 0| Balance
  Updated -->|Settled| Done[Payment summary / history]
  Validate -->|Failure| Error[Explain and allow correction]
```

- Card is an **externally processed terminal payment**, not an in-app online gateway. [FR-057]
- Multiple/split payments allowed; payment amount > 0 and ≤ outstanding balance. Cash tender may exceed applied amount; excess is change, not an overpayment. [BR-025]
- Payment statuses: `UNPAID`, `PARTIALLY_PAID`, `PAID`, `PARTIALLY_REFUNDED`, `REFUNDED`; derived server-side, independent of order lifecycle. A completed order may be unpaid. [BR-012/024]
- No payment recording against `CANCELLED` orders. [BR-013]

### FLOW-M6-02 — Refund or void (OWNER, MANAGER only; UC-08; FR-089/091)

**Refund:** open payment history → choose successful PAYMENT → enter partial/full amount, reason → confirm → backend locks original payment and validates sum of refunds, method and order association → create `REFUND` record → update payment status and audit record.  
**Void:** select eligible mistaken payment → give reason → confirm → mark `VOIDED` while retaining history/audit.  
**Blocking cases:** CASHIER 403; refunding a refund/FAILED/VOIDED; amount exceeds remaining refundable; wrong original order/method; concurrent refunds (only valid one succeeds). [BR-023]

**[PROPOSED]** Make “Refund” and “Void” visually distinct, show *remaining refundable* from server, and require a confirmation summary with reason. Do not infer success until server returns a committed result.

## 12. M7 reporting, audit and SaaS administration

### FLOW-M7-01 — Reports and export (OWNER, assigned MANAGER; UC-09; FR-061–FR-065, FR-092/093)

**Steps:** reports → select business-date range → branch or tenant scope (tenant-wide only where authorized) → view order count, gross/net sales, discounts, tax, service charges, refunds, order/payment-method breakdown and top items → optional CSV export.  
**[SRS]** Branch business date uses branch timezone (BR-017/028); do not use browser timezone uncritically. Manager gets permitted branches only.  
**[PROPOSED]** Expose filter context prominently in charts and CSV download; loading/empty/error states; currency format consistent with tenant.

### FLOW-M7-02 — Tenant audit (OWNER; FR-068/094)

Owner opens audit viewer → filters actor, action and time as supported → reviews immutable important-operation record. Relevant recorded actions include authentication events, invitations, membership changes, menu pricing/availability, discounts/cancellations, refunds/voids, QR regen and settings changes. **[PROPOSED]** Use read-only detail drawer and privacy-aware masking. FR-094 is a **should** requirement.

### FLOW-M7-03 — SUPER_ADMIN suspend/reactivate tenant (UC-11; FR-095/096)

**Steps:** platform tenant list/search → tenant detail showing status, registration, counts → select Suspend → require reason and explicit confirmation → tenant becomes suspended → its members cannot perform tenant operations and public QR stops accepting orders; data retained → authorized reactivation restores access.  
**Strict separation:** platform admin does not gain view of private tenant menus/orders/payments through this role alone. [SRS §2.4.1]

## 13. End-to-end cross-role service blueprint

```mermaid
sequenceDiagram
  participant O as OWNER/MANAGER
  participant C as CUSTOMER (QR)
  participant P as POS/CASHIER
  participant K as KITCHEN_STAFF
  participant DB as Backend + DB
  O->>DB: Configure menu, branch, table QR (M2–M3)
  C->>DB: Scan QR, browse branch menu
  C->>DB: Submit cart (idempotent, M4)
  DB-->>C: NEW order + public tracking token
  DB-->>P: Incoming QR order event (M5 real-time)
  P->>DB: Accept (or reject with reason)
  DB-->>K: Accepted order appears
  K->>DB: PREPARING then READY
  DB-->>P: READY notification
  P->>DB: COMPLETED (M4/M5)
  P->>DB: Record CASH/CARD payment (M6)
  DB-->>O: Aggregated reports (M7)
```

**Milestone caution:** in M4, incoming/acceptance works without promising M5 live socket delivery; M5 adds staff live events and reconnect. SRS UC-04’s incoming alert is final behavior to achieve by M5. Customer tracks via public polling, not privileged kitchen subscriptions. QR may auto-accept when enabled. Order completion and payment order need not be coupled.

## 14. UX screen-to-flow traceability

| Screen ID / proposed route | Main flows | Actors | Milestone |
|---|---|---|---|
| AUTH-01 `/login` | M1-02, staff existing-account acceptance | Tenant users | M1/M2 |
| AUTH-02 `/register` | M1-01 | Prospective OWNER | M1 |
| AUTH-03 `/select-tenant` | M1-02 | Multi-tenant member | M1 |
| DASH-01 `/t/[tenantId]` | M1-01/02, M7-01 | OWNER/MANAGER | M1/M7 |
| BR-01 `/t/[tenantId]/branches` | M1-03 | OWNER | M1 |
| MENU-01/02/03 restaurant menu paths | M2-01/02 | OWNER/MANAGER | M2 |
| MENU-05 branch menu path | M2-03 | OWNER/MANAGER; limited staff toggle | M2 |
| STAFF-01/02/04 staff paths | M2-04/05/06 | OWNER/MANAGER | M2 |
| STAFF-03 `/invite/[token]` | M2-04/05 | Invitee | M2 |
| SET-01/02 settings paths | M2-07 | OWNER/MANAGER scoped | M2 |
| TABLE-01/02 branch tables/QR paths | M3-01 | OWNER/MANAGER | M3 |
| QR-01 `/qr/[qrToken]` | M3-02/M4-02 | CUSTOMER | M3 |
| QR-02 `/qr/[qrToken]/cart` | M4-02 | CUSTOMER | M4 |
| QR-03 `/orders/track/[publicToken]` | M4-02/03 | CUSTOMER | M4 |
| POS-01 `/t/[tenantId]/b/[branchId]/pos` | M4-01 | OWNER/MANAGER/CASHIER | M4 |
| POS-03 `/t/[tenantId]/b/[branchId]/pos/incoming` | M4-03 | OWNER/MANAGER/CASHIER | M4 |
| ORD-01/02 orders list/details | M4-04/05 | Authorized branch staff | M4 |
| KDS-01 `/t/[tenantId]/b/[branchId]/kitchen` | M5-01 | KITCHEN_STAFF/MANAGER/OWNER | M5 |
| PAY-01/02 order payments | M6-01 | OWNER/MANAGER/CASHIER | M6 |
| PAY-03 refund/void | M6-02 | OWNER/MANAGER | M6 |
| REP-01 `/t/[tenantId]/reports` | M7-01 | OWNER/MANAGER scoped | M7 |
| AUD-01 `/t/[tenantId]/audit` | M7-02 | OWNER | M7 |
| PLAT-01 `/platform/tenants` | M7-03 | SUPER_ADMIN | M7 |

**Note:** screen IDs and URLs are inherited *proposals* from `02_INFORMATION_ARCHITECTURE.md`, not exact current code. Decide if new/edit/details screens are routes, tabs or overlays during wireframing. Match approved naming conventions before creating routes.

## 15. Figma design instructions

Organize separate flows by shell and milestone (Auth & M1; Restaurant Management M2; Tables & QR M3; POS & QR Cart M4; Kitchen M5; Payments M6; Reports/Admin M7). For each primary flow provide:

1. **Journey map:** start → decision points → success/failure and recovery, with role labels.
2. **Wireframe sequence:** desktop/tablet management and POS as appropriate; KDS at large display/tablet; public QR on mobile-first frames.
3. **UI states:** default, loading, empty, invalid, forbidden, conflict, offline/reconnect and success as applicable.
4. **Actions + rules:** show permission boundaries, table/branch badges, confirmations, mandatory reason fields, locked/disabled action rationale.
5. **Annotations:** component IDs, API/data requirements, SRS FR/BR/UC IDs, milestone and whether proposed or required.
6. **Prototype:** clickable main path plus at least one failure path; avoid making future milestones seem shipped.

**[PROPOSED] Experience guidelines:** one clear primary action per view; responsive touch targets; visible status with text (never color only); accessible field labels, focus and keyboard navigation; explicit currency/timezone in money/date flows; no automatic cross-workspace data carryover.

## 16. Developer allocation and delivery gates

| Milestone | Developer A | Developer B | Flow acceptance gate |
|---|---|---|---|
| M1 complete (audit) | Review auth/tenant/data tests | Review existing shell/branch experience | No regressions; role/tenant isolation verified |
| M2 | Menu, modifiers, branch prices/availability | Staff invitations, roles, settings | Create/configure menu + staff joins correctly |
| M3 | Coordinate pricing/order dependency | Tables, QR, public branch menu | QR valid/invalid states and token rotation |
| M4 | Pricing, status machine, POS, ordering | QR cart and UI integration | Idempotency, server totals and role transitions |
| M5 | POS integration support | Kitchen + STOMP | Accepted → ready live + reconnect/refetch |
| M6 | Payment/refund logic + UI | Test/integration support | Split payments, cash change, refunds, permission failures |
| M7 | Reports/exports | Audit and platform admin | Scope-safe reporting + suspend/reactivate |
| M8 | Backend security/performance | Frontend E2E/accessibility | SRS §10 checks and pilot success |

**Issue template:** `Flow ID`, milestone, actor, entry screen, required scope, SRS IDs, main/alternate paths, API contract, reusable components, screenshot/Figma link, test cases, and definition of done. Each developer owns UI + API + tests for their feature from M2 onward per roadmap.

## 17. QA flow scenarios / must-not-happen cases

| ID | Test | Expected |
|---|---|---|
| QA-01 | User opens other tenant's resource | Generic 404; no data leak |
| QA-02 | Unassigned branch selected | Denied; no hidden orders or branch data |
| QA-03 | SUPER_ADMIN without membership opens tenant orders | Denied |
| QA-04 | CASHIER applies discount or refund | 403 |
| QA-05 | CASHIER cancels paid or PREPARING order | Rejected per BR-022 |
| QA-06 | KITCHEN_STAFF marks COMPLETED | Rejected; only PREPARING/READY updates allowed |
| QA-07 | Anonymous customer opens invalid/rotated QR | Public friendly error; no menu for wrong table |
| QA-08 | QR order NEW with auto-accept off | Not on KDS until accepted |
| QA-09 | Customer submits modifier for another item/restaurant | 422, no order created |
| QA-10 | Same order submit retried with idempotency key | No duplicate order |
| QA-11 | Invitation resend followed by old-link accept | Old link unusable; new valid link works |
| QA-12 | Concurrent invitation accept | Only one membership created |
| QA-13 | Two overlapping refunds exceed original | At most valid refundable amount commits |
| QA-14 | Payment against CANCELLED order | Rejected |
| QA-15 | Tenant suspended mid-session | Tenant operations blocked, no stale access |
| QA-16 | KDS websocket disconnects/reconnects | Visible state + authoritative refetch |
| QA-17 | M1 route redesign | Auth and branch behavior/regression tests remain green |
| QA-18 | Historical order item renamed or repriced | Historical order snapshot unchanged |

## 18. Decisions and explicit implementation gaps

| Item | Status | Required action |
|---|---|---|
| Actual M1 URLs, form fields and API response details | **UNVERIFIED** | Audit current source before adopting proposed route table |
| First-time user / tenant workspace routing | **PROPOSED** | Confirm chosen convention with devs |
| Whether item create/edit uses full page vs drawer | **OPEN UX** | Decide during M2 wireframes |
| Manager menu access across restaurants | **SRS role allowed; data scope needs careful enforcement** | Reuse backend tenant/restaurant membership checks; no cross-tenant access |
| Cashier/kitchen “sold out” quick action location | **OPEN UX** | Put in POS/KDS or controlled branch availability surface |
| Invite email delivery | **OPTIONAL service** | Ensure copy-link flow works without provider |
| Password reset route / experience | **VERIFY** | Align identity implementation and M2 staff reset |
| Tenant suspension presentation | **PROPOSED** | Choose messaging/landing based on backend errors |
| QR disabled behavior: public browsing vs ordering | **REVIEW SRS FR-031 / BR-031** | Ensure the disabled-ordering state follows the exact backend/public-API contract |
| M4 incoming notification before M5 sockets | **MILESTONE DEPENDENCY** | Use polling/refetch or ensure clearly scoped M5 handoff; do not claim real-time prematurely |
| Dashboard analytics (M7) vs shell (M1) | **SEPARATE DELIVERY** | Avoid placeholders implying metrics exist |
| Hosting/email/tax defaults | **OPEN IN SRS §11.2** | Resolve with team at relevant milestone |

## 19. Developer guide — සිංහල සාරාංශය

**මේ document එකෙන් කරන්නේ** Serveflow භාවිත කරන හැම role එකක්ම කොතැනින් system එකට එනවාද, මොන actions කළ හැකිද, ඒවාට අවශ්‍ය screens මොනවාද සහ error එකක් ආවම userට මොනවා පෙන්විය යුතුද කියන එක පැහැදිලි කිරීමයි.

**M1:** ඔයාලා complete කියලා සඳහන් කරපු Login, Registration, Tenant Switcher, Dashboard Shell සහ Branch Management නැවත හදන්න එපා. දැනට ඇති routes සහ components audit කරලා design system එකට align කරන්න. Backend authorization නොවෙනස්ව තබන්න.

**M2:** Developer A විසින් Menu/Modifier/Branch Pricing screens සහ ඒවාට අදාළ API/tests complete කරන්න. Developer B විසින් Staff Invitations, Role/Branch Assignments සහ Settings end-to-end complete කරන්න. දෙන්නාම එකම shared components භාවිත කරන්න.

**M3–M4:** Table QR වලින් mobile menu open වෙන්න, cart හරහා order යවන්න, order `NEW` වෙලා staff accept කළාට පස්සේ kitchen එකට යන්න යන journey එක design කරන්න. QR auto-accept setting එකක් තිබුණොත් එහි alternative flow එකත් අනිවාර්යයි.

**M5–M6:** Kitchen board එකට connection states, status actions; POS එකට split payment, cash change සහ manager-only refund/void confirmation හදන්න. KITCHEN_STAFFට order `COMPLETED` කරන්න බැහැ; CASHIERට refund හෝ discount දෙන්න බැහැ.

**M7:** OWNER/MANAGERට scope-limited reports; OWNERට audit; SUPER_ADMINට tenant management. SUPER_ADMIN වුණා කියලා tenant එකක private order/payment data බලන්න අවසර නැහැ.

**කෙටි workflow එක:** **Flow specification → Figma screens/states → API/permissions mapping → Issue → UI+API+tests → PR review → milestone acceptance**. Figma agent එකට මේ document එකත් `02_INFORMATION_ARCHITECTURE.md` එකත් දෙන්න. Coding agent එකට approved frames සහ SRS requirement IDs එක්ක issue එක දෙන්න.

---

## 20. Approval checklist

- [ ] Six actor categories and tenant/branch restrictions reviewed with both developers.
- [ ] M1 actual routes and forms audited against the documented flows.
- [ ] Every critical UC-01–UC-11 has a frame sequence with at least one failure path.
- [ ] M2 invitation lifecycle includes 409, 410, expired, revoked and resend variants.
- [ ] M4 status transitions and cancellation rights match BR-011/BR-022.
- [ ] QR auto-accept and KDS visibility match BR-019/BR-034.
- [ ] Refund limits and split-payment UI match BR-023–BR-025.
- [ ] No Figma prototype implies an unimplemented feature is live.
- [ ] Proposed URL paths approved or updated based on current code.
- [ ] Each M2 flow has owner, acceptance criteria and related issue.

**Next document:** `04_DESIGN_SYSTEM.md` — tokens, typography, colors, accessibility, layout primitives and consistent component states, designed to work with the audited M1 frontend.
