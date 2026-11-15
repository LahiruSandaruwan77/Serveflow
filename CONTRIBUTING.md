# Contributing

Team of 2–3 developers, one repository, GitHub Flow.

## Workflow

1. Every piece of work starts as a **GitHub issue** (use the templates) and sits on the project board: `Backlog → Ready → In progress → In review → Done`.
2. Create a short-lived branch from `main`:
   - `feat/<issue>-short-name` — e.g. `feat/12-menu-categories`
   - `fix/<issue>-short-name`
   - `chore/…`, `docs/…`, `refactor/…`
3. Commit using [Conventional Commits](https://www.conventionalcommits.org/): `feat(menu): add category reordering`, `fix(ordering): reject READY→NEW`. Scope = backend module or frontend feature.
4. Open a pull request early (draft is fine). Fill in the template and reference SRS IDs.
5. Merge when **CI is green** and **one teammate has approved**. Use **squash merge**; delete the branch.
6. Keep branches small — aim to merge within 1–3 days. Rebase on `main` if it falls behind.

Nobody pushes directly to `main`.

## Repository settings

Configure once in GitHub → Settings:

- **Branches → Add rule for `main`:** require a pull request, 1 approval, dismiss stale approvals, require status checks `Backend (build + tests)` and `Frontend (lint + build)`, require branches to be up to date, block force pushes.
- **General → Pull requests:** allow squash merging only; automatically delete head branches.
- **Collaborators:** add teammates with *Write* access.
- **Projects:** create a board and the milestones from `docs/ROADMAP.md`.

## Definition of done

- Behaviour matches the SRS; if it doesn't, the SRS is updated in the same PR.
- Unit tests for logic (pricing, state transitions, permissions); integration tests for endpoints against real PostgreSQL.
- Every new tenant-scoped endpoint has tests proving another tenant and an unassigned branch get **404/403**.
- OpenAPI annotations updated; errors return problem details with a stable `code`.
- UI works at phone width (customer pages) and tablet width (POS, kitchen).

## Backend conventions

- **Module boundaries:** a module exposes services and events from its top-level package; entities, repositories and internals live in sub-packages and are not used by other modules.
- **Tenant scoping:** every repository query on tenant-owned data filters by `tenant_id` from the resolved tenant context — never from the request body.
- **Money:** `BigDecimal`, scale 2, `RoundingMode.HALF_UP`. Never `double`.
- **Time:** `Instant`/`OffsetDateTime` in UTC; business date via the branch timezone.
- **Transactions:** order creation, status changes and payments each run in one transaction; WebSocket events publish after commit.
- **IDs:** UUIDs. Public tokens (QR, order tracking) are generated with `SecureRandom`, ≥128 bits, Base64URL.

## Database migrations

- Schema changes go in a new file: `backend/src/main/resources/db/migration/V<n>__<description>.sql`.
- **Never edit a migration that has been merged to `main`.** Fix forward with a new migration.
- Two people may pick the same version number. Whoever merges second renumbers their file before merging.
- Every new tenant-owned table: `tenant_id`, `UNIQUE (tenant_id, id)`, composite FKs to parents, `CHECK` constraints for enum-like columns.

## Frontend conventions

- Server components by default; `"use client"` only where interaction needs it.
- All API calls go through `src/lib/api/client.ts`.
- Feature code lives in `src/features/<feature>/`; shared primitives in `src/components/ui/`.
- The backend is the source of truth for prices and totals; the UI only displays estimates.
