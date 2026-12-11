# Software Requirements Specification (SRS)
## Serveflow — Multi-Tenant Restaurant Management SaaS

**Document Version:** 1.3
**Status:** Baseline for implementation
**Date:** 15 November 2026
**Project Type:** Web-based Software as a Service (SaaS)

---

## 0. Document Control

### 0.1 Revision History

| Version | Date | Summary |
|---|---|---|
| 1.3 | 15 Nov 2026 | Review fixes (Flyway V2): order items, modifiers and refunds bound to the right restaurant/order in the database; BR-023 and BR-030 split into database vs service rules with required tests; invitation lifecycle (BR-036) |
| 1.2 | 15 Nov 2026 | Stack versions pinned (Spring Boot 4.1, Java 21, Next.js 16); same-restaurant integrity moved into the database; `all_branches` on invitations; schema implemented as Flyway V1 |
| 1.1 | 15 Nov 2026 | Closed gaps between SRS and ERD; resolved most open decisions; added architecture decisions, permission matrix, modifiers, invitations, refunds, audit log, customer order tracking and updated ERD |
| 1.0 | 15 Nov 2026 | Initial draft |

### 0.2 Summary of Changes in v1.1

**Data model gaps closed**

1. `orders.table_id` added, so dine-in QR orders reference their table (BR-008, FR-048).
2. Tenant `currency_code` and `timezone`, and branch `code`, `timezone`, `email`, tax and service-charge rates and QR settings added (FR-010, FR-013, AD-11).
3. `audit_logs` table added (FR-068).
4. Service charge added to orders; tax and service-charge rates are snapshotted on each order.
5. Platform administrator modelled as `users.platform_role` (SUPER_ADMIN is not a tenant role).
6. Unique constraint `(branch_id, order_number)` and a `branch_order_counters` table for safe number generation (BR-014).
7. `orders.payment_status` and `orders.paid_amount` added (UC-06).
8. Composite tenant foreign keys specified for database-level tenant isolation (BR-001).
9. New tables: `refresh_tokens`, `user_invitations`, `branch_order_counters`, `audit_logs`.
10. `tenant_id` added to `branch_memberships`; `display_order` and `is_active` added to modifier tables; idempotency keys, optimistic-lock `version`, lifecycle timestamps and a public tracking token added to `orders`.

**Requirements changes**

- Existing requirement IDs are unchanged so test cases stay valid. New requirements continue from FR-069, BR-019 and NFR-029.
- FR-057/FR-058 revised: payment records use `SUCCESS | FAILED | VOIDED`; refunds are separate records; the order carries a derived payment status.
- BR-011 revised with an explicit transition table.
- Modifiers (already in the ERD) are now in MVP scope with functional requirements.
- Section 11 open decisions resolved; the remaining ones are listed in 11.2.

---

## 1. Introduction

### 1.1 Purpose

This document defines the functional and non-functional requirements for Serveflow, a multi-tenant Restaurant Management SaaS platform.

The system allows restaurant businesses to manage their operations through a centralized platform: restaurant administration, menu management, point-of-sale (POS) operations, customer QR ordering, kitchen order management, payment recording and basic reporting.

This SRS is the common reference for:

- Developers implementing the system.
- Team members designing the database and APIs.
- Testers preparing test cases.
- Project stakeholders reviewing system functionality.

### 1.2 Product Scope

Serveflow is a web-based platform where multiple restaurant businesses use the same application while keeping their data isolated.

The system supports:

- Restaurant businesses and their branches.
- Users, roles, invitations and branch-level access.
- Menu categories, items and modifiers (sizes, add-ons, options).
- Branch-specific item prices and availability.
- Dining tables and QR codes.
- Customer orders through POS and QR ordering.
- Order acceptance and processing through a kitchen display.
- Payment and refund recording (cash and external card terminal).
- Basic operational and sales reports.
- Real-time order notifications and status updates.
- Platform-level tenant administration.

Advanced accounting, inventory, subscription billing, online payment gateways, reservations and delivery are outside the MVP.

### 1.3 Definitions

| Term | Description |
|---|---|
| SaaS | Software as a Service |
| Tenant | A restaurant business account using the platform |
| Restaurant | A business or brand owned by a tenant |
| Branch | A physical restaurant outlet |
| POS | Point of Sale interface used by staff to create and manage orders |
| QR Ordering | Customer ordering through a menu opened by scanning a table QR code |
| Kitchen Display (KDS) | Interface used by kitchen staff to view and process orders |
| KOT | Kitchen Order Ticket — printed or displayed ticket for the kitchen |
| Modifier | An option attached to a menu item (e.g. size, extra cheese) that may change its price |
| Tenant Isolation | Ensuring one tenant cannot access another tenant's data |
| Business Date | The calendar date of an order in the branch's timezone, used for numbering and reports |
| Snapshot | A copy of a value (name, price, rate) stored on the order at creation time |
| Idempotency Key | A client-generated key that makes a repeated request produce the same single result |
| MVP | Minimum Viable Product |

### 1.4 Intended Users

The project development team, project supervisor, testers and other stakeholders involved in developing and evaluating the system.

### 1.5 References

- Competitive reference: OrderNow (ordernow.lk) product review, 29 Oct 2026. Serveflow's MVP is broadly comparable to OrderNow's Pro tier, with a stronger multi-restaurant, multi-branch model.
- Database design: Section 8 of this document and `erd.mmd`.

---

## 2. Overall Description

### 2.1 Product Perspective

The platform is a centralized, multi-tenant web application. Multiple restaurant businesses share the same application and backend infrastructure. Each tenant has its own restaurants, branches, users, menus, orders and records.

Organizational hierarchy: **Tenant → Restaurant → Branch**

- Tenant A
  - Burger House
    - Colombo Branch
    - Kandy Branch
  - Pizza Palace
    - Galle Branch

The system uses one shared PostgreSQL database and schema, with a `tenant_id` on every tenant-owned row.

### 2.2 Product Architecture

| Layer | Technology |
|---|---|
| Frontend | Next.js 16 (App Router), React 19, TypeScript |
| UI Styling | Tailwind CSS 4 |
| Backend | Spring Boot 4.1, Java 21 |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Authentication | Spring Security, JWT access tokens, rotating refresh tokens |
| API Communication | REST (JSON), OpenAPI documented |
| Real-time Communication | WebSocket with STOMP (Spring messaging) |
| Database Migration | Flyway |
| File Storage | S3-compatible object storage for menu images and logos |
| Rate Limiting | Bucket4j (or equivalent) on public endpoints |

The backend is a **modular monolith**: one deployable application, split into modules by business responsibility.

| Module | Responsibility |
|---|---|
| `identity` | Users, login, tokens, password management |
| `tenancy` | Tenants, restaurants, branches, memberships, staff invitations, tenant context |
| `platform` | SUPER_ADMIN tenant administration |
| `menu` | Categories, items, modifiers, branch overrides, public menu |
| `tables` | Dining tables, QR tokens, QR resolution |
| `ordering` | Order creation, pricing, numbering, lifecycle, cancellation |
| `kitchen` | Kitchen queries and preparation status updates |
| `payments` | Payments, refunds, payment status derivation |
| `reporting` | Dashboard and report queries |
| `audit` | Audit log writing and viewing |
| `notification` | WebSocket event publication |

Modules communicate through public service interfaces and domain events, not by reaching into each other's repositories. Spring Modulith may be used to verify these boundaries in tests.

Staff invitations (FR-074) live in `tenancy`, not `identity`: accepting one creates a membership, and `tenancy` already depends on `identity`'s public API, while `identity` must not depend on `tenancy`. They reach users only through `identity.api.UserAccounts`.

### 2.3 Architecture Decisions

| ID | Decision | Rationale |
|---|---|---|
| ADR-01 | **Shared database, shared schema, `tenant_id` on every tenant-owned table.** Child tables use composite foreign keys such as `(tenant_id, branch_id) → branches(tenant_id, id)`. Every repository query is tenant-scoped. PostgreSQL Row-Level Security is a later defence-in-depth option. | Cheapest to run and scale for many small tenants; composite FKs make cross-tenant references impossible at the database level, not only in code. |
| ADR-02 | **Tenant context in the URL path**: `/api/v1/tenants/{tenantId}/...`. A request interceptor (a Spring MVC `HandlerInterceptor`, after authentication) resolves the caller's membership for that tenant on every request and rejects the request if there is none; services read the tenant only from the resulting tenant context. | Users can belong to several tenants (BR-003); a path parameter is explicit, cacheable and easy to test. The JWT identifies the user only. |
| ADR-03 | **Short-lived access JWT (15 min) + opaque refresh token** in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie, stored hashed and rotated on each use. Reuse of a rotated token revokes the whole token family. | Meets NFR-006. Roles and statuses are read from the database (with a short cache), so deactivating a user or tenant takes effect within the cache window rather than at token expiry. Implementation: HS256 JWT with only `sub`, `iss`, `iat`, `exp`, `jti`; cookie `sf_refresh` with `Path=/api/v1/auth`, 256-bit value stored as SHA-256. `Secure` is configurable only so local HTTP development works. Two simultaneous refreshes with one token count as reuse, so clients must serialise refreshes (one in flight across tabs). |
| ADR-04 | **STOMP over WebSocket for staff interfaces.** JWT is validated on `CONNECT`; every `SUBSCRIBE` is authorized against tenant and branch. Events are published only **after the database transaction commits**. Payloads carry identifiers; clients re-fetch via REST. | Prevents events for rolled-back orders and keeps REST authoritative (Section 5.3). |
| ADR-05 | **Customers track order status by polling** a public endpoint every 10–15 seconds using the order's unguessable `public_token`. | Keeps the anonymous attack surface off the WebSocket broker in the MVP. Can move to a public topic later. |
| ADR-06 | **Money as `NUMERIC(12,2)`** in PostgreSQL and `BigDecimal` in Java, rounding `HALF_UP` to 2 decimal places per calculated component. Rates are `NUMERIC(5,4)`. **One currency per tenant.** | Exact arithmetic (NFR-027); multi-currency per tenant is not needed for the initial market. |
| ADR-07 | **All timestamps as `timestamptz` in UTC.** Each order also stores a `business_date` computed in the branch timezone. Reports group by `business_date`. | Correct daily totals for late-night service and multiple timezones (BR-017). |
| ADR-08 | **Order numbers from a per-branch, per-day counter row**, incremented with a row lock (`INSERT ... ON CONFLICT DO UPDATE ... RETURNING`). Format `YYMMDD-NNN` (e.g. `261115-042`). | Gap-tolerant, short for staff to call out, unique per branch (BR-014) and safe under concurrent orders. |
| ADR-09 | **Idempotency keys** on order submission and payment recording (`Idempotency-Key` header, unique per branch). A repeated key returns the original result. | Prevents duplicate orders and double-charged payments from retries and double-taps on mobile networks. |
| ADR-10 | **Optimistic locking** (`version` column) on orders, and an explicit state machine for status transitions. | Two staff acting on one order at once cannot silently overwrite each other; the second gets HTTP 409. |
| ADR-11 | **Images in object storage** via pre-signed upload URLs; the database stores only the URL or key. | Keeps binary data out of PostgreSQL and the API server. |
| ADR-12 | **No physical deletion of business records.** Deactivation uses `status` / `is_active`. | BR-016; referenced history stays valid. |
| ADR-13 | **Errors as RFC 9457 Problem Details** (`application/problem+json`) with a stable `code` field. | Consistent responses (Section 5.2), no stack traces leaked (NFR-013). |

### 2.4 User Classes and Roles

#### 2.4.1 Platform Administrator (SUPER_ADMIN)

Manages the SaaS platform, not a restaurant. Stored as `users.platform_role = SUPER_ADMIN`, independent of tenant memberships.

- View tenant accounts and summary information.
- Activate or suspend tenant accounts.
- Monitor platform-level information.
- Manage platform-level settings.

A SUPER_ADMIN has no access to a tenant's operational data (orders, payments, menus) unless also a member of that tenant.

#### 2.4.2 Restaurant Owner (OWNER)

Manages the tenant's business. Always has access to all branches of the tenant.

- Manage tenant settings, restaurants and branches.
- Manage users, invitations and roles.
- Manage menus, modifiers and availability.
- Apply discounts, cancel orders and record refunds.
- View all reports and the audit log.

#### 2.4.3 Manager (MANAGER)

Handles day-to-day operations for assigned branches (or all branches if granted).

- Manage menus, categories and modifiers.
- Manage dining tables and QR codes.
- Manage branch-specific availability and prices.
- Accept, reject, monitor and cancel orders.
- Apply discounts and record refunds.
- View branch-level reports.
- Invite CASHIER and KITCHEN_STAFF users to their branches.

#### 2.4.4 Cashier (CASHIER)

Handles POS operations at assigned branches.

- Create POS orders.
- Accept or reject incoming QR orders.
- Record payments.
- Mark ready orders as completed.
- Cancel orders within the limits of BR-022.

#### 2.4.5 Kitchen Staff (KITCHEN_STAFF)

Handles food preparation at assigned branches.

- View accepted orders on the kitchen display.
- Move orders through PREPARING and READY.
- View item details, modifiers and special instructions.
- Print kitchen tickets.

#### 2.4.6 Customer

