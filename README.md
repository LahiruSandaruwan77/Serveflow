# Serveflow

Multi-tenant restaurant management SaaS: QR ordering, POS, kitchen display, payments and reports.

- Requirements: [`docs/srs/Serveflow_SRS.md`](docs/srs/Serveflow_SRS.md)
- Data model: [`docs/erd/erd.mmd`](docs/erd/erd.mmd) ([image](docs/erd/erd.png))
- Plan: [`docs/ROADMAP.md`](docs/ROADMAP.md)
- How we work: [`CONTRIBUTING.md`](CONTRIBUTING.md)
- Design reference: [`design/demo-ui/`](design/demo-ui/) (Figma prototype — check here first for any UI)
- AI agent rules and skills: [`AGENTS.md`](AGENTS.md), [`.agents/`](.agents/)

## Repository layout

```
serveflow/
├── backend/                 Spring Boot 4.1 API (Java 21, modular monolith)
│   └── src/main/java/lk/serveflow/
│       ├── identity/        users, login, tokens, invitations
│       ├── tenancy/         tenants, restaurants, branches, memberships, tenant context
│       ├── platform/        SUPER_ADMIN tenant administration
│       ├── menu/            categories, items, modifiers, branch overrides
│       ├── tables/          dining tables and QR tokens
│       ├── ordering/        orders, pricing, numbering, lifecycle
│       ├── kitchen/         kitchen display
│       ├── payments/        payments, refunds, voids
│       ├── reporting/       dashboard and reports
│       ├── audit/           audit log
│       ├── notification/    WebSocket (STOMP) events
│       └── shared/          security, error handling, common types
├── frontend/                Next.js 16 app (React 19, TypeScript, Tailwind 4)
│   └── src/
│       ├── app/             routes (see table below)
│       ├── components/      shared UI
│       ├── features/        feature code (menu, orders, …)
│       └── lib/api/         API client
├── docs/                    SRS, ERD, database checks, roadmap
├── design/demo-ui/          Figma-made UI prototype (reference only, never imported by the app)
├── .agents/                 AI agent rules and skills (.claude/skills is a symlink to .agents/skills)
├── docker-compose.yml       local PostgreSQL
└── .github/                 CI, Dependabot, PR and issue templates
```

### Frontend routes

| Route | Interface | Users |
|---|---|---|
| `/login`, `/register` | Auth and business registration | Staff, new owners |
| `/admin` | Platform admin | SUPER_ADMIN |
| `/t/{tenantId}/…` | Restaurant dashboard | OWNER, MANAGER |
| `/t/{tenantId}/b/{branchId}/pos` | POS | CASHIER, MANAGER |
| `/t/{tenantId}/b/{branchId}/kitchen` | Kitchen display | KITCHEN_STAFF |
| `/q/{qrToken}` | Customer QR menu (short path keeps QR codes simple) | Customers |
| `/o/{publicToken}` | Customer order tracking | Customers |

## Prerequisites

- JDK 21 (Temurin recommended)
- Maven 3.9+ (only needed once to generate the Maven wrapper)
- Node.js 22 LTS
- Docker Desktop (local PostgreSQL and Testcontainers)

## First-time repository setup (do once)

1. Create an **empty** repository on GitHub named `serveflow` (no README, .gitignore or licence).
2. From this folder:

```bash
git init -b main

# Maven wrapper (so everyone uses the same Maven version)
(cd backend && mvn -N wrapper:wrapper -Dmaven=3.9.11)

# Frontend lockfile
(cd frontend && npm install)

git add .
git commit -m "chore: initial project scaffold"
git remote add origin git@github.com:<your-username>/serveflow.git
git push -u origin main
```

The scaffold was generated offline, so the Maven wrapper and `package-lock.json` are created in this step rather than shipped.

Then configure the GitHub repository as described in [CONTRIBUTING.md → Repository settings](CONTRIBUTING.md#repository-settings).

## Running locally

```bash
# Database → localhost:5433 (not 5432, so it never clashes with a local PostgreSQL install)
docker compose up -d

# Backend → http://localhost:8080  (Swagger UI: /swagger-ui.html, health: /actuator/health)
cd backend
./mvnw spring-boot:run

# Frontend → http://localhost:3000
cd frontend
cp .env.example .env.local
npm run dev
```

The home page shows an "API online" indicator once the frontend can reach the backend.

When run from `backend/`, Spring Boot also starts the Compose database automatically.

`./mvnw spring-boot:run` uses the `dev` profile (`application-dev.yml`): a development-only JWT secret and a non-`Secure` refresh cookie so login works over `http://localhost`. Anywhere else, set `JWT_SECRET` to at least 32 random bytes (e.g. `openssl rand -base64 48`); the backend refuses to start without it. Also set `FRONTEND_BASE_URL` to the frontend's address (e.g. `https://app.serveflow.lk`); invitation links are built from it, and the backend refuses to start without it (the `dev` profile uses `http://localhost:3000`).

## Testing

```bash
cd backend && ./mvnw verify        # unit + integration tests (needs Docker for Testcontainers)
cd frontend && npm run lint && npm run build
```

`docs/database/schema-constraint-checks.sql` is a psql script that inserts valid data and then attempts 11 cross-tenant and rule-breaking inserts, all of which must fail. Run it against an empty database after the migrations.

## Tech decisions

Architecture decisions are recorded in SRS Section 2.3 (ADR-01 … ADR-13). Key ones: shared schema with composite tenant foreign keys, tenant in the URL path, 15-minute JWT plus rotating refresh cookie, STOMP events after commit, `NUMERIC(12,2)` money, UTC timestamps with a per-branch business date.
