# Agent instructions (Serveflow)

Instructions for AI coding agents (Claude Code, Codex, Cursor, Aider…) working in this repo.

## Always read first
1. `.agents/rules/use-skills.md` — which skills to use for frontend and backend work.
2. `.agents/rules/demo-ui-first.md` — **Demo UI first**: check `design/demo-ui` before
   building any UI; port the design if it exists, otherwise build it in the same pattern.
3. `CONTRIBUTING.md` — branches, commits, PRs, definition of done, backend/frontend conventions.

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

## Hard rules
- Work on a branch from `development`; never push to `main` or `development` directly.
- Conventional Commits; PRs target `development`.
- Never modify an applied Flyway migration — add a new `V<n>__*.sql`.
- Tenant-owned queries always filter by the resolved tenant, never by request-body input.