Uses the public ordering interface as a guest; no account is required in the MVP.

- View a branch menu through a table QR code.
- Select items, modifiers and quantities, and add special instructions.
- Optionally enter a name and phone number.
- Submit an order and track its status.

### 2.5 Permission Matrix

✓ = allowed. "Branch" = only within assigned branches. All rules are enforced by the backend.

| Capability | OWNER | MANAGER | CASHIER | KITCHEN_STAFF |
|---|---|---|---|---|
| Edit tenant settings | ✓ | — | — | — |
| Create/edit restaurants and branches | ✓ | — | — | — |
| Edit branch operational settings (tax, service charge, QR) | ✓ | Branch | — | — |
| Invite/manage OWNER or MANAGER | ✓ | — | — | — |
| Invite/manage CASHIER, KITCHEN_STAFF | ✓ | Branch | — | — |
| Manage categories, items, modifiers | ✓ | ✓ | — | — |
| Branch price and availability | ✓ | Branch | — | — |
| Toggle item availability ("sold out") | ✓ | Branch | Branch | Branch |
| Manage tables and QR codes | ✓ | Branch | — | — |
| Create POS order | ✓ | Branch | Branch | — |
| Accept/reject QR order | ✓ | Branch | Branch | — |
| Move order to PREPARING / READY | ✓ | Branch | — | Branch |
| Mark order COMPLETED | ✓ | Branch | Branch | — |
| Apply discount | ✓ | Branch | — | — |
| Cancel order | ✓ | Branch | Branch (BR-022) | — |
| Record payment | ✓ | Branch | Branch | — |
| Void payment / record refund | ✓ | Branch | — | — |
| View orders and payments | ✓ | Branch | Branch | Branch (kitchen view) |
| View reports | ✓ | Branch | — | — |
| View audit log | ✓ | — | — | — |

**Restaurant-level resources (decision D3).** Categories, items and modifiers belong to a restaurant, not a branch. A MANAGER with all branches may manage every restaurant of the tenant; a MANAGER restricted to branches may manage a restaurant only if at least one of their branches (in any status) belongs to it, otherwise `RESTAURANT_FORBIDDEN`. The check is `TenantAccess.requireRestaurant`, after the role check; another tenant's restaurant is `RESTAURANT_NOT_FOUND`, never 403.

### 2.6 Operating Environment

The system runs in current versions of Chrome, Edge, Firefox and Safari (including iOS Safari and Android Chrome) on desktops, laptops, tablets and phones.

- The customer ordering interface is optimized for mobile use.
- The kitchen display is optimized for a landscape tablet or wall-mounted screen.
- An active internet connection is required; offline operation is not supported in the MVP.

### 2.7 Design and Implementation Constraints

1. Separate Next.js frontend and Spring Boot backend.
2. PostgreSQL is the primary relational database.
3. Tenant data must remain isolated (ADR-01, ADR-02).
4. Backend authorization enforces role and branch permissions.
5. REST APIs for normal CRUD and business operations.
6. WebSockets for real-time staff notifications.
7. Modular monolith, not microservices, for the initial version.
8. Monetary values use decimal types, never floating point.
9. All schema changes go through Flyway migrations.
10. Secrets are supplied through environment variables or a secret manager, never source control.

---

## 3. System Features and Functional Requirements

"Shall" denotes a mandatory MVP requirement; "should" denotes a desirable requirement that may slip to a later release.

### 3.1 Authentication and Authorization

**FR-001 – User Login** — The system shall allow registered users to log in using their email address and password.

**FR-002 – User Logout** — The system shall allow authenticated users to log out, revoking their refresh token.

**FR-003 – Authentication Validation** — The system shall validate user credentials before granting access to protected resources.

**FR-004 – Role-Based Access Control** — The system shall restrict functionality according to the user's role within the active tenant (Section 2.5).

**FR-005 – Tenant-Level Access Control** — The system shall ensure users can access only tenants in which they hold an active membership.

**FR-006 – Branch-Level Access Control** — The system shall restrict branch-specific operations to the user's assigned branches unless the membership grants all branches.

**FR-007 – Unauthorized Access Prevention** — The backend shall reject requests when the user lacks the necessary permissions (HTTP 403), and shall return HTTP 404 for resources belonging to other tenants so their existence is not revealed.

**FR-008 – User Account Status** — The system shall prevent inactive users, inactive memberships and users of suspended tenants from accessing protected functionality.

**FR-069 – Session Renewal** — The system shall renew short-lived access tokens using a rotating refresh token, and shall revoke the token family if a rotated refresh token is reused.

**FR-070 – Active Tenant Selection** — After login, a user with multiple memberships shall be able to choose the tenant to work in and switch tenants without logging in again.

**FR-071 – Password Change** — Users shall be able to change their own password. Users flagged `must_change_password` shall be required to change it at next login. Login still succeeds for a flagged user, but every tenant-scoped request returns `PASSWORD_CHANGE_REQUIRED` until the password is changed (Section 5.2). A change ends every other session of the user (ADR-03).

### 3.2 Tenant and Restaurant Management

**FR-009 – Tenant Registration** — The system shall allow a new restaurant business to self-register, creating the user, the tenant and an OWNER membership in one transaction.

**FR-010 – Tenant Management** — The system shall maintain tenant name, unique slug, status, timezone and currency.

**FR-011 – Restaurant Creation** — The system shall allow a tenant to create and manage one or more restaurants.

**FR-012 – Branch Creation** — The system shall allow a restaurant to create and manage multiple branches.

**FR-013 – Branch Information** — The system shall store branch name, branch code (unique within the tenant), address, contact details, timezone and status.

**FR-014 – Tenant Activation** — The platform administrator shall be able to activate or suspend tenant accounts.

**FR-072 – Tenant Settings** — The OWNER shall be able to update the tenant name, default timezone and currency. Currency shall not change once the tenant has orders.

**FR-073 – Branch Operational Settings** — Authorized users shall be able to configure, per branch: service-charge rate, tax rate, whether QR ordering is enabled, and whether QR orders are accepted automatically.

### 3.3 User and Staff Management

**FR-015 – User Creation** — Authorized users shall be able to add staff by invitation (FR-074).

**FR-016 – Role Assignment** — Authorized users shall be able to assign supported roles, within the limits of Section 2.5.

**FR-017 – Branch Assignment** — Authorized users shall be able to assign staff to permitted branches.

**FR-018 – User Management** — Authorized users shall be able to view, update, activate or deactivate staff memberships.

**FR-019 – Membership Management** — The system shall support a user holding memberships in multiple tenants with different roles.

**FR-074 – Staff Invitation** — The system shall generate a single-use invitation link (valid 72 hours) for a given email, role and branch set, following the lifecycle in BR-036. The link shall be shown to the inviter to copy and share (e.g. by WhatsApp) and should also be emailed when email delivery is configured. Opening the link lets the invitee set a password or, if the email already has an account, join the tenant after logging in.

