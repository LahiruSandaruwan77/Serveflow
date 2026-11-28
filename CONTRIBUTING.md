# Contributing
 
Serveflow is developed by a team of 2–4 developers using a lightweight Git Flow branching strategy.
 
## Branch strategy
 
| Branch | Purpose |
|---|---|
| `main` | Stable, tested project versions |
| `development` | Integration branch for completed features |
| `feat/<issue>-short-name` | New features |
| `fix/<issue>-short-name` | Bug fixes |
| `chore/<issue>-short-name` | Maintenance tasks |
| `docs/<issue>-short-name` | Documentation changes |
| `refactor/<issue>-short-name` | Code improvements |
| `hotfix/<issue>-short-name` | Critical fixes branched from `main` |
 
- Feature and maintenance branches start from `development` and merge back into `development`.
- Only tested, integrated changes are merged from `development` into `main`.
- Critical production fixes may branch from `main` as `hotfix/…`. After merging into `main`, merge `main` back into `development` so the fix is not lost.
## Merge methods
 
| Pull request | Merge method | Why |
|---|---|---|
| Feature branch → `development` | **Squash and merge** | One clean commit per feature |
| `development` → `main` | **Create a merge commit** | Keeps both branches sharing history, so later releases don't show old changes or conflicts |
| `hotfix/…` → `main` | **Squash and merge** | One commit per fix |
| `main` → `development` (after a hotfix) | **Create a merge commit** | Brings the fix back without rewriting history |
 
The rulesets enforce the allowed method on each branch.
 
## Workflow
 
1. Create a GitHub issue and add it to the project board: Backlog → Ready → In progress → In review → Done.
2. Update your local `development` branch:
```bash
git switch development
git pull --ff-only origin development
```
 
3. Create a short-lived feature branch:
```bash
git switch -c feat/12-menu-categories
```
 
4. Implement the change and commit using [Conventional Commits](https://www.conventionalcommits.org/), for example:
```text
feat(menu): add category reordering
fix(ordering): reject invalid status transitions
test(database): isolate constraint tests
```
 
5. Push your branch and open a pull request targeting `development`:
```bash
git push -u origin feat/12-menu-categories
```
 
6. Give the pull request a Conventional Commit title (it becomes the squash commit message) and reference the issue and SRS requirement IDs in the description.
7. Merge only when:
   - Required CI checks pass.
   - At least one teammate approves.
   - Merge conflicts are resolved.
   - The [definition of done](#definition-of-done) is satisfied.
8. Squash and merge. The feature branch is deleted automatically.
9. When the integrated changes are ready for release, open a pull request from `development` to `main`, titled for example `release: merge development into main`.
10. After review and successful CI checks, merge it with **Create a merge commit**.
## Branch rules
 
- No direct pushes to `main` or `development`.
- Do not commit unfinished features directly to shared branches.
- Keep feature branches small and short-lived (aim for 1–3 days).
- Update feature branches from `development` when necessary.
- Never force-push shared branches.
- All code changes must follow the definition of done.
## Repository settings
 
Configure once in GitHub → Settings.
 
**General → Pull Requests**
 
- Allow merge commits — default message: *Pull request title*.
- Allow squash merging — default message: *Pull request title and description*.
- Rebase merging off.
- Automatically delete head branches.
**Rules → Rulesets** (enforcement status: *Active*)
 
| Rule | `protect-development` | `protect-main` |
|---|---|---|
| Target | `development` | Default branch (`main`) |
| Restrict deletions | ✓ | ✓ |
| Block force pushes | ✓ | ✓ |
| Require a pull request | 1 approval, dismiss stale approvals, require conversation resolution | Same |
| Allowed merge methods | Squash | Merge |
| Require status checks | `Backend (build + tests)`, `Frontend (lint + build)`, branches up to date | Same |
 
**Other**
 
- **Collaborators:** add teammates with *Write* access.
- **Projects:** create a board and the milestones from `docs/ROADMAP.md`.
## Definition of done
 
- Behaviour matches the SRS; if it doesn't, the SRS is updated in the same pull request.
- Unit tests for logic (pricing, state transitions, permissions); integration tests for endpoints against real PostgreSQL.
-  Every new tenant-scoped endpoint has tests, built on the shared isolation test base, proving: no token → **401**, another tenant → **404**, an unassigned branch → **403**, and a role that isn't allowed → **403**.
- OpenAPI annotations updated; errors return problem details with a stable `code`.
- A request body that references another tenant's or restaurant's data returns **422** or **404**, never **500**.
- A schema change is a new Flyway migration, and `erd.mmd` and SRS section 8 are updated in the same pull request.
- Audit rows are written with `AuditLog.record(...)` (`lk.serveflow.audit.api`) and never contain passwords, tokens or token hashes.
- UI works at phone width (customer pages) and tablet width (POS, kitchen).
## Backend conventions
 
- **Build tool:** use the Maven wrapper (`./mvnw` on macOS/Linux, `.\mvnw.cmd` on Windows), not a locally installed `mvn`.
- **Module package layout** (`lk.serveflow.<module>`):

  ```text
  <module>/api        public: interfaces + records other modules may use
  <module>/event      public: events other modules may listen to
  <module>/internal/{controller,service,repository,model,dto,mapper,exception}   private to the module
  shared/{config,persistence,web,exception,validation}   usable by every module; never imports from a module
  ```

  - Entities and their enums go in `internal.model`, Spring Data repositories in `internal.repository`.
  - Create a sub-package only when it has classes.
  - Tests live in the package of the class they test (e.g. repository integration tests in `internal.repository`).
- **Module boundaries:** other modules may import only `<module>.api` and `<module>.event`, never anything under `<module>.internal`. Reference another module's data by ID (e.g. `userId` as a `UUID`), not with a JPA relationship.
- **Tenant scoping:** every repository query on tenant-owned data filters by `tenant_id` from the resolved tenant context — never from the request body.
- **Money:** `BigDecimal`, scale 2, `RoundingMode.HALF_UP`. Never `double`.
- **Time:** `Instant`/`OffsetDateTime` in UTC; business date via the branch timezone.
- **Transactions:** order creation, status changes and payments each run in one transaction; WebSocket events publish after commit.
- **Constraint tests:** in a `@Transactional` test, make at most one statement the database rejects. PostgreSQL aborts the transaction after the first error, so later statements fail with `25P02` instead of the constraint you meant to test.
- **IDs:** UUIDs. Public tokens (QR, order tracking) are generated with `SecureRandom`, ≥128 bits, Base64URL.
## Database migrations
 
- Schema changes go in a new file: `backend/src/main/resources/db/migration/V<n>__<description>.sql`.
- **Never modify an applied or shared Flyway migration.** Once merged into `development` or `main`, fix schema changes with a new migration version.
- Two people may pick the same version number. Whoever merges second renumbers their file before merging.
- Every new tenant-owned table: `tenant_id`, `UNIQUE (tenant_id, id)`, composite FKs to parents, `CHECK` constraints for enum-like columns.
## Frontend conventions
 
- Server components by default; `"use client"` only where interaction needs it.
- All API calls go through `src/lib/api/client.ts`.
- Feature code lives in `src/features/<feature>/`; shared primitives in `src/components/ui/`.
- The backend is the source of truth for prices and totals; the UI only displays estimates.
 