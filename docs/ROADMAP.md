# Roadmap
 
Milestones for the MVP (SRS Section 9.1). Create one GitHub milestone per section and an issue per checkbox.
 
**Splitting work between two developers:** pair on the foundations (M1 issues 1 and 4) so you both understand them. From M2, each person owns whole features end to end (API, UI and tests) rather than one doing "backend" and one doing "frontend". Suggested owners are shown as **A** and **B**; swap freely.
 
**Open decisions** (SRS 11.2) are listed under the milestone that needs them. Settle each one before that milestone starts.
 
## M0 — Repository and tooling ✅
 
- [x] Monorepo layout, Docker Compose, CI, Dependabot, templates
- [x] Flyway V1 schema from the ERD, with constraint checks
- [x] Flyway V2: restaurant-consistent order items and modifiers, same-order refunds (review fixes)
- [x] Maven wrapper and npm lockfile committed
- [x] Branch protection and project board configured
## M1 — Walking skeleton ✅
 
Goal: one request travels browser → API → database → back, with real auth and tenant isolation.
 
- [x] JPA entities for users, tenants, memberships, restaurants, branches (`ddl-auto: validate` passes) — #13
- [x] Module boundary test with Spring Modulith (other modules may import only `api` and `event`)
- [x] Register business (FR-009, UC-01) — creates user, tenant, OWNER membership, restaurant and branch in one transaction — #14
- [x] Login, refresh-token rotation, logout (FR-001, FR-002, FR-069; ADR-03) — #15
- [x] `GET /me` with memberships (FR-070) — #15
- [x] Tenant switcher (FR-070) — #17
- [x] Tenant-context interceptor for `/tenants/{tenantId}/**` and branch authorization helper (ADR-02, BR-004) — #16
- [x] Restaurant list and branch list/detail/create API (FR-012, FR-013) — #16
- [x] Branch list/create page — #17
- [x] Frontend: login, register, dashboard shell, silent refresh on 401 — #17
- [x] API-level tenant-isolation test base class reused by every module (NFR-035) — #16
- [x] Problem-details error handling with validation errors — #14
## M2 — Menu (A) and staff (B)
 
Decide first: **AD-20** email provider for invitation and reset emails (links can be copied manually until then).
 
- [x] **A:** Categories and items (FR-020–FR-023) — #33 (API; the menu screens come with the frontend work)
- [ ] **A:** Image upload to object storage (FR-022, ADR-11)
- [x] **A:** Modifier groups, options, assignment (FR-076–FR-078) — #34 (API; FR-079 selection validation comes with ordering in M4)
- [x] **A:** Branch price and availability, "sold out" toggle (FR-024, FR-025) — #35 (API and the `ItemAvailabilityChanged` event; the WebSocket push comes in M5)
- [x] **B:** Restaurants create/edit; branch edit and deactivate (FR-011–FR-013) — #29 (API; the restaurant and branch settings pages: #38)
- [x] **B:** Invitations: issue, resend, revoke, accept with the BR-036 lifecycle and its required tests (FR-074, UC-10) — #31 (API; the invitation page and the Invitations tab: #38)
- [x] **B:** Staff list, role and branch assignment, deactivate, credential reset (FR-015–FR-018, FR-075) — #32 (API; the staff page with members and reset links: #38)
- [x] **B:** Password change and forced change on first login (FR-071) — #30 (API; the change-password, forced-change and reset-link pages: #38)
- [x] **B:** Tenant and branch settings (FR-072, FR-073) — #29 (API; the business and branch settings pages: #38)
## M3 — Tables, QR and public menu (B)
 
- [ ] Tables CRUD, QR token generation and regeneration (FR-027–FR-031, FR-081)
- [ ] QR PNG download and printable sheet (FR-080)
- [ ] Public menu by QR token, mobile-first UI (FR-026, FR-043, FR-044)
- [ ] Rate limiting on public endpoints (NFR-029)
**Wireframe the POS, kitchen display and QR cart before M4.**
 
## M4 — Ordering core (A, with B on the UI)
 
Decide first: **AD-21** default tax and service-charge rates (confirm with an accountant); **AD-22** whether cashiers may apply limited discounts.
 
- [ ] Pricing service with unit tests for BR-026 (discounts, service charge, tax, rounding)
- [ ] Order numbering with the counter table (ADR-08, BR-033)
- [ ] Order state machine with transition tests (BR-011, ADR-10)
- [ ] POS order creation with idempotency (FR-032–FR-038, FR-085, UC-03)
- [ ] QR cart and order submission, tracking page (FR-045–FR-049, FR-086, UC-04)
- [ ] Accept/reject QR orders (FR-082, FR-083, UC-05)
- [ ] Order history, search and filters (FR-039, FR-040)
- [ ] Cancellation and discounts (FR-041, FR-084, BR-022, BR-029)
- [ ] Modifier validation (BR-030) with the malicious-request test list, through both POS and public QR endpoints
## M5 — Kitchen and real time (B)
 
- [ ] STOMP config, CONNECT auth and SUBSCRIBE authorization (ADR-04, Section 5.3)
- [ ] After-commit event publisher for order events
- [ ] Kitchen display with status updates, sound alert, connection indicator (FR-050–FR-055)
- [ ] POS live order list; reconnect and refetch
- [ ] Printable kitchen ticket (FR-087)
## M6 — Payments (A)
 
- [ ] Record cash and card payments, change calculation (FR-056–FR-060, FR-090, UC-07)
- [ ] Payment status derivation (BR-024, BR-025) with tests
- [ ] Refunds and voids with row locking and the BR-023 test list, including concurrent refunds (FR-089, FR-091, UC-08)
- [ ] Payment summary on the order (FR-088)
## M7 — Reports, audit and platform admin (split)
 
- [ ] **A:** Dashboard, sales, order, payment-method and top-item reports; CSV export (FR-061–FR-065, FR-092, FR-093)
- [ ] **B:** Audit logging across modules and the audit viewer (FR-068, FR-094)
- [ ] **B:** Platform admin tenant list and suspension (FR-095, FR-096, UC-11)
## M8 — Hardening and pilot
 
Decide first: **AD-15** uptime target; **AD-19** hosting provider and region; **AD-23** data retention and tenant data export.
 
- [ ] Run SRS Section 10 acceptance criteria end to end
- [ ] Security review against NFR-001–NFR-008 and NFR-029–NFR-030
- [ ] Performance check against NFR-009 and NFR-010 (API response times, real-time event latency)
- [ ] Deployment, backups and restore test (NFR-015)
- [ ] Pilot with one real restaurant
 