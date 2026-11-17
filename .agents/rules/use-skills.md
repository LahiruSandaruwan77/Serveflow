# Workspace Rule: Use the installed skills (`.agents/skills`)

Every AI agent working on Serveflow **MUST** read and follow the relevant skills in
`.agents/skills/<name>/SKILL.md` before and during implementation — frontend and backend.

Serveflow is a **multi-tenant restaurant management SaaS** (QR ordering, POS, kitchen
display, payments, reports). Stack:

- **Frontend:** Next.js 16, React 19, TypeScript, Tailwind CSS 4 (`frontend/`)
- **Backend:** Spring Boot 4.1, Java 21, modular monolith, JPA + Flyway, Spring Security (`backend/`)
- **Database:** PostgreSQL 16
- **Design source of truth:** `design/demo-ui/` (Figma-made prototype)

Project rules in `CONTRIBUTING.md` and the SRS (`docs/srs/Serveflow_SRS.md`) always apply —
see `.agents/rules/docs-first.md`: read the relevant `docs/` sections before any task.
Where a skill's generic example conflicts with this stack or with `CONTRIBUTING.md`, follow
the project.

## Mandatory directives

### 0. Demo UI first (`demo-ui-reference`) — highest priority for UI
- See `.agents/rules/demo-ui-first.md`. For every component, page or dashboard, check
  `design/demo-ui` first; port it if it exists, otherwise build it in the same pattern
  with the `--sf-*` tokens.
- All other UI skills below refine quality and motion; they never replace the Demo UI look.

### 1. Quality floor (`impeccable`)
- Use `impeccable` for all frontend work: run `polish`, `typeset` and `harden` passes before
  delivering.
- Use `Operate` mode for working screens — POS, kitchen display, order lists, payments and
  dashboards: scanability, contrast, keyboard shortcuts and speed beat decoration.
- Test at the target sizes:
  - Customer QR menu and order tracking: phone width (375px).
  - POS and kitchen display: tablet (768–1024px) and 1366×768.
  - Owner/manager dashboard and platform admin: 1440px plus the Demo UI breakpoints.

### 2. Layout, styling and components
- **`ui-ux-pro-max`**: accessibility, spacing, tables/grids, forms, stack-specific practice.
- **`ui-styling`**: Tailwind 4 patterns and consistent use of the design tokens.
- **`design-system`**: keep tokens layered (primitive → semantic → component); the
  primitives are the Demo UI `--sf-*` tokens.
- **`design-taste-frontend`**: avoid generic, templated UI — within the Demo UI style.
- **`pick-ui-library`**: only for headless/accessible primitives (e.g. Radix, React Aria)
  that take our styling. No UI kit with its own look (MUI, Chakra, Bootstrap).
- **`brand`, `design`**: brand voice and visual assets.

### 3. Motion and interaction
- **`emil-design-eng`**, **`animate`**, **`apple-design`**: purposeful, tactile motion.
- **`animation-performance`**: only `transform` and `opacity`; stay inside 60fps.
- **`find-animation-opportunities`**, **`review-animations`**, **`improve-animations`**,
  **`animation-vocabulary`**: find, name and refine micro-interactions.
- **`remove-animations`**: no motion that slows high-frequency POS and kitchen workflows.
  Respect `prefers-reduced-motion`.
- **`ask-sonner`**: all toast notifications use Sonner, styled to the Demo UI toasts.

### 4. Prototyping and stress-testing
- **`prototype`**: validate a UX flow quickly before wiring real data.
- **`break-ui`**: test with worst-case data — long Sinhala/Tamil/English item names and
  modifiers, large LKR amounts, many order items, empty menus, 0 and 1000+ orders, slow or
  lost WebSocket connection.

### 5. Backend and API security (`secure-api-builder`)
Use `secure-api-builder` for every endpoint, query and real-time channel, applied the
Spring Boot way:
- **Validation:** request DTOs as Java `record`s with Bean Validation (`@Valid`,
  `@NotNull`, `@Size`, `@Positive`…). Reject unknown JSON fields
  (`FAIL_ON_UNKNOWN_PROPERTIES`). Validate path and query parameters too.
- **Queries:** Spring Data JPA / JPQL with bound parameters only — never build SQL by
  string concatenation. Schema changes only through new Flyway migrations.
- **Tenant isolation:** every tenant-owned query filters by `tenant_id` from the resolved
  tenant context, never from the request body. Every new tenant-scoped endpoint has tests
  proving another tenant and an unassigned branch get 404/403.
- **Auth:** 15-minute JWT access token plus rotating refresh cookie (ADR-03); role and branch
  checks on the server for every request (`@PreAuthorize` / authorization helper).
  STOMP CONNECT is authenticated and SUBSCRIBE is authorized.
- **Output:** return response DTOs, never JPA entities. Errors are RFC 9457 problem details
  with a stable `code`; no stack traces, SQL or internal paths.
- **Abuse protection:** rate limits on public QR and auth endpoints, timeouts on DB calls,
  `Idempotency-Key` on order creation and payments.
- **Money and time:** `BigDecimal` scale 2 `HALF_UP`, never `double`; UTC `Instant`, business
  date from the branch timezone.
- **Secrets:** from environment variables only; nothing real in `application.yml` or Git.

## Skills not used in this project
`mobile-native` (only for making customer QR pages feel native on phones), `write-swift`,
`animate-expo` (no native iOS / React Native app), `slides`, `banner-design` (marketing
only, not product UI).

---

## Execution rule
- Before any frontend, UI, animation or backend task, open the relevant
  `.agents/skills/<name>/SKILL.md` and follow it. For UI, always start with
  `demo-ui-reference`.
- Never ship generic, low-effort UI or an insecure endpoint when these guidelines exist.
