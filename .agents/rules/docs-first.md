# Rule: Docs first (mandatory for all work)

Serveflow is built from the documents in `docs/`. They are the source of truth for **what**
to build. Code, issues and AI suggestions follow the docs, not the other way round.

## Before starting any task

1. Read the parts of `docs/` that the task touches (map below). At minimum: the relevant
   FR / BR / UC / NFR entries in `docs/srs/Serveflow_SRS.md`.
2. Check the data model in `docs/erd/erd.mmd` and the Flyway migrations in
   `backend/src/main/resources/db/migration/` for every table you read or write.
3. Check `docs/ROADMAP.md` for the milestone and the suggested scope of the task.
4. Follow the Architecture Decisions (SRS 2.3, ADR-01 … ADR-13) and the Permission Matrix
   (SRS 2.5). Do not invent a different approach.
5. Reference the requirement IDs (e.g. `FR-032, BR-026, UC-03`) in the PR description and,
   where useful, in test names.

## Where to look

| Task area | SRS sections | Also read |
|---|---|---|
| Login, tokens, roles, tenant/branch access | 2.3 (ADR-02, ADR-03), 2.5, 3.1, BR-001–BR-004, NFR-001–NFR-008 | `SecurityConfig.java` |
| Registration, tenants, restaurants, branches | 3.2, BR-002, BR-017, BR-031, UC-01 | ERD: tenants, restaurants, branches |
| Staff and invitations | 3.3, BR-036, UC-10 | ERD: tenant_memberships, branch_memberships, user_invitations |
| Menu, modifiers, branch prices | 3.4, BR-005, BR-006, BR-030, BR-035, UC-02 | ERD: menu_*, modifier_*, branch_menu_items |
| Tables and QR | 3.5, BR-015, NFR-029 | ERD: dining_tables |
| Orders, pricing, numbering | 3.6, BR-007–BR-011, BR-019–BR-022, BR-026–BR-028, BR-032–BR-033, ADR-08–ADR-10, UC-03, UC-05 | ERD: orders, order_items, order_item_modifiers, branch_order_counters |
| Customer QR ordering and tracking | 3.7, BR-008, ADR-05, UC-04 | `frontend/src/app/q`, `frontend/src/app/o` |
| Kitchen display and real time | 3.8, 5.3, BR-018, BR-034, ADR-04, UC-06 | — |
| Payments, refunds, voids | 3.9, BR-012, BR-013, BR-023–BR-025, UC-07, UC-08 | ERD: payments |
| Reports and dashboard | 3.10, BR-028, UC-09 | Demo UI Phase 2 dashboards |
| Audit and status history | 3.11, BR-016 | ERD: audit_logs, order_status_history |
| Platform admin | 2.4.1, 3.12, BR-031, UC-11 | — |
| API shape and errors | 5.2, ADR-13 | `GlobalExceptionHandler.java`, `lib/api/client.ts` |
| Schema changes | 8.2–8.4 | `docs/database/*.sql`, `CONTRIBUTING.md` → Database migrations |
| Scope questions | 9.1 (MVP), 9.2 (later), 10 (acceptance), 11.2 (open items) | — |

## Rules

- **Stay in MVP scope (SRS 9.1).** Anything listed in 9.2 (table bills, gateways,
  inventory, loyalty, offline POS…) is out of scope unless the team agrees to it first.
- **Business rules are not optional.** Every BR marked "Required tests" must have those
  tests in the same PR as the feature.
- **If the code must differ from the docs**, update the SRS/ERD in the same PR and say why
  (Definition of done). Never let docs and code silently disagree.
- **If the docs are unclear or an item is still open (SRS 11.2)**, stop and ask the team
  instead of guessing. Note the question in the PR or issue.
- UI look comes from `design/demo-ui` (see `demo-ui-first.md`); UI **behaviour and data**
  come from the SRS.
