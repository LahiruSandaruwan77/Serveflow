
# Contributing

Serveflow is developed by a team of 2–4 developers using
a lightweight Git Flow branching strategy.

## Branch strategy

- `main` — Stable, tested project versions.
- `development` — Integration branch for completed features.
- `feat/<issue>-short-name` — New features.
- `fix/<issue>-short-name` — Bug fixes.
- `chore/<issue>-short-name` — Maintenance tasks.
- `docs/<issue>-short-name` — Documentation changes.
- `refactor/<issue>-short-name` — Code improvements.

Feature and maintenance branches normally start from
`development` and merge back into `development`.

Only tested, integrated changes are merged from
`development` into `main`.

Critical production fixes may branch from `main`, but
must also be incorporated into `development`.

## Workflow

1. Create a GitHub issue and add it to the project board:
   Backlog → Ready → In progress → In review → Done.

2. Update the local development branch:

   git switch development
   git pull --ff-only origin development

3. Create a short-lived feature branch:

   git switch -c feat/12-menu-categories

4. Implement the change and commit using Conventional Commits.

   Examples:
   - feat(menu): add category reordering
   - fix(ordering): reject invalid status transitions
   - test(database): isolate constraint tests

5. Push your branch and open a pull request targeting
   `development`.

6. Reference the relevant issue and SRS requirement IDs
   in the pull request.

7. Merge only when:
   - Required CI checks pass.
   - At least one teammate approves.
   - Merge conflicts are resolved.
   - The definition of done is satisfied.

8. Use squash merging and delete the feature branch
   after merging.

9. When the integrated changes are ready for release,
   create a pull request from `development` to `main`.

10. After review and successful CI checks, merge into
    `main`.

## Branch rules

- No direct pushes to `main` or `development`.
- Do not commit unfinished features directly to shared branches.
- Keep feature branches small and short-lived.
- Update feature branches from `development` when necessary.
- Never force-push shared branches.
- All code changes must follow the Definition of Done.

## Repository settings

Configure once in GitHub → Settings:

- Protect both `main` and `development` using GitHub Rulesets.
- Require pull requests before merging.
- Require 1 approving review where supported.
- Require successful backend and frontend CI checks.
- Block force pushes and branch deletion.
- Allow squash merging and automatically delete merged
  feature branches.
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
- **Constraint tests:** in a `@Transactional` test, make at most one statement the database rejects. PostgreSQL aborts the transaction after the first error, so later statements fail with `25P02` instead of the constraint you meant to test.
- **IDs:** UUIDs. Public tokens (QR, order tracking) are generated with `SecureRandom`, ≥128 bits, Base64URL.

## Database migrations

- Schema changes go in a new file: `backend/src/main/resources/db/migration/V<n>__<description>.sql`.
- **Never modify an applied or shared Flyway migration.**
  Once merged into `development` or `main`, fix schema
  changes using a new migration version.
- Two people may pick the same version number. Whoever merges second renumbers their file before merging.
- Every new tenant-owned table: `tenant_id`, `UNIQUE (tenant_id, id)`, composite FKs to parents, `CHECK` constraints for enum-like columns.

## Frontend conventions

- Server components by default; `"use client"` only where interaction needs it.
- All API calls go through `src/lib/api/client.ts`.
- Feature code lives in `src/features/<feature>/`; shared primitives in `src/components/ui/`.
- The backend is the source of truth for prices and totals; the UI only displays estimates.
