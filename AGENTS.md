# Agent instructions (Serveflow)

Instructions for AI coding agents (Claude Code, Codex, Cursor, Aider…) working in this repo.

## Always read first
1. `.agents/rules/docs-first.md` — **Docs first**: the project is built from `docs/`
   (SRS, ERD, roadmap). Read the relevant requirements before any task.
2. `.agents/rules/use-skills.md` — which skills to use for frontend and backend work.
3. `.agents/rules/demo-ui-first.md` — **Demo UI first**: check `design/demo-ui` before
   building any UI; port the design if it exists, otherwise build it in the same pattern.
4. `CONTRIBUTING.md` — branches, commits, PRs, definition of done, backend/frontend conventions.

## What Serveflow is (summary of `docs/srs/Serveflow_SRS.md`)
- Multi-tenant restaurant SaaS for Sri Lankan restaurants. Hierarchy: **Tenant → Restaurant → Branch**.
- Roles: SUPER_ADMIN (platform), OWNER, MANAGER, CASHIER, KITCHEN_STAFF; customers order as guests.
- MVP: auth + invitations, menu with modifiers and branch prices, tables + QR, POS and QR
  orders, kitchen display (STOMP), cash/card payments with split, refund and void, reports, audit.
- Order lifecycle `NEW → ACCEPTED → PREPARING → READY → COMPLETED` (+ `CANCELLED`); payment
  status is separate and derived (BR-024). Totals per BR-026, numbers `YYMMDD-NNN`.
- Isolation: shared schema, `tenant_id` + composite FKs, tenant in the URL path
  `/api/v1/tenants/{tenantId}/…`; other tenants' resources return 404.

Skills live in `.agents/skills/<name>/SKILL.md`. Open the relevant ones before starting a
task. For any UI task start with `.agents/skills/demo-ui-reference/SKILL.md`.

`.claude/skills` is a symlink to `.agents/skills`, so Claude Code loads them as native
skills (e.g. `/impeccable`, `/break-ui`). Edit skills only in `.agents/skills`. On Windows,
enable Developer Mode and `git config core.symlinks true` before cloning so the link works.

## Project at a glance
- `backend/` — Spring Boot 4.1, Java 21. Build and test with `./mvnw verify` (needs Docker).
- `frontend/` — Next.js 16, React 19, Tailwind 4. `npm run lint && npm run build`.
- `design/demo-ui/` — Figma-made design prototype. Reference only; never imported by the app.
- `docs/` — SRS, ERD, roadmap, database checks.

## Backend module layout
Each module is a package `lk.serveflow.<module>`:

```text
<module>/api        public: interfaces + records other modules may use
<module>/event      public: events other modules may listen to
<module>/internal/{controller,service,repository,model,dto,mapper,exception}   private to the module
shared/{config,persistence,web,exception,validation}   usable by every module; never imports from a module
```

- Other modules may import only `<module>.api` and `<module>.event`, never anything under
  `<module>.internal`. Reference another module's data by ID, not a JPA relationship.
- Entities and enums → `internal.model`; repositories → `internal.repository`.
- Create a sub-package only when it has classes. Tests go in the package of the class they test.

## Hard rules
- Work on a branch from `development`; never push to `main` or `development` directly.
- Conventional Commits; PRs target `development`.
- Never modify an applied Flyway migration — add a new `V<n>__*.sql`.
- Tenant-owned queries always filter by the resolved tenant, never by request-body input.