*Implementation notes (issue #31).* Who may invite which role into which branches follows Section 2.5 (a MANAGER may grant all branches only if their own membership has them). The link (`inviteUrl`) appears only in the issue and resend responses; the token is stored hashed, so to get a new link the inviter resends. `POST /invitations/{token}/accept` works with or without an access token: without one, it creates the account from the body (`fullName`, `password`, optional `phone`), and is refused with `ACCOUNT_EXISTS_LOGIN_REQUIRED` if the email already has an account; with one, the logged-in user, whose email must match the invitation's, joins, and the body is ignored. A user whose membership in the tenant is `INACTIVE` is reactivated with the invited role and branches (decision D9). Accepting never logs anyone in. Links are built from `FRONTEND_BASE_URL`; until email delivery is configured (D8), the system only logs that an invitation was issued, never the link.

**FR-075 – Staff Credential Reset** — An OWNER or MANAGER shall be able to issue a password-reset link for staff they are permitted to manage. A link is single-use and valid for 24 hours; issuing a new link revokes the user's earlier unused ones. Only the SHA-256 hash of the link's token is stored. Setting a password with the link ends every session of the user and does not log them in.

*Implementation notes (issue #32: FR-016–FR-019, FR-075).* Members are managed under `/tenants/{tenantId}/members`. Who may see and change whom follows Section 2.5: an OWNER manages every member; a MANAGER only CASHIER and KITCHEN_STAFF members whose branches all lie within the manager's own (an all-branches member only if the manager has all branches), checked on the member both before and after the change. Nobody changes their own membership or issues a reset link for themselves (`CANNOT_MODIFY_SELF`; a user changes their own password with `POST /me/password`). **Last owner:** a tenant always keeps at least one `ACTIVE` OWNER. Because two owners could demote or deactivate each other at the same moment, a change that could remove an active owner first locks the tenant's active OWNER memberships (in id order, so concurrent requests cannot deadlock), applies the change, counts again, and is refused with `LAST_OWNER` if none would remain. Deactivating a membership takes effect on the member's next request (the tenant context is read on every request), leaves their other tenants and their sessions untouched, and reactivation requires an `ACTIVE` user account. **Reset links:** the target's membership and user account must be `ACTIVE`, and the user must not belong to any other tenant, in any status (`USER_IN_MULTIPLE_TENANTS`): the new password would also open those tenants, so a reset in one tenant must not be able to take over the account in another. The link (`resetUrl`, `{FRONTEND_BASE_URL}/reset-password/{token}`) is shown once, in the `201` response only (`Cache-Control: no-store`); it is never stored, logged or put in an audit entry.

### 3.4 Menu Category, Item and Modifier Management

**FR-020 – Category Creation** — Authorized users shall be able to create menu categories for a restaurant.

**FR-021 – Category Management** — Authorized users shall be able to update, deactivate and reorder categories.

**FR-022 – Menu Item Creation** — Authorized users shall be able to create menu items with name, description, category, base price, image, display order and active status.

**FR-023 – Menu Item Management** — Authorized users shall be able to update and deactivate menu items.

*Implementation notes (issue #33: FR-020–FR-023).* Categories and items live under `/tenants/{tenantId}/restaurants/{rid}` and are managed by OWNER and MANAGER within the restaurant rule of Section 2.5 (decision D3). The tenant comes from the path and the restaurant from the URL, never from a body; an item's `categoryId` must be a category of the same restaurant (BR-005, 422 `CATEGORY_NOT_FOUND`), which `fk_menu_items_category` also enforces. **Category order:** a new category is appended (highest `displayOrder` in the restaurant + 1); `PUT …/categories/order` takes every category id of the restaurant, inactive ones included, each once, and sets orders 1..n, locking the restaurant's category rows so two reorders never mix. Categories are listed by `displayOrder`, name, id. Names need not be unique (the schema has no unique constraint). **Item order:** without `displayOrder` a new item, or an item moved to another category, goes to the end of that category; other items are never shifted. **Prices:** `basePrice` is 0 or more with at most two decimals and is never rounded (ADR-06); it is always returned with two decimals. A real price change writes a `PRICE_CHANGED` audit entry with the old and new price (FR-068); no other menu action is audited, because FR-068's "availability changes" are the branch availability of FR-024. **Image URL:** until image upload (ADR-11) exists, `imageUrl` accepts only `null` (`INVALID_IMAGE_URL` otherwise). Nothing is deleted (ADR-12): categories and items are deactivated; deactivating a category leaves its items' own `isActive` unchanged, and the public menu (FR-026) hides items of inactive categories. An inactive restaurant's menu can still be read and edited.

**FR-024 – Branch-Specific Item Availability** — The system shall allow menu items to be enabled or disabled per branch, including quick "sold out" toggling during service.

**FR-025 – Branch-Specific Pricing** — The system shall allow a branch to set a price that overrides the item's base price.

*Implementation notes (issue #35: FR-024, FR-025).* A branch's menu lives under `/tenants/{tenantId}/branches/{bid}/menu-items`. Any member who may use the branch reads it; OWNER and MANAGER (within BR-004) set prices with the full `PUT …/menu-items/{itemId}`; OWNER, MANAGER, CASHIER and KITCHEN_STAFF of the branch toggle "sold out" with `PUT …/menu-items/{itemId}/availability`, which never touches the price (Section 2.5). The role is checked before the branch. The branch's restaurant comes from the tenancy module (`TenantAccess.requireBranchRef`), never from a request; an item of another restaurant, even of the same tenant, is `ITEM_NOT_FOUND` (BR-006), and `fk_branch_menu_items_branch` and `fk_branch_menu_items_item` refuse such a pair in the database too. **No row means available at the base price** (BR-006): the list returns every item of the branch's restaurant, inactive ones included, with `priceOverride` (null when none), `effectivePrice` (the override, else the base price) and `isAvailable`. **Full replacement:** the price PUT needs both `priceOverride` and `isAvailable`; `"priceOverride": null` means the base price and keeps the row; a missing key is `VALIDATION_FAILED`, so a client cannot clear a price by leaving it out. `priceOverride` follows the rules of `basePrice` (0 or more, at most two decimals, never rounded, ADR-06) and applies to new orders only (BR-009). Both PUTs create the row when it is missing and update it otherwise, and return `200`; the row is locked (`FOR UPDATE`), and a missing one is inserted with `ON CONFLICT DO NOTHING` first, so simultaneous first writes never fail. A request that changes nothing still creates a missing row with the defaults, but writes no audit entry, publishes no event and leaves `updated_at` unchanged. **Sold out stays until someone switches it back** (decision D1); there is no scheduled reset. A real override change writes `PRICE_CHANGED` and a real availability change `AVAILABILITY_CHANGED` (FR-068), both with entity type `BRANCH_MENU_ITEM`, the tenant, restaurant, branch and item, and the old and new value; `PRICE_CHANGED` also has `"scope": "BRANCH_OVERRIDE"`, and an absent override is an absent `oldPriceOverride` or `newPriceOverride` key. A real availability change also publishes `ItemAvailabilityChanged` (Section 5.3). An inactive branch or item can still be read and edited (ADR-12).

**FR-026 – Public Menu Display** — The system shall show customers only active categories and items that are available at the selected branch, with branch prices.

**FR-076 – Modifier Group Management** — Authorized users shall be able to create, update, reorder and deactivate modifier groups for a restaurant, each with minimum and maximum selections (e.g. "Size", min 1, max 1).

**FR-077 – Modifier Option Management** — Authorized users shall be able to manage options within a group, each with a name and an additional price (which may be zero).

**FR-078 – Item Modifier Assignment** — Authorized users shall be able to attach modifier groups to menu items and order them.

*Implementation notes (issue #34: FR-076–FR-078).* Modifier groups live under `/tenants/{tenantId}/restaurants/{rid}/modifier-groups` and are managed by OWNER and MANAGER within the restaurant rule of Section 2.5 (decision D3). A group is created with its options in one request; the order of `options` becomes their `displayOrder` 1..n, and an option added later goes to the end. `minSelections` is 0 or more, `maxSelections` 1 or more, and min may not exceed max (`ck_modifier_groups_selections`); a PATCH checks the resulting pair, and the error is on `maxSelections`. **Enough options:** a group always has at least `minSelections` active options, whether or not the group itself is active, otherwise no customer could order an item that uses it. Creating such a group, raising its minimum, or deactivating an option it needs is refused with `GROUP_MIN_EXCEEDS_OPTIONS` and nothing changes; an empty `options` list is allowed only with `minSelections` 0. Every change to a group or one of its options first locks the group row, so two simultaneous deactivations cannot both pass. No rule ties `maxSelections` to the number of options. **Order (decision D2):** groups have no order of their own; the "reorder" of FR-076 is the per-item order of FR-078 (`item_modifier_groups.display_order`), and the group list is sorted by name (ignoring case), then id. Options are ordered within their group with `PUT …/options/order`. **Assignment:** `PUT …/items/{iid}/modifier-groups` replaces the item's list in the order given. Every id must be a group of the same restaurant (BR-005, 422 `MODIFIER_GROUP_NOT_FOUND`), which `fk_item_modifier_groups_group` also enforces; inactive groups may be attached. The same id twice is `VALIDATION_FAILED` (400), as for other id lists in a body; the two reorders keep `INVALID_ORDER`. The replacement locks the item row, so two requests at once end in one of the two lists, and it leaves the item's `updatedAt` unchanged. Detaching removes only the link; orders already placed keep their modifier rows (BR-030). **Other rules:** names need not be unique (the schema has no unique constraint). An option belongs to one group for its whole life. Nothing is deleted (ADR-12). `additionalPrice` follows the rules of `basePrice` (0 or more, at most two decimals, never rounded, ADR-06) and applies to new orders only (BR-009). A real change writes a `PRICE_CHANGED` audit entry with the group, option, old and new price (FR-068); nothing else here is audited. Checking selections at order time (FR-079, BR-030) comes with order creation.

**FR-079 – Modifier Selection Validation** — The backend shall reject order items whose selected options do not belong to the item's groups or violate a group's minimum or maximum.

### 3.5 Dining Table and QR Code Management

**FR-027 – Table Creation** — Authorized users shall be able to create dining tables for a branch.

**FR-028 – Table Management** — Authorized users shall be able to update or deactivate tables.

**FR-029 – QR Code Generation** — The system shall generate a unique QR code for each table, encoding a URL containing the table's random QR token.

**FR-030 – QR Code Identification** — When a customer scans a table QR code, the system shall identify the branch and table.

**FR-031 – Invalid QR Handling** — The system shall reject invalid, inactive or unrecognized QR tokens, and QR tokens for branches with QR ordering disabled or tenants that are suspended, with a customer-friendly message.

**FR-080 – QR Code Download and Print** — Authorized users shall be able to download each table's QR code as PNG and print a sheet of all branch QR codes labelled with table numbers.

**FR-081 – QR Token Regeneration** — Authorized users shall be able to regenerate a table's QR token, which immediately invalidates the old code.

### 3.6 Order Management

**FR-032 – Order Creation** — Authorized users shall be able to create orders through the POS interface.

**FR-033 – Order Item Selection** — The system shall allow users to add menu items, modifiers, quantities and special instructions to an order.

**FR-034 – Order Type Selection** — The system shall support the order types `DINE_IN`, `TAKEAWAY` and `PICKUP`.

**FR-035 – Order Source Identification** — The system shall record whether an order came from `POS` or `QR`.

**FR-036 – Order Total Calculation** — The system shall calculate subtotal, discount, service charge, tax and total according to BR-026.

**FR-037 – Order Number Generation** — The system shall generate an order number unique within the branch (BR-033).

**FR-038 – Order Details** — The system shall maintain branch, table (if any), order type, source, items, modifiers, quantities, prices, rates, totals, timestamps, order status and payment status.

**FR-039 – Order History** — Authorized users shall be able to view previous orders for their permitted tenant and branches.

**FR-040 – Order Search and Filtering** — Users shall be able to search and filter orders by order number, business date range, status, payment status, order type, source and table, with pagination.

**FR-041 – Order Cancellation** — Authorized users shall be able to cancel orders according to BR-022, with a mandatory reason.

**FR-042 – Historical Order Information** — The system shall store item names, modifier names, prices and rates as order-time snapshots.

**FR-082 – QR Order Acceptance** — Authorized staff shall be able to accept a `NEW` QR order, which sends it to the kitchen.

**FR-083 – QR Order Rejection** — Authorized staff shall be able to reject a `NEW` QR order with a reason; the order becomes `CANCELLED` and the customer sees the rejection on the tracking page.

**FR-084 – Order-Level Discount** — An OWNER or MANAGER shall be able to apply a fixed-amount or percentage discount to an unpaid order, with a mandatory reason. The discount shall not exceed the subtotal.

**FR-085 – Duplicate Submission Protection** — Order creation and payment recording shall accept an idempotency key; a repeated key within 24 hours shall return the original result without creating a second record.

### 3.7 Customer QR Ordering

**FR-043 – QR Menu Access** — Customers shall be able to open the correct branch menu by scanning a valid QR code.

**FR-044 – Menu Browsing** — Customers shall be able to browse available categories and items, including images, descriptions and prices.

**FR-045 – Cart Management** — Customers shall be able to add, remove and update item quantities and modifier selections in their cart. The cart is held in the browser until submission.

**FR-046 – Special Instructions** — Customers shall be able to add special instructions per item.

**FR-047 – Order Submission** — Customers shall be able to submit an order through the QR interface, optionally with a name and phone number.

**FR-048 – Table Association** — QR orders shall be `DINE_IN` and associated with the table identified by the QR token.

**FR-049 – Order Confirmation** — After a valid submission, the system shall show the order number and a tracking link.

**FR-086 – Customer Order Tracking** — Customers shall be able to view the current status of their order through the tracking link (using the order's public token) without logging in. The page shall show status, items and total, and no staff or other-order information.

### 3.8 Kitchen Order Management

**FR-050 – Incoming Order Display** — The kitchen display shall show orders for the user's branch in `ACCEPTED`, `PREPARING` and `READY` status (BR-034).

**FR-051 – Order Details Display** — The kitchen display shall show order number, type, table, elapsed time, items, quantities, modifiers and special instructions.

**FR-052 – Order Status Updates** — Kitchen staff shall be able to move orders from `ACCEPTED` to `PREPARING` and from `PREPARING` to `READY`.

**FR-053 – Ready Notification** — Marking an order `READY` shall notify the POS interface of that branch.

**FR-054 – Real-Time Updates** — The system shall notify connected, authorized staff interfaces when order events occur (Section 5.3).

**FR-055 – Kitchen Order Filtering** — Kitchen staff shall be able to filter orders by status.

**FR-087 – Kitchen Ticket Printing (should)** — Staff should be able to print a kitchen ticket for an order from the browser, formatted for 80 mm thermal paper.

### 3.9 Payment Management

**FR-056 – Payment Recording** — Authorized users shall be able to record payments against orders.

**FR-057 – Payment Method** — The system shall support `CASH` and `CARD`. Card payments are processed on an external terminal and recorded with an optional terminal reference.

**FR-058 – Payment Record Status** — Each payment record shall have status `SUCCESS`, `FAILED` or `VOIDED`. Each order shall have a derived payment status: `UNPAID`, `PARTIALLY_PAID`, `PAID`, `PARTIALLY_REFUNDED` or `REFUNDED` (BR-024).

**FR-059 – Multiple Payments** — The system shall support multiple payment records for one order (split and partial payments).

**FR-060 – Payment History** — Authorized users shall be able to view all payment and refund records for an order.

**FR-088 – Payment Summary** — The order view shall show total, amount paid, amount refunded and outstanding balance.

**FR-089 – Refund Recording** — An OWNER or MANAGER shall be able to record a full or partial refund against a successful payment, with a mandatory reason (BR-023).

**FR-090 – Cash Change Calculation** — For cash payments the cashier may enter the amount tendered; the system shall record the applied amount and calculate the change.

**FR-091 – Payment Voiding** — An OWNER or MANAGER shall be able to void a payment recorded in error, with a reason. Voided payments are excluded from totals but kept for audit.

### 3.10 Reports and Dashboard

**FR-061 – Dashboard Summary** — The system shall provide a dashboard for the current business date: order count, gross sales, net sales, open orders, average order value and unpaid completed orders.

**FR-062 – Sales Summary** — The system shall provide sales summaries for selected business-date ranges: gross sales, discounts, service charge, tax, refunds and net sales.

**FR-063 – Order Summary** — The system shall provide order counts by status, order type and source.

**FR-064 – Branch Reports** — Users shall be able to view reports for permitted branches; OWNERs may also view the tenant-wide total.

**FR-065 – Item Performance** — The system should summarize top items by quantity and revenue.

**FR-092 – Payment Method Summary** — The system shall summarize collected amounts by payment method for a date range, for cash reconciliation.

**FR-093 – Report Export (should)** — Users should be able to export report tables as CSV.

### 3.11 Order History and Audit Information

**FR-066 – Order Status History** — The system shall record every order status change.

**FR-067 – Status Change Details** — Status history shall include previous status, new status, time, the responsible user (null for customer or system actions) and the reason where applicable.

**FR-068 – Important Operation Tracking** — The system shall record audit entries for: login failures and successes, membership and role changes, invitations, price and availability changes, discounts, cancellations, payment voids, refunds, QR token regeneration, branch setting changes and tenant activation or suspension.

**FR-094 – Audit Log Viewing (should)** — The OWNER should be able to view and filter the tenant's audit log.

### 3.12 Platform Administration

**FR-095 – Tenant Overview** — The SUPER_ADMIN shall be able to list and search tenants with status, registration date, number of branches and number of active users.

**FR-096 – Tenant Suspension Effect** — When a tenant is suspended, its members shall be blocked from tenant operations and its QR menus shall stop accepting orders. Data shall be retained. Reactivation shall restore access.

---

## 4. Business Rules

All rules are enforced by the backend.

### BR-001 – Tenant Data Isolation

A tenant must not access or modify another tenant's data. Isolation is enforced by backend authorization **and** database constraints: every tenant-owned table carries `tenant_id`, and child rows reference parents through composite `(tenant_id, parent_id)` foreign keys. The frontend is never trusted for tenant or branch permissions.

### BR-002 – Tenant Hierarchy

A tenant may own multiple restaurants; each restaurant may own multiple branches.

### BR-003 – User Membership

A user may belong to multiple tenants. Role and permissions are evaluated within the membership of the tenant in the request path.

### BR-004 – Branch Authorization

Users whose membership does not grant all branches may perform branch-specific operations only in their assigned branches. OWNER memberships always grant all branches.

### BR-005 – Menu Ownership

Menu categories, items and modifier groups belong to a restaurant. An item's category and modifier groups must belong to the same restaurant.

### BR-006 – Branch Menu Configuration

A branch may override an item's price and availability. With no override row, an item is available at the base price. A branch may only configure items of its own restaurant.

### BR-007 – Order Branch Association

Every order belongs to exactly one valid, active branch.

### BR-008 – Dine-In Table Association

A QR order must reference the table identified by the QR token. A POS `DINE_IN` order may reference a table of the same branch. `TAKEAWAY` and `PICKUP` orders have no table.

### BR-009 – Order Price Snapshot

Item names, unit prices, modifier names, modifier prices, service-charge rate and tax rate are stored on the order at creation. Later menu or settings changes do not alter existing orders.

### BR-010 – Order Total Calculation

Totals are calculated by the backend from current branch prices. Prices or totals sent by the client are ignored; if the client sends an expected total that differs (for example after a price change), the backend returns HTTP 409 with the recalculated total so the user can confirm.

### BR-011 – Order Status Lifecycle

`NEW → ACCEPTED → PREPARING → READY → COMPLETED`, with `CANCELLED` reachable from any status before `COMPLETED`.

| From | To | Allowed actor |
|---|---|---|
| (create, QR) | NEW | Customer (or ACCEPTED directly if branch `qr_auto_accept`) |
| (create, POS) | ACCEPTED | OWNER, MANAGER, CASHIER |
| NEW | ACCEPTED | OWNER, MANAGER, CASHIER |
| ACCEPTED | PREPARING | OWNER, MANAGER, KITCHEN_STAFF |
| PREPARING | READY | OWNER, MANAGER, KITCHEN_STAFF |
| READY | COMPLETED | OWNER, MANAGER, CASHIER |
| NEW, ACCEPTED, PREPARING, READY | CANCELLED | Per BR-022 |

Any other transition is rejected with HTTP 409. `COMPLETED` and `CANCELLED` are terminal.

### BR-012 – Payment and Order Status Separation

Order status and payment status are separate. An order may be `COMPLETED` and `UNPAID` (e.g. dine-in served before the bill is settled); such orders appear on the dashboard as unpaid completed orders.

### BR-013 – Payment Recording

A payment must reference a valid order of the same tenant and branch. Payments cannot be recorded on `CANCELLED` orders.

### BR-014 – Branch Order Number

Order numbers are unique within a branch.

### BR-015 – QR Token Security

QR tokens are random with at least 128 bits of entropy, URL-safe, and never expose internal identifiers. Order `public_token` values follow the same rule.

### BR-016 – Historical Data Preservation

Orders, order items, payments, status history and audit logs are never physically deleted by application operations. Menu items, tables, users and branches are deactivated, not deleted.

### BR-017 – Currency and Timezone

Each tenant has one currency. Each branch has a timezone (defaulting to the tenant's). Timestamps are stored in UTC; displays and business dates use the branch timezone.

### BR-018 – Kitchen Authorization

Kitchen users may view and update only orders of branches they are assigned to.

### BR-019 – QR Order Acceptance

QR orders enter `NEW` and are invisible to the kitchen until staff accept them, unless the branch has `qr_auto_accept` enabled. Rejection cancels the order with a reason.

### BR-020 – POS Order Acceptance

POS orders are created directly in `ACCEPTED` status (recorded in status history as `null → ACCEPTED`).

### BR-021 – Order Modification

Order items cannot be changed after creation. Additional items for the same table are placed as a new order. A NEW or ACCEPTED order with no successful payments may be cancelled and re-entered. (In-place editing and table bills are planned for later versions.)

### BR-022 – Cancellation Authority

- CASHIER: may cancel `NEW` or `ACCEPTED` orders that have no successful payments.
- MANAGER and OWNER: may cancel any non-terminal order.
- A reason is mandatory.
- An order with a positive net paid amount cannot be cancelled until it is fully refunded.

### BR-023 – Refund Authority and Limits

Only OWNER and MANAGER may record refunds. Refunds may be recorded on `COMPLETED` orders.

**Enforced by the database:** a refund references exactly one payment, and that payment belongs to the **same order** (`(order_id, refunded_payment_id) → payments (order_id, id)`); a payment cannot refund itself.

**Enforced by the payments service, in one transaction:**

1. Lock the original payment row (`SELECT ... FOR UPDATE`) so two concurrent refunds cannot both pass the limit check.
2. The original must have `payment_type = PAYMENT` and `status = SUCCESS`.
3. The refund uses the same method as the original.
4. Sum of successful refunds against the original, plus this refund, must not exceed the original amount.
5. Recalculate the order's `paid_amount` and `payment_status` (BR-024).

**Required tests:** refund of another order's payment (rejected by the database even if the service is bypassed); refund of a `REFUND`, `FAILED` or `VOIDED` record; method mismatch; over-refund in one and in several steps; two concurrent refunds that together exceed the amount (only one succeeds); refund by a CASHIER (403).

### BR-024 – Order Payment Status Derivation

Let *paid* = sum of successful `PAYMENT` records and *refunded* = sum of successful `REFUND` records (voided and failed records excluded). Net paid = *paid* − *refunded*.

| Condition | Payment status |
|---|---|
| paid = 0 | UNPAID |
| 0 < net paid < total, refunded = 0 | PARTIALLY_PAID |
| net paid ≥ total | PAID |
| refunded > 0 and net paid > 0 | PARTIALLY_REFUNDED |
| refunded > 0 and net paid = 0 | REFUNDED |

`orders.paid_amount` and `orders.payment_status` are updated in the same transaction as the payment record.

### BR-025 – Payment Amount Limits

A payment amount must be greater than zero and not greater than the outstanding balance. For cash, the tendered amount may exceed the balance; the excess is recorded as change, not as payment.

### BR-026 – Tax and Service Charge Calculation

Menu prices are tax-exclusive in the MVP. Each component is rounded HALF_UP to 2 decimals:

1. Line total = (unit price + sum of modifier prices) × quantity
2. Subtotal = sum of line totals
3. Discounted subtotal = subtotal − discount
4. Service charge = discounted subtotal × branch service-charge rate (dine-in only; zero for takeaway and pickup)
5. Tax = (discounted subtotal + service charge) × branch tax rate
6. Total = discounted subtotal + service charge + tax

*Example (illustrative rates):* subtotal 2,000.00, no discount, 10% service charge = 200.00, 18% tax on 2,200.00 = 396.00, total = 2,596.00.

Applying a discount recalculates service charge, tax and total.

### BR-027 – Rate Snapshot

The service-charge and tax rates used are stored on the order. Changing branch rates affects only new orders.

### BR-028 – Business Date

An order's business date is its creation date in the branch's timezone. Reports and order numbering use the business date.

### BR-029 – Discount Authority

Only OWNER and MANAGER may apply discounts. Discounts may be applied only while the order's payment status is `UNPAID` and the order is not terminal.

### BR-030 – Modifier Validation

Selected modifier options must be active, belong to an active group that is assigned to the ordered item, and satisfy each group's minimum and maximum selections. Required groups (min ≥ 1) must be satisfied. An option may be selected at most once per order item.

**Enforced by the database:** each `order_item_modifiers` row records its `modifier_group_id`; the option must belong to that group, the group must belong to the same restaurant as the order item, and the same option cannot appear twice on one order item.

**Enforced by the ordering service:** the group is currently assigned to the item (`item_modifier_groups`), group and option are active, and minimum/maximum counts. These stay in the service because assignments and active flags change after orders are placed (historical order rows must survive a group being detached), and min/max are counts across rows.

The service loads the item's assigned groups and options from the database and validates the request against them; it never trusts group IDs, names or prices sent by the client. Snapshot names and prices come from the database values.

**Required tests (API level, including malicious requests):**

- Option from a group not assigned to the ordered item, but in the same restaurant → 422.
- Option from another restaurant of the same tenant, and from another tenant → 422 (never 500).
- Option ID paired with a different group ID in the request → group taken from the database, request rejected if inconsistent.
- Inactive option; inactive group; group detached between menu load and submission → 422 naming the option.
- More than `max_selections`; fewer than `min_selections`; required group missing → 422.
- Same option twice → 422.
- Client-supplied option price or name → ignored; snapshot uses database values.
- Same checks through the public QR endpoint, which is unauthenticated.

### BR-031 – Suspended Tenant

A suspended tenant's members cannot perform tenant operations and its public menus reject orders. Platform administrators are unaffected.

### BR-032 – Multiple Orders per Table

Multiple active orders per table are allowed. Each order is billed and paid independently in the MVP.

### BR-033 – Order Number Format

Order numbers are `YYMMDD-NNN` from the branch business date and a per-branch daily counter (e.g. `261115-042`), widening beyond three digits if needed.

### BR-034 – Kitchen Visibility

The kitchen display shows only `ACCEPTED`, `PREPARING` and `READY` orders. `COMPLETED` and `CANCELLED` orders drop off; a cancelled order that the kitchen had seen triggers a cancellation alert.

### BR-035 – Availability at Order Time

At order creation the backend rejects items or modifier options that are inactive or unavailable at the branch, returning which ones failed.

### BR-036 – Invitation Lifecycle

An invitation is **usable** only when `status = PENDING` **and** `expires_at > now()`. A `PENDING` row past its expiry is treated as expired everywhere, whether or not its status has been updated yet. Correctness never depends on a background job.

| Action | Behaviour (single transaction) |
|---|---|
| **Issue** | Reject if the email already has an active membership in the tenant (409). Lock any `PENDING` invitation for the same tenant and email (`FOR UPDATE`): if expired, set it to `EXPIRED`; if still valid, reject with 409 `INVITATION_PENDING` (the inviter can resend instead). Validate that `branch_ids` are active branches of the tenant. Insert the new `PENDING` row. |
| **Resend** | Lock the current `PENDING` row, set it to `REVOKED` (or `EXPIRED` if past expiry), insert a new `PENDING` row with a new token and a new 72-hour expiry. The old link stops working. |
| **Revoke** | OWNER or MANAGER (within their permissions) sets a `PENDING` row to `REVOKED`. |
| **Accept** | Look up by token hash and lock the row. If not `PENDING` → 410 `INVITATION_NOT_ACTIVE`. If past expiry → set `EXPIRED`, commit, return 410 `INVITATION_EXPIRED`. Otherwise re-check that the listed branches are still active, create the membership and branch memberships, and set `ACCEPTED` and `accepted_at`. |
| **Expiry sweep** (optional, cosmetic) | A scheduled job sets `PENDING` rows past expiry to `EXPIRED` so lists stay tidy. |

The partial unique index on `(tenant_id, email) WHERE status = 'PENDING'` guarantees at most one open invitation. If two issue requests race, the second hits the index and returns 409; it never creates a duplicate.

**Required tests:** reissue after expiry while the old row is still `PENDING`; resend invalidates the old token; accept an expired, revoked or already-accepted invitation; accept twice concurrently (one membership created); issue to an existing active member; branch deactivated between issue and accept; two concurrent issues for the same email.

---

## 5. External Interface Requirements

### 5.1 User Interface Requirements

| Interface | Main Users | Main Functions |
|---|---|---|
| Platform Admin Dashboard | SUPER_ADMIN | Tenant administration |
| Restaurant Dashboard | OWNER, MANAGER | Settings, branches, staff, menu, tables, reports |
| POS Interface | CASHIER, MANAGER | Create orders, accept QR orders, record payments, complete orders |
| Kitchen Display | KITCHEN_STAFF | View and update preparation status, print tickets |
| Customer Ordering Interface | Customers | Browse menu, cart, submit and track QR orders |

Interfaces are responsive and give clear feedback for success, validation failures and unexpected errors. The POS and kitchen interfaces show a visible connection indicator and play an audible alert for new orders.

### 5.2 REST API Interface

**Conventions**

- Base path `/api/v1`. JSON request and response bodies.
- Tenant-scoped resources under `/api/v1/tenants/{tenantId}/...` (ADR-02).
- Public endpoints under `/api/v1/public/...`; platform endpoints under `/api/v1/platform/...`.
- Standard HTTP methods and status codes: 200, 201, 204, 400 (validation), 401, 403, 404, 409 (conflict, invalid transition, stale version), 422 (business rule), 429 (rate limit).
- Errors as RFC 9457 Problem Details with a stable `code` and per-field validation errors.
- List endpoints are paginated (`page`, `size`, `sort`) and return total counts. `page` is 0-based (default 0); `size` is 1–100 (default 20); `sort` is one field from the endpoint's documented list, optionally followed by `,asc` or `,desc` (e.g. `sort=email,asc`), with an endpoint-specific default. Ties are ordered by id, so paging is stable. Any other value is `VALIDATION_FAILED` naming the parameter. The response is `{ "items": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }`.
- `Idempotency-Key` header on order creation and payment recording.
- All endpoints are documented in OpenAPI.

**Representative endpoints**

| Method | Path | Purpose |
|---|---|---|
| POST | `/auth/register` | Register tenant and owner |
| POST | `/auth/login` | Log in |
| POST | `/auth/refresh` | Rotate refresh token |
| POST | `/auth/logout` | Revoke session |
| GET | `/me` | Current user and memberships |
| POST | `/me/password` | Change own password (FR-071); returns a new session like login |
| POST | `/auth/password-reset/{token}` | Set a new password with a reset link (FR-075); public |
| GET | `/invitations/{token}` | Invitation preview: tenant name, email, role, whether the email has an account (FR-074); public |
| POST | `/invitations/{token}/accept` | Accept invitation; public, reads an access token when one is sent (FR-074) |
| GET/PATCH | `/tenants/{tenantId}` | Tenant settings (PATCH: OWNER) |
| GET/POST | `/tenants/{tenantId}/restaurants` | List/create restaurants (create: OWNER) |
| GET/PATCH | `/tenants/{tenantId}/restaurants/{rid}` | Restaurant detail/edit, deactivate with `status` (edit: OWNER) |
| GET/POST | `/tenants/{tenantId}/branches` | List/create branches (create: OWNER) |
| GET/PATCH | `/tenants/{tenantId}/branches/{bid}` | Branch detail/edit; MANAGER of the branch edits only tax, service charge and QR settings (2.5) |
| GET | `/tenants/{tenantId}/members?role=&status=&branchId=&page=&size=&sort=` | List staff members, inactive ones included; `branchId` also matches all-branches members (sort: `fullName`, `email`, `role`, `status`, `lastLoginAt`; default `fullName,asc`) (FR-018); OWNER, MANAGER within 2.5 |
| PATCH | `/tenants/{tenantId}/members/{mid}` | Change a member's `role`, `allBranches`, `branchIds` (replaces the set) and `status` (FR-016–FR-018); OWNER, MANAGER within 2.5 |
| POST | `/tenants/{tenantId}/members/{mid}/password-reset` | Issue a password-reset link; returns `resetUrl` once (FR-075); OWNER, MANAGER within 2.5 |
| GET/POST | `/tenants/{tenantId}/invitations?status=&page=&size=&sort=` | List (sort: `createdAt`, `email`, `expiresAt`; default `createdAt,desc`) and issue staff invitations (FR-074); OWNER, MANAGER within 2.5 |
| POST | `/tenants/{tenantId}/invitations/{iid}/resend`, `/revoke` | Replace the link, or revoke (BR-036) |
| GET/POST | `/tenants/{tenantId}/restaurants/{rid}/categories` | List (inactive included; `displayOrder`, name, id) and create categories; a new one is appended (FR-020, FR-021); OWNER, MANAGER within D3 |
| PATCH | `/tenants/{tenantId}/restaurants/{rid}/categories/{cid}` | Rename, activate or deactivate a category (FR-021) |
| PUT | `/tenants/{tenantId}/restaurants/{rid}/categories/order` | Reorder: `{ "orderedIds": [...] }`, every category of the restaurant once (FR-021) |
| GET/POST | `/tenants/{tenantId}/restaurants/{rid}/items?categoryId=&active=&q=&page=&size=&sort=` | List items, inactive included (sort: `displayOrder`, `name`, `basePrice`, `updatedAt`; default: category order, item order, name) and create items (FR-022, FR-023) |
| GET/PATCH | `/tenants/{tenantId}/restaurants/{rid}/items/{iid}` | Item detail; edit, move to another category, activate or deactivate (FR-023). Every item response, list rows included, has `modifierGroups`: `[{ "id", "name", "isActive" }]` in the item's order (FR-078) |
| PUT | `/tenants/{tenantId}/restaurants/{rid}/items/{iid}/modifier-groups` | Replace the item's modifier groups, in order: `{ "groupIds": [...] }`, at most 50, empty detaches all; returns the new list (FR-078) |
| GET/POST | `/tenants/{tenantId}/restaurants/{rid}/modifier-groups` | List groups with their options, inactive included, by name then id; create a group with its options in one request (FR-076, FR-077); OWNER, MANAGER within D3 |
| GET/PATCH | `/tenants/{tenantId}/restaurants/{rid}/modifier-groups/{gid}` | Group detail with options and `usedByItems`; edit `name`, `minSelections`, `maxSelections`, `isActive` (FR-076) |
| POST | `/tenants/{tenantId}/restaurants/{rid}/modifier-groups/{gid}/options` | Add an option at the end of the group (FR-077) |
| PATCH | `/tenants/{tenantId}/restaurants/{rid}/modifier-groups/{gid}/options/{oid}` | Edit an option's `name`, `additionalPrice` (new orders only, BR-009) or `isActive` (FR-077) |
| PUT | `/tenants/{tenantId}/restaurants/{rid}/modifier-groups/{gid}/options/order` | Reorder options: `{ "orderedIds": [...] }`, every option of the group once (FR-077) |
| GET | `/tenants/{tenantId}/branches/{bid}/menu-items?categoryId=&available=&hasOverride=&active=&hasImage=&q=&page=&size=&sort=` | The branch's menu: every item of the branch's restaurant, inactive ones included, with `priceOverride`, `effectivePrice` and `isAvailable`; no row means available at the base price (sort: `displayOrder`, `name`, `effectivePrice`; default: category order, item order, name) (FR-024, FR-025, BR-006); any member with access to the branch |
| PUT | `/tenants/{tenantId}/branches/{bid}/menu-items/{itemId}` | Branch price and availability, full replacement: `{ "priceOverride": 1600.00, "isAvailable": true }`, both keys required, `null` override means the base price; new orders only (BR-009) (FR-024, FR-025); OWNER, MANAGER of the branch |
| PUT | `/tenants/{tenantId}/branches/{bid}/menu-items/{itemId}/availability` | "Sold out" toggle: `{ "isAvailable": false }`; never changes the price (FR-024); OWNER, MANAGER, CASHIER, KITCHEN_STAFF of the branch (2.5) |
| CRUD | `/tenants/{tenantId}/branches/{bid}/tables` | Tables |
| POST | `/tenants/{tenantId}/branches/{bid}/tables/{tid}/qr/regenerate` | New QR token |
| GET/POST | `/tenants/{tenantId}/branches/{bid}/orders` | List/create orders |
| POST | `/tenants/{tenantId}/orders/{oid}/transitions` | Status change `{ "to": "PREPARING", "version": 3, "reason": null }` |
| POST | `/tenants/{tenantId}/orders/{oid}/discount` | Apply discount |
| GET/POST | `/tenants/{tenantId}/orders/{oid}/payments` | Payments |
| POST | `/tenants/{tenantId}/payments/{pid}/refunds`, `/void` | Refund, void |
| GET | `/tenants/{tenantId}/reports/sales?branchId=&from=&to=` | Reports |
| GET | `/tenants/{tenantId}/audit-logs` | Audit log |
| GET | `/public/qr/{qrToken}/menu` | Branch, table and menu |
| POST | `/public/qr/{qrToken}/orders` | Submit QR order |
| GET | `/public/orders/{publicToken}` | Track order |
| GET/PATCH | `/platform/tenants`, `/platform/tenants/{id}/status` | Platform administration |

**Error codes**

Every error response is `application/problem+json` (ADR-13) with `type`, `title`, `status`, `detail`, `instance` and a stable `code`. Clients branch on `code`, never on `detail` text.

| Code | HTTP status | When it happens |
|---|---|---|
| `VALIDATION_FAILED` | 400 | A field fails Bean Validation, a JSON value has the wrong type (e.g. text for a number), the body contains a field the endpoint does not accept, or a query parameter such as `page`, `size`, `sort` or `status` is invalid. The response has an `errors` object mapping each field path to a message, e.g. `{ "owner.email": "must be a well-formed email address", "branch.taxRate": "must be a number", "branch.email": "is not a known field" }`. |
| `MALFORMED_REQUEST` | 400 | The body is missing or is not parseable JSON. No `errors` object. |
| `EMAIL_TAKEN` | 409 | Registration (`POST /auth/register`) with an email that already exists, ignoring case and surrounding spaces. |
| `INVALID_CREDENTIALS` | 401 | Login (`POST /auth/login`) with an unknown email or a wrong password. Both cases return the same body, so the response does not reveal which emails are registered. |
| `ACCOUNT_INACTIVE` | 403 | The user is `INACTIVE` (FR-008): login with the correct password, refresh, or any authenticated request such as `GET /me`. |
| `TOO_MANY_ATTEMPTS` | 429 | Login after 5 failed attempts for the same email within 15 minutes; refused for 15 minutes, even with the correct password (NFR-029). Password change (`POST /me/password`) after 5 wrong current passwords for the same user within 15 minutes, likewise. The two are counted separately: wrong current passwords never lock login, and failed logins never block a password change. The `Retry-After` header gives the remaining seconds. |
| `CURRENT_PASSWORD_INCORRECT` | 422 | Password change (`POST /me/password`) with a wrong `currentPassword` (FR-071). Counts toward that user's password-change limit (`TOO_MANY_ATTEMPTS`). |
| `PASSWORD_UNCHANGED` | 422 | Password change (`POST /me/password`) where `newPassword` equals the current password (FR-071). |
| `PASSWORD_CHANGE_REQUIRED` | 403 | Any `/tenants/{tenantId}/...` request by a user flagged `must_change_password` (FR-071). Checked after `TENANT_NOT_FOUND` and `ACCOUNT_INACTIVE`, before `MEMBERSHIP_INACTIVE` and `TENANT_SUSPENDED`. Login, refresh, logout, `GET /me` and `POST /me/password` still work. |
| `RESET_LINK_INVALID` | 410 | Password reset (`POST /auth/password-reset/{token}`) with a malformed, unknown, expired, already used or revoked link, or for a user who is no longer `ACTIVE` (FR-075). Same body in every case. A body that fails validation is `VALIDATION_FAILED` instead and does not use up the link. |
| `INVALID_REFRESH_TOKEN` | 401 | Refresh (`POST /auth/refresh`) with a missing, unknown, expired or already-used `sf_refresh` cookie. Reusing a rotated token also revokes every token in its family (FR-069). The response clears the cookie; the client must log in again. |
| `UNAUTHORIZED` | 401 | A protected endpoint was called without a valid access token: missing, expired, tampered, wrong issuer or not a bearer token. Same body in every case; the response also has `WWW-Authenticate: Bearer`. The client should refresh once, then send the user to login. |
| `TENANT_NOT_FOUND` | 404 | Any `/tenants/{tenantId}/...` request where the tenant id is malformed, does not exist, or the caller has no membership in it (FR-005, FR-007). Same body in every case, so a tenant's existence is never revealed. A SUPER_ADMIN without a membership gets this too (2.4.1). |
| `MEMBERSHIP_INACTIVE` | 403 | The caller's membership in the tenant in the path is `INACTIVE` (FR-008). Checked on every request, so it applies from the next request after deactivation. |
| `TENANT_SUSPENDED` | 403 | The tenant in the path is `SUSPENDED` (BR-031). Checked after `ACCOUNT_INACTIVE` and `MEMBERSHIP_INACTIVE`. Also returned by the invitation preview and accept for an invitation into a suspended tenant. |
| `FORBIDDEN` | 403 | The caller is a member of the tenant, but their role may not perform the operation (FR-004, 2.5), e.g. a MANAGER or CASHIER creating a branch. |
| `BRANCH_NOT_FOUND` | 404 | The branch does not exist or belongs to another tenant (FR-007). Never 403 for another tenant's branch. |
| `BRANCH_FORBIDDEN` | 403 | The branch belongs to the caller's tenant, but their membership is restricted to other branches (BR-004, FR-006). |
| `RESTAURANT_NOT_FOUND` | 404 | The restaurant (e.g. `restaurantId` when creating a branch) does not exist or belongs to another tenant; the two cases are not distinguished. |
| `RESTAURANT_FORBIDDEN` | 403 | The restaurant belongs to the caller's tenant, but the caller is a branch-restricted member with no branch of that restaurant (decision D3, Section 2.5). |
| `MENU_CATEGORY_NOT_FOUND` | 404 | The category id in the path is malformed, unknown, or another restaurant's or tenant's (FR-021); the cases are not distinguished. |
| `ITEM_NOT_FOUND` | 404 | The item id in the path is malformed, unknown, or another restaurant's or tenant's (FR-023); the cases are not distinguished. On the branch menu, an item that is not one of the branch's restaurant (BR-006). |
| `CATEGORY_NOT_FOUND` | 422 | An item's `categoryId` in a request **body** is unknown or a category of another restaurant or tenant (BR-005); the cases are not distinguished. A category named in the URL is `MENU_CATEGORY_NOT_FOUND`. |
| `INVALID_ORDER` | 422 | A category reorder whose `orderedIds` is not exactly the restaurant's category ids, inactive ones included, each once: an id missing, extra, unknown, another restaurant's, or repeated (FR-021). The same for an option reorder and the group's option ids (FR-077). Nothing is changed. |
| `GROUP_NOT_FOUND` | 404 | The modifier group id in the path is malformed, unknown, or another restaurant's or tenant's (FR-076); the cases are not distinguished. |
| `OPTION_NOT_FOUND` | 404 | The option id in the path is malformed, unknown, or not an option of the group in the path (FR-077). |
| `MODIFIER_GROUP_NOT_FOUND` | 422 | A group id in an item's `groupIds` **body** is unknown or a group of another restaurant or tenant (BR-005); the cases are not distinguished. A group named in the URL is `GROUP_NOT_FOUND`. |
| `GROUP_MIN_EXCEEDS_OPTIONS` | 422 | The change would leave a modifier group with fewer active options than its `minSelections`: creating such a group, raising `minSelections`, or deactivating an option the group needs (FR-076, FR-077). Applies to inactive groups too. Nothing is changed. |
| `INVALID_IMAGE_URL` | 422 | An item's `imageUrl` is not acceptable. Until image upload exists (ADR-11), any value other than `null` (FR-022). |
| `BRANCH_CODE_TAKEN` | 409 | Creating a branch, or changing a branch's code, to a code another branch of the same tenant already uses, compared after trimming and upper-casing (FR-013). Enforced by a unique constraint, so of two simultaneous requests exactly one succeeds. Setting a branch to its own current code is not a conflict. |
| `BRANCH_FIELD_FORBIDDEN` | 403 | A MANAGER editing a branch (`PATCH /tenants/{tenantId}/branches/{bid}`) sent a field only an OWNER may change, i.e. anything other than `serviceChargeRate`, `taxRate`, `qrOrderingEnabled` and `qrAutoAccept` (FR-073, 2.5). Nothing in the request is applied; the message names the fields. |
| `CURRENCY_LOCKED` | 409 | Changing the tenant currency (`PATCH /tenants/{tenantId}`) once the tenant has orders (FR-072). Sending the current currency is not a change and never fails. `currencyLocked` in the tenant response shows the state in advance. |
| `RESTAURANT_HAS_ACTIVE_BRANCHES` | 409 | Setting a restaurant `INACTIVE` while any of its branches is still `ACTIVE` (ADR-12). Deactivate the branches first; reactivating a restaurant is always allowed. |
| `BRANCH_HAS_OPEN_ORDERS` | 409 | Setting a branch `INACTIVE` while it has orders that are not yet `COMPLETED` or `CANCELLED` (ADR-12). |
| `ROLE_NOT_ALLOWED` | 403 | A MANAGER inviting (or assigning) a role other than CASHIER or KITCHEN_STAFF (2.5). |
| `MEMBER_OUT_OF_SCOPE` | 403 | A MANAGER changing, or issuing a reset link for, a member they may not manage: an OWNER or MANAGER, or a member with branches (or all branches) outside their own (2.5, BR-004). The member list simply leaves such members out. |
| `CANNOT_MODIFY_SELF` | 403 | Changing one's own membership (`PATCH /members/{mid}`) or issuing a reset link for oneself (FR-018, FR-075). Own password: `POST /me/password`. |
| `LAST_OWNER` | 409 | A member change that would leave the tenant without an `ACTIVE` OWNER, including when two owners demote or deactivate each other at the same moment (FR-018). Nothing is changed. |
| `USER_ACCOUNT_INACTIVE` | 409 | Activating a membership whose user account is `INACTIVE` (FR-008, FR-018). |
| `MEMBER_NOT_ACTIVE` | 409 | Issuing a reset link for a member whose membership or user account is `INACTIVE` (FR-075). |
| `USER_IN_MULTIPLE_TENANTS` | 409 | Issuing a reset link for a member whose user account also has a membership, of any status, in another tenant (FR-019, FR-075). Nothing is issued. |
| `BRANCH_ASSIGNMENT_REQUIRED` | 422 | A member change that would leave a non-OWNER member with neither all branches nor at least one branch: an empty `branchIds`, or demoting an OWNER or turning `allBranches` off without `branchIds` in the same request (FR-017, BR-004). |
| `MEMBER_NOT_FOUND` | 404 | The membership id in the path is malformed, unknown or another tenant's; the cases are not distinguished (FR-007). |
| `INVITATION_OUT_OF_SCOPE` | 403 | A MANAGER resending or revoking an invitation they could not have issued: another role, or branches outside their own (2.5, BR-004). |
| `INVITATION_EMAIL_MISMATCH` | 403 | Accepting an invitation (`POST /invitations/{token}/accept`) with an access token whose user has a different email (FR-074). |
| `BRANCH_NOT_FOUND` (body) | 422 | A branch id in a request **body** (e.g. an invitation's or a member's `branchIds`) is unknown, inactive or another tenant's; the cases are not distinguished. A branch named in the URL is the 404 above. |
| `BRANCH_NO_LONGER_ACTIVE` | 422 | Accepting an invitation one of whose branches was deactivated after it was issued (BR-036). Nothing is changed; the invitation stays pending. |
| `ALREADY_A_MEMBER` | 409 | Issuing an invitation for an email with an `ACTIVE` membership in the tenant, or accepting one as a user who already is an active member (BR-036). An `INACTIVE` membership does not count (D9). |
| `INVITATION_PENDING` | 409 | Issuing an invitation while a usable one exists for the same tenant and email, compared ignoring case; also when a concurrent request created it first (BR-036). Resend it instead. |
| `INVITATION_NOT_PENDING` | 409 | Resending or revoking an invitation that is accepted, revoked or expired (BR-036). |
| `ACCOUNT_EXISTS_LOGIN_REQUIRED` | 409 | Accepting an invitation without an access token when the email already has an account, including one created while the request ran (FR-074). Nothing is changed; the client sends the person to log in and accepts again with their token. |
| `INVITATION_NOT_FOUND` | 404 | Unknown or malformed invitation token, or an invitation id that does not exist or belongs to another tenant. Error bodies never repeat the token (`instance` is redacted). |
| `INVITATION_NOT_ACTIVE` | 410 | Previewing or accepting an invitation that is accepted, revoked or expired by status (BR-036). |
| `INVITATION_EXPIRED` | 410 | Previewing or accepting a `PENDING` invitation past its 72 hours (BR-036). Accept also stores it as `EXPIRED`; preview changes nothing. |
| `INTERNAL_ERROR` | 500 | Any unexpected error. The response contains only a generic message and a `correlationId`; details are logged server-side (NFR-013). |
| HTTP status name, e.g. `UNSUPPORTED_MEDIA_TYPE`, `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `NOT_FOUND` | 415, 405, 406, 404 … | Errors raised by the web framework before the request reaches an endpoint. The code is the upper-case HTTP status name. |

**Unknown JSON fields are rejected on every endpoint** (`VALIDATION_FAILED`, NFR-007), so a client sending a field that is not in the contract finds out immediately instead of it being silently ignored.

**PATCH semantics.** Every field of a `PATCH` body is optional. An absent field is unchanged. An explicit `null` clears a field that may be empty (branch `address`, `phone`, `email`; restaurant `description`) and is `VALIDATION_FAILED` for every other field. A request that changes nothing returns `200` with the current values and writes no audit entry.

New modules add their own codes to this table (for example invalid order transitions, stale versions and business-rule violations).

### 5.3 WebSocket Interface

- Endpoint `/ws` using STOMP. The access token is sent in the `CONNECT` frame and validated.
- Every `SUBSCRIBE` is authorized against the user's membership and branches.
- Destinations:
  - `/topic/tenants/{tenantId}/branches/{branchId}/orders` — POS and dashboard
  - `/topic/tenants/{tenantId}/branches/{branchId}/kitchen` — kitchen display
- Events: `ORDER_CREATED`, `ORDER_ACCEPTED`, `ORDER_PREPARING`, `ORDER_READY`, `ORDER_COMPLETED`, `ORDER_CANCELLED`, `PAYMENT_RECORDED`, `ITEM_AVAILABILITY_CHANGED`.
- Events are published after the database transaction commits (ADR-04).
- `ITEM_AVAILABILITY_CHANGED` comes from the menu module's public event `lk.serveflow.menu.event.ItemAvailabilityChanged(tenantId, branchId, itemId, isAvailable)` (issue #35). It is published with Spring's `ApplicationEventPublisher` inside the transaction of a branch menu PUT, only when the item's availability at the branch really changed (not for a price-only change or a request that changes nothing). A listener with `@TransactionalEventListener` (phase `AFTER_COMMIT`) receives it after that transaction commits and never when it rolls back. It carries identifiers and the new value only, no price or name. Until the `notification` module exists (M5), nothing listens.
- Example payload:

```json
{
  "event": "ORDER_READY",
  "eventId": "8c1f...",
  "tenantId": "…",
  "branchId": "…",
  "orderId": "…",
  "orderNumber": "261115-042",
  "status": "READY",
  "version": 4,
  "occurredAt": "2026-11-15T09:12:44Z"
}
```

- REST remains the authoritative source; clients re-fetch the order after an event. On reconnect, clients re-fetch the active order list to recover missed events.

### 5.4 Payment Interface

Card payments are processed on external card terminals and recorded manually. No payment-gateway integration is required for the MVP.

### 5.5 Email Interface (should)

When an SMTP or email API provider is configured, the system should email invitation and password-reset links. Without one, links are shown to the inviter to share manually.

---

## 6. Non-Functional Requirements

### 6.1 Security

**NFR-001 – Secure Authentication** — The system shall use secure authentication and never store plaintext passwords.

**NFR-002 – Password Protection** — Passwords shall be hashed with an adaptive algorithm (bcrypt cost ≥ 12 or Argon2id). Minimum password length is 8 characters.

**NFR-003 – Secure Communication** — Production traffic shall use HTTPS (and WSS for WebSockets).

**NFR-004 – Authorization** — The backend shall validate permissions for every protected operation.

**NFR-005 – Tenant Isolation** — The system shall prevent cross-tenant access through API requests, database operations and real-time subscriptions.

**NFR-006 – Token Security** — Access tokens expire in 15 minutes; refresh tokens expire in 14 days, are stored hashed, rotated on use and revocable (ADR-03).

**NFR-007 – Input Validation** — The backend shall validate all input (Bean Validation) and use parameterized queries only.

**NFR-008 – Sensitive Data Protection** — Secrets shall not be committed to source control or returned in responses. Password hashes and token hashes are never serialized.

**NFR-029 – Rate Limiting** — Public endpoints shall be rate limited per IP and per QR token (e.g. 10 order submissions per table per 10 minutes), and login shall be throttled after repeated failures.

**NFR-030 – Security Headers and CORS** — The API shall allow only the configured frontend origins and send standard security headers.

### 6.2 Performance

**NFR-009 – Normal API Response Time** — Under the expected MVP workload, 95% of ordinary API requests shall complete within 500 ms and all within 2 seconds, excluding report queries over long ranges.

**NFR-010 – Real-Time Notifications** — Connected staff interfaces shall receive order events within 2 seconds of the transaction committing (95th percentile).

**NFR-011 – Efficient Database Queries** — Queries shall use filtering, pagination and indexes (Section 8.4) and avoid N+1 loading.

**NFR-031 – Public Menu Load** — The customer menu page should become interactive within 3 seconds on a typical 4G phone connection; images shall be served resized and compressed.

### 6.3 Availability and Reliability

**NFR-012 – Application Availability** — The production application shall be designed for reliable operation during restaurant hours. A formal target is set before production (AD-15).

**NFR-013 – Error Handling** — Unexpected errors shall return a generic problem response with a correlation ID; details are logged server-side only.

**NFR-014 – Data Consistency** — Order creation, status transitions, payment recording and refunds shall each run in one database transaction.

**NFR-015 – Backup and Recovery** — Production shall have automated daily backups with point-in-time recovery, and restores shall be tested before launch.

**NFR-032 – Concurrency Control** — Concurrent updates to the same order shall be detected through optimistic locking and return HTTP 409.

**NFR-033 – Idempotency** — Repeated order and payment submissions with the same idempotency key shall not create duplicates.

### 6.4 Scalability

**NFR-016 – Tenant Scalability** — New tenants shall be added without separate deployments.

**NFR-017 – Modular Architecture** — Backend modules shall have clear responsibilities and boundaries (Section 2.2).

**NFR-018 – Concurrent Users** — The system shall support concurrent users across branches and tenants. The backend shall be stateless apart from WebSocket sessions so it can later run as multiple instances behind a load balancer with an external STOMP broker relay.

### 6.5 Usability

**NFR-019 – Responsive Design** — Usable layouts across desktop, tablet and mobile.

**NFR-020 – Ease of Use** — Creating a typical POS order should take no more than one screen; kitchen status changes should take one tap.

**NFR-021 – Feedback** — Understandable validation messages, error messages and confirmations.

**NFR-034 – Accessibility (should)** — Interfaces should meet WCAG 2.1 AA for contrast, keyboard navigation and labels.

### 6.6 Maintainability

**NFR-022 – Code Organization** — The backend is organized by business module.

**NFR-023 – Database Versioning** — Schema changes are managed with Flyway.

**NFR-024 – API Documentation** — APIs are documented with OpenAPI/Swagger.

**NFR-025 – Version Control** — Source code is in a shared repository with an agreed branching and code-review workflow.

**NFR-035 – Automated Testing** — The project shall include unit tests for pricing and state-machine logic, integration tests against a real PostgreSQL (Testcontainers), and an automated **tenant-isolation test suite** that attempts cross-tenant and cross-branch access for every protected endpoint.

**NFR-036 – Observability** — Logs shall be structured and include request ID, tenant ID and user ID. Health and metrics endpoints shall be exposed for monitoring.

### 6.7 Data Integrity

**NFR-026 – Referential Integrity** — The database shall use primary, foreign, composite tenant, unique and check constraints (Section 8.3).

**NFR-027 – Monetary Precision** — Money is stored as `NUMERIC(12,2)` and rates as `NUMERIC(5,4)`.

**NFR-028 – Historical Accuracy** — Historical orders and payments preserve the values needed for reporting and audit.

---

## 7. Major Use Cases

### UC-01 – Restaurant Owner Registers a Business

**Actor:** Prospective OWNER · **Precondition:** None

1. The owner opens the registration page.
2. The owner enters name, email, password, business name, currency and timezone.
3. The system validates the information and checks the email is not in use.
4. The system creates the user, tenant and OWNER membership.
5. The owner enters the first restaurant's details; the system creates it.
6. The owner creates the first branch (name, code, address, rates); the system creates it.
7. The system shows the dashboard with next steps (add menu, add tables).

**Postcondition:** A tenant, restaurant and initial branch exist, and the owner is logged in.

### UC-02 – Manager Creates a Menu Item

**Actor:** MANAGER · **Precondition:** Authenticated with menu permission.

1. The manager opens menu management and selects a category.
2. The manager enters name, description and base price, and uploads an image.
3. The manager attaches modifier groups (optional).
4. The backend validates and saves the item.
5. The item appears in menu management and, if available, on branch menus.

### UC-03 – Cashier Creates a POS Order

**Actor:** CASHIER · **Precondition:** Authenticated and assigned to the branch.

1. The cashier opens the POS; the system loads the permitted branch.
2. The cashier selects the order type (and table for dine-in).
3. The cashier adds items, modifiers, quantities and notes.
4. The system shows a live estimated total.
5. The cashier confirms; the client sends an idempotency key.
6. The backend validates availability, modifiers and prices, recalculates totals and creates the order as `ACCEPTED`.
7. The kitchen display receives `ORDER_CREATED`/`ORDER_ACCEPTED`.
8. The POS shows the order number and offers to record payment.

**Alternative:** An item became unavailable — the backend rejects the order and lists the item (BR-035).

### UC-04 – Customer Places a QR Order

**Actor:** Customer · **Precondition:** Valid, active QR code; QR ordering enabled.

1. The customer scans the QR code; the system identifies the branch and table.
2. The system shows the branch menu.
3. The customer adds items, modifiers, quantities and instructions.
4. The customer reviews the cart and optionally enters a name and phone.
5. The customer submits; the backend validates and creates the order as `NEW`.
6. The POS receives `ORDER_CREATED` with an audible alert.
7. The customer sees the order number and tracking page.

**Alternative:** The QR token is invalid or the tenant is suspended — the system shows a friendly error.

### UC-05 – Staff Accepts or Rejects a QR Order

**Actor:** CASHIER or MANAGER · **Precondition:** A `NEW` QR order exists in the branch.

1. Staff open the incoming order and review it.
2. Staff accept it; the order becomes `ACCEPTED` and appears on the kitchen display.
3. Alternatively staff reject it with a reason; the order becomes `CANCELLED`.
4. The customer's tracking page shows the new status.

### UC-06 – Kitchen Staff Processes an Order

**Actor:** KITCHEN_STAFF · **Precondition:** Authenticated and assigned to the branch.

1. An accepted order appears on the kitchen display in real time.
2. Staff start preparation; the order becomes `PREPARING`.
3. Staff mark the order `READY`.
4. The POS is notified; the customer tracking page shows "Ready".

### UC-07 – Cashier Records a Payment

**Actor:** CASHIER · **Precondition:** Order not cancelled; outstanding balance > 0.

1. The cashier opens the order; the system shows the outstanding balance.
2. The cashier selects CASH or CARD and enters the amount (and tendered amount for cash, or terminal reference for card).
3. The backend validates the amount against the outstanding balance and stores the payment.
4. The system updates paid amount and payment status, and shows change due if any.
5. Steps 2–4 repeat for split payments.

### UC-08 – Manager Records a Refund

**Actor:** MANAGER · **Precondition:** The order has a successful payment.

1. The manager opens the order's payments and selects a payment.
2. The manager enters the refund amount and reason.
3. The backend validates the limits (BR-023), records a `REFUND` record and updates the order's payment status.
4. An audit entry is written.

### UC-09 – Owner Views a Sales Report

**Actor:** OWNER · **Precondition:** Authenticated.

1. The owner opens reports and selects a business-date range.
2. The owner selects a branch or the tenant-wide view.
3. The system calculates and displays sales, order and payment-method summaries.
4. The owner optionally exports CSV.

### UC-10 – Owner Invites a Staff Member

**Actor:** OWNER or MANAGER · **Precondition:** Authenticated with staff permission.

1. The inviter enters email, role and branches.
2. The system creates an invitation and shows a copyable link (and emails it if configured).
3. The invitee opens the link, sets a password (or logs in) and joins the tenant.

### UC-11 – Platform Administrator Suspends a Tenant

**Actor:** SUPER_ADMIN

1. The admin searches for the tenant and opens it.
2. The admin suspends it with a reason.
3. The system blocks tenant access and public ordering (BR-031) and writes an audit entry.

---

## 8. Data Requirements

### 8.1 Entity-Relationship Diagram

The diagram source is `docs/erd/erd.mmd`; the implemented DDL is `backend/src/main/resources/db/migration/V1__init_schema.sql` and the later migrations in the same folder.

```mermaid
erDiagram
    TENANTS ||--o{ RESTAURANTS : owns
    TENANTS ||--o{ TENANT_MEMBERSHIPS : has
    TENANTS ||--o{ USER_INVITATIONS : issues
    USERS ||--o{ TENANT_MEMBERSHIPS : joins
    USERS ||--o{ REFRESH_TOKENS : holds
    USERS ||--o{ PASSWORD_RESET_TOKENS : "resets with"
    TENANT_MEMBERSHIPS ||--o{ BRANCH_MEMBERSHIPS : "restricted to"
    BRANCHES ||--o{ BRANCH_MEMBERSHIPS : assigns
    RESTAURANTS ||--o{ BRANCHES : operates
    RESTAURANTS ||--o{ MENU_CATEGORIES : defines
    RESTAURANTS ||--o{ MENU_ITEMS : offers
    RESTAURANTS ||--o{ MODIFIER_GROUPS : defines
    MENU_CATEGORIES ||--o{ MENU_ITEMS : contains
    MENU_ITEMS ||--o{ BRANCH_MENU_ITEMS : "configured at"
    BRANCHES ||--o{ BRANCH_MENU_ITEMS : configures
    MENU_ITEMS ||--o{ ITEM_MODIFIER_GROUPS : supports
    MODIFIER_GROUPS ||--o{ ITEM_MODIFIER_GROUPS : "assigned to"
    MODIFIER_GROUPS ||--o{ MODIFIER_OPTIONS : contains
    RESTAURANTS ||--o{ ORDERS : "sold by"
    MODIFIER_GROUPS ||--o{ ORDER_ITEM_MODIFIERS : "snapshotted in"
    BRANCHES ||--o{ DINING_TABLES : contains
    BRANCHES ||--o{ BRANCH_ORDER_COUNTERS : numbers
    BRANCHES ||--o{ ORDERS : receives
    DINING_TABLES |o--o{ ORDERS : "seated at"
    CUSTOMERS |o--o{ ORDERS : places
    TENANTS ||--o{ CUSTOMERS : has
    USERS |o--o{ ORDERS : creates
    ORDERS ||--|{ ORDER_ITEMS : contains
    MENU_ITEMS ||--o{ ORDER_ITEMS : "snapshotted in"
    ORDER_ITEMS ||--o{ ORDER_ITEM_MODIFIERS : selects
    MODIFIER_OPTIONS ||--o{ ORDER_ITEM_MODIFIERS : "snapshotted in"
    ORDERS ||--o{ ORDER_STATUS_HISTORY : tracks
    ORDERS ||--o{ PAYMENTS : has
    PAYMENTS |o--o{ PAYMENTS : "refunded by"
    TENANTS ||--o{ AUDIT_LOGS : records
    USERS |o--o{ AUDIT_LOGS : performs

    TENANTS {
        uuid id PK
        varchar name
        varchar slug UK
        varchar status "ACTIVE | SUSPENDED"
        char currency_code "ISO 4217, e.g. LKR"
        varchar timezone "IANA, e.g. Asia/Colombo"
        timestamptz created_at
        timestamptz updated_at
    }
    USERS {
        uuid id PK
        citext email UK
        varchar password_hash
        varchar full_name
        varchar phone
        varchar platform_role "NONE | SUPER_ADMIN"
        varchar status "ACTIVE | INACTIVE"
        boolean must_change_password
        timestamptz last_login_at
        timestamptz created_at
    }
    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        uuid family_id "rotation chain"
        timestamptz expires_at
        timestamptz revoked_at
        varchar user_agent
        timestamptz created_at
    }
    PASSWORD_RESET_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        uuid created_by FK "issuing OWNER or MANAGER"
        timestamptz expires_at "24 hours after issue"
        timestamptz used_at "single use"
        timestamptz revoked_at "by a newer link"
        timestamptz created_at
    }
    TENANT_MEMBERSHIPS {
        uuid id PK
        uuid tenant_id FK
        uuid user_id FK "UK(tenant_id, user_id)"
        varchar role "OWNER | MANAGER | CASHIER | KITCHEN_STAFF"
        boolean all_branches "true = no branch restriction"
        varchar status "ACTIVE | INACTIVE"
        timestamptz created_at
    }
    BRANCH_MEMBERSHIPS {
        uuid id PK
        uuid tenant_id FK
        uuid membership_id FK "UK(membership_id, branch_id)"
        uuid branch_id FK
    }
    USER_INVITATIONS {
        uuid id PK
        uuid tenant_id FK
        citext email
        varchar role
        boolean all_branches
        jsonb branch_ids
        varchar token_hash UK
        uuid invited_by FK
        varchar status "PENDING | ACCEPTED | REVOKED | EXPIRED"
        timestamptz expires_at
        timestamptz accepted_at
    }
    RESTAURANTS {
        uuid id PK
        uuid tenant_id FK
        varchar name
        text description
        varchar logo_url
        varchar status
        timestamptz created_at
    }
    BRANCHES {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK
        varchar name
        varchar code "UK(tenant_id, code)"
        varchar address
        varchar phone
        varchar email
        varchar timezone
        decimal service_charge_rate "e.g. 0.1000"
        decimal tax_rate "e.g. 0.1800"
        boolean qr_ordering_enabled
        boolean qr_auto_accept
        varchar status "ACTIVE | INACTIVE"
        timestamptz created_at
    }
    BRANCH_ORDER_COUNTERS {
        uuid branch_id PK "PK(branch_id, business_date)"
        date business_date PK
        uuid tenant_id FK
        int last_value
    }
    MENU_CATEGORIES {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK
        varchar name
        int display_order
        boolean is_active
    }
    MENU_ITEMS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK
        uuid category_id FK "same restaurant"
        varchar name
        text description
        decimal base_price
        varchar image_url
        int display_order
        boolean is_active
        timestamptz updated_at
    }
    BRANCH_MENU_ITEMS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK "branch and item in same restaurant"
        uuid branch_id FK "UK(branch_id, menu_item_id)"
        uuid menu_item_id FK
        decimal price_override "null = use base_price"
        boolean is_available
    }
    MODIFIER_GROUPS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK
        varchar name
        int min_selections
        int max_selections
        boolean is_active
    }
    MODIFIER_OPTIONS {
        uuid id PK
        uuid tenant_id FK
        uuid modifier_group_id FK
        varchar name
        decimal additional_price
        int display_order
        boolean is_active
    }
    ITEM_MODIFIER_GROUPS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK "item and group in same restaurant"
        uuid menu_item_id FK "UK(menu_item_id, modifier_group_id)"
        uuid modifier_group_id FK
        int display_order
    }
    DINING_TABLES {
        uuid id PK
        uuid tenant_id FK
        uuid branch_id FK
        varchar table_number "UK(branch_id, table_number)"
        int capacity
        varchar qr_token UK "random, >= 128 bits"
        varchar status "ACTIVE | INACTIVE"
    }
    CUSTOMERS {
        uuid id PK
        uuid tenant_id FK
        varchar name
        varchar phone "UK(tenant_id, phone)"
        citext email
        timestamptz created_at
    }
    ORDERS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK "= branch's restaurant"
        uuid branch_id FK
        uuid table_id FK "required for QR DINE_IN"
        uuid customer_id FK
        uuid created_by FK "null for QR orders"
        varchar order_number "UK(branch_id, order_number)"
        date business_date
        varchar order_type "DINE_IN | TAKEAWAY | PICKUP"
        varchar source "POS | QR"
        varchar status
        varchar payment_status
        varchar customer_name
        varchar customer_phone
        text notes
        decimal subtotal
        decimal discount_amount
        varchar discount_reason
        decimal service_charge_rate "snapshot"
        decimal service_charge_amount
        decimal tax_rate "snapshot"
        decimal tax_amount
        decimal total_amount
        decimal paid_amount "net of refunds"
        varchar public_token UK "customer tracking"
        varchar idempotency_key "UK(branch_id, idempotency_key)"
        varchar cancellation_reason
        uuid cancelled_by FK
        int version "optimistic lock"
        timestamptz created_at
        timestamptz accepted_at
        timestamptz ready_at
        timestamptz completed_at
        timestamptz cancelled_at
        timestamptz updated_at
    }
    ORDER_ITEMS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK "order and item in same restaurant"
        uuid order_id FK
        uuid menu_item_id FK
        varchar item_name "snapshot"
        decimal unit_price "snapshot, branch price"
        int quantity "CHECK > 0"
        decimal modifiers_total
        decimal line_total
        text special_instructions
    }
    ORDER_ITEM_MODIFIERS {
        uuid id PK
        uuid tenant_id FK
        uuid restaurant_id FK
        uuid order_item_id FK "UK(order_item_id, modifier_option_id)"
        uuid modifier_group_id FK "option must belong to this group"
        uuid modifier_option_id FK
        varchar group_name "snapshot"
        varchar option_name "snapshot"
        decimal additional_price "snapshot"
    }
    ORDER_STATUS_HISTORY {
        uuid id PK
        uuid tenant_id FK
        uuid order_id FK
        varchar previous_status "null on creation"
        varchar new_status
        uuid changed_by FK "null = customer/system"
        varchar reason
        timestamptz changed_at
    }
    PAYMENTS {
        uuid id PK
        uuid tenant_id FK
        uuid branch_id FK
        uuid order_id FK
        varchar payment_type "PAYMENT | REFUND"
        varchar method "CASH | CARD"
        varchar status "SUCCESS | FAILED | VOIDED"
        decimal amount "CHECK > 0"
        decimal tendered_amount "cash only"
        decimal change_amount "cash only"
        varchar reference "terminal approval code"
        uuid refunded_payment_id FK "same order only"
        varchar idempotency_key
        uuid recorded_by FK
        text notes
        timestamptz paid_at
        timestamptz created_at
    }
    AUDIT_LOGS {
        uuid id PK
        uuid tenant_id FK "null = platform action"
        uuid actor_user_id FK
        varchar action "e.g. ORDER_CANCELLED"
        varchar entity_type
        uuid entity_id
        jsonb details
        inet ip_address
        timestamptz created_at
    }
```

### 8.2 Entities

| Entity | Purpose |
|---|---|
| tenants | SaaS customer accounts with currency and default timezone |
| users | Login identities; `platform_role` marks SUPER_ADMIN |
| refresh_tokens | Hashed, rotating refresh tokens |
| password_reset_tokens | Hashed, single-use password-reset links (FR-075); per user, no `tenant_id` |
| tenant_memberships | User's role in a tenant; `all_branches` flag |
| branch_memberships | Branch restrictions for a membership |
| user_invitations | Pending staff invitations (hashed token) |
| restaurants | Brands owned by a tenant |
| branches | Outlets with timezone, tax, service-charge and QR settings |
| branch_order_counters | Per-branch daily order-number counters |
| menu_categories | Restaurant menu categories |
| menu_items | Restaurant menu items with base price |
| branch_menu_items | Branch price override and availability |
| modifier_groups | Option groups (e.g. Size, Extras) with min/max |
| modifier_options | Options with additional price |
| item_modifier_groups | Links items to modifier groups |
| dining_tables | Branch tables and QR tokens |
| customers | Optional guest details (name, phone) per tenant |
| orders | Order header, totals, rates, status, payment status |
| order_items | Item snapshots |
| order_item_modifiers | Modifier snapshots |
| order_status_history | Order lifecycle changes |
| payments | Payments and refunds |
| audit_logs | Important administrative and operational actions |

### 8.3 Key Constraints

**Tenant isolation**

- Every tenant-owned parent table has `UNIQUE (tenant_id, id)`.
- Child tables reference parents with composite FKs, e.g. `orders (tenant_id, branch_id) → branches (tenant_id, id)`, `order_items (tenant_id, order_id) → orders (tenant_id, id)`, `branch_menu_items (tenant_id, menu_item_id) → menu_items (tenant_id, id)`.

**Uniqueness**

- `tenants.slug`, `users.email` (case-insensitive via `citext`)
- `tenant_memberships (tenant_id, user_id)`
- `branch_memberships (membership_id, branch_id)`
- `branches (tenant_id, code)`
- `branch_menu_items (branch_id, menu_item_id)`
- `item_modifier_groups (menu_item_id, modifier_group_id)`
- `dining_tables (branch_id, table_number)` and `dining_tables.qr_token`
- `orders (branch_id, order_number)`, `orders.public_token`, `orders (branch_id, idempotency_key)`
- `payments (order_id, idempotency_key)`
- `customers (tenant_id, phone)` where phone is not null

**Checks**

- Money columns ≥ 0; `payments.amount > 0`; `order_items.quantity > 0`
- `0 ≤ min_selections ≤ max_selections`
- Rates between 0 and 1
- `orders.table_id IS NOT NULL` when `source = 'QR'`
- `orders.table_id IS NULL` when `order_type <> 'DINE_IN'`
- `payments.refunded_payment_id IS NOT NULL` if and only if `payment_type = 'REFUND'`
- Enum-like columns constrained with `CHECK (... IN (...))`

**Same-restaurant integrity (database-enforced)**

- `menu_items (restaurant_id, category_id) → menu_categories (restaurant_id, id)`
- `branch_menu_items` and `item_modifier_groups` carry `restaurant_id` and reference branches, items and modifier groups through `(restaurant_id, id)`, so they cannot mix restaurants.
- `orders (branch_id, table_id) → dining_tables (branch_id, id)` and `payments (branch_id, order_id) → orders (branch_id, id)` keep tables and payments in the order's branch.
- `orders.restaurant_id` is pinned to the branch's restaurant via `(restaurant_id, branch_id) → branches (restaurant_id, id)`.
- `order_items (restaurant_id, order_id) → orders (restaurant_id, id)` and `(restaurant_id, menu_item_id) → menu_items (restaurant_id, id)`: an order can only contain items of its own restaurant.
- `order_item_modifiers` reference `(order_item_id, restaurant_id)`, `(restaurant_id, modifier_group_id)` and `(modifier_group_id, modifier_option_id)`: the option belongs to the recorded group, in the order's restaurant. Assignment to the item is checked by the service (BR-030).
- `payments (order_id, refunded_payment_id) → payments (order_id, id)`: refunds stay within their order (BR-023).

**Not database-enforced (service rules with required tests):** modifier assignment, active flags and min/max (BR-030); refund type, method and amount limits (BR-023); invitation expiry (BR-036); `user_invitations.branch_ids` (JSON array, validated at issue and accept).

**Order number counter**

- The first order of a business date inserts the counter row with `last_value = 1`; later orders use `INSERT ... ON CONFLICT (branch_id, business_date) DO UPDATE SET last_value = branch_order_counters.last_value + 1 RETURNING last_value` inside the order transaction.

### 8.4 Main Indexes

| Table | Index | Supports |
|---|---|---|
| orders | `(tenant_id, branch_id, business_date DESC)` | Order history, reports |
| orders | `(branch_id, status)` partial, where status not terminal | POS and kitchen live lists |
| orders | `(table_id)` partial, where status not terminal | Table view |
| order_items | `(order_id)` | Order details |
| orders | `(tenant_id, restaurant_id, business_date DESC)` | Restaurant-level reports |
| user_invitations | `(expires_at)` partial, where `PENDING` | Expiry sweep |
| payments | `(order_id)`; `(tenant_id, branch_id, paid_at)` | Payment summary, reports |
| order_status_history | `(order_id, changed_at)` | Timeline |
| menu_items | `(restaurant_id, category_id, display_order)` | Menu display |
| branch_menu_items | `(branch_id)` | Public menu |
| tenant_memberships | `(user_id)` | Login and tenant switching |
| audit_logs | `(tenant_id, created_at DESC)` | Audit viewer |
| refresh_tokens | `(user_id)`, `(family_id)` | Revocation |
| password_reset_tokens | `(user_id)` | Revoking a user's earlier links |

Physical types, defaults and full DDL are defined in the Flyway migrations. `docs/database/schema-constraint-checks.sql` exercises the main isolation and business constraints with psql.

---

## 9. MVP Scope

### 9.1 Included in MVP

1. Authentication, session renewal and authorization.
2. Tenant registration and management; platform tenant administration.
3. Restaurant and branch management, including tax, service charge and QR settings.
4. Staff invitations, role and branch assignment.
5. Menu categories, items and modifiers.
6. Branch-specific availability and prices.
7. Dining tables, QR generation, download and regeneration.
8. POS order creation with discounts.
9. Customer QR ordering, acceptance and order tracking.
10. Kitchen display with real-time updates.
11. Cash and card payment recording, split payments, refunds and voids.
12. Order history, basic reports and audit log.

### 9.2 Planned for Later Versions

Ordered roughly by expected priority, informed by the OrderNow reference:

- Table sessions / consolidated table bill and in-place order editing.
- Thermal printer integration and multi-station kitchen routing (KOT by station).
- Bill splitting by item; call-waiter and request-bill buttons.
- Online payment gateway (e.g. PayHere, Stripe) and QR payments.
- Subscription plans, tenant billing and plan-based feature limits.
- Shifts, cash-drawer opening/closing balances.
- Inventory, recipe costing and low-stock alerts.
- Reservations and floor plans.
- Customer accounts, CRM, loyalty, promo codes and coupons.
- Delivery and marketplace integrations.
- Tax-inclusive pricing and multiple tax lines.
- Multi-language menus.
- Advanced analytics and branch comparisons.
- Offline-tolerant POS.
- Public API and webhooks.
- Dedicated mobile apps.
- PostgreSQL Row-Level Security as an additional isolation layer.

---

## 10. Acceptance Criteria

The MVP is functionally acceptable when:

1. A business can register and create a restaurant and branch.
2. An owner can invite users, assign roles and branches, and invitees can join.
3. The automated tenant-isolation suite passes: users cannot access other tenants' data through REST or WebSocket.
4. Branch-restricted users cannot access unassigned branches.
5. Authorized users can manage categories, items and modifiers.
6. Branches can configure item availability and prices.
7. Authorized users can create tables, download QR codes and regenerate tokens.
8. Customers can scan valid QR codes, see the correct branch menu and submit valid orders; invalid tokens are rejected.
9. Staff can accept and reject QR orders; customers can track status.
10. Cashiers can create POS orders.
11. The backend recalculates prices, modifiers, discounts, service charge, tax and totals according to BR-026, and rejects unavailable items.
12. Kitchen staff see accepted orders in real time and can update their status.
13. Invalid status transitions and stale updates are rejected.
14. Cashiers can record cash and card payments, including split payments; managers can record refunds and voids; payment status is derived correctly.
15. Repeated submissions with the same idempotency key create no duplicates.
16. Order, status and payment histories and audit entries are preserved.
17. Authorized users can view dashboard, sales, order and payment-method reports by business date.
18. The SUPER_ADMIN can suspend and reactivate a tenant with the effects of BR-031.
19. The application works on supported desktop and mobile browsers.

---

## 11. Decisions and Open Items

### 11.1 Resolved Decisions

| ID | Item | Decision |
|---|---|---|
| AD-01 | Initial market | Sri Lankan restaurants; currency and timezone configurable per tenant (branch timezone override) |
| AD-02 | Tenant structure | One tenant may own multiple restaurants |
| AD-03 | User accounts | A user may belong to multiple tenants |
| AD-04 | Branch access | Restricted by branch memberships unless `all_branches` |
| AD-05 | Customer accounts | Guest ordering only; optional name and phone |
| AD-06 | QR ordering | QR identifies branch and table; QR orders are always dine-in |
| AD-07 | POS payments | Cash and manually recorded card-terminal payments |
| AD-08 | Online payments | Deferred |
| AD-09 | Order acceptance | QR orders enter NEW and need staff acceptance unless branch auto-accept is on; POS orders are created ACCEPTED (BR-019, BR-020) |
| AD-10 | Payment policy | Partial and split payments allowed; no overpayment (cash change recorded separately); refunds by OWNER/MANAGER; paid orders must be refunded before cancellation (BR-022–BR-025) |
| AD-11 | Taxes and service charges | Per branch, tax-exclusive prices, service charge on dine-in only, tax on subtotal plus service charge, rates snapshotted (BR-026, BR-027) |
| AD-12 | Order numbering | `YYMMDD-NNN`, unique per branch (BR-033) |
| AD-13 | Reports | Sales, order, payment-method and top-item summaries by business date |
| AD-14 | User invitations | Single-use invitation links, shareable by copy and optionally emailed (FR-074) |
| AD-16 | Multiple orders per table | Allowed; billed separately until table sessions are added (BR-032) |
| AD-17 | Order completion vs payment | Independent; unpaid completed orders are flagged (BR-012) |
| AD-18 | Customer real-time updates | Polling by public token in MVP (ADR-05) |

### 11.2 Still Open

| ID | Item | Needed before |
|---|---|---|
| AD-15 | Formal production uptime target | Production deployment |
| AD-19 | Hosting provider and region (latency to Sri Lanka, data residency) | Deployment setup |
| AD-20 | Email provider for invitations and resets | FR-074 email delivery |
| AD-21 | Confirm default tax and service-charge rates with a local accountant, and whether any tax must apply differently to takeaway | Go-live with real restaurants |
| AD-22 | Whether CASHIER may apply small discounts (with a limit) | POS usability testing |
| AD-23 | Data retention and tenant data export after cancellation | Terms of service |

---

## 12. Future Enhancements

See Section 9.2 for the prioritised list. The architecture supports these without redesign: new modules attach to the modular monolith, plan-based limits can read from a future `subscriptions` table, and the event-after-commit pattern can feed webhooks and integrations.

---

## 13. Conclusion

This SRS defines the requirements for Serveflow's MVP: business setup, branch and menu management with modifiers, POS operations, customer QR ordering with acceptance and tracking, real-time kitchen processing, payment and refund recording, and basic reporting.

The system uses a Next.js frontend, a Spring Boot modular-monolith backend and PostgreSQL, with REST for operations and STOMP over WebSocket for real-time staff updates. Tenant isolation is enforced in both the application and the database schema.

This document is the requirements baseline. Significant changes to functionality, business rules or scope should be reviewed and agreed by the project team before implementation.
