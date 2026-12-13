# Project Status — Fabric Widgets

No dates or deadlines. Progress is tracked by version only.

## End goal
A production-ready Android app with realistic Linen and Denim fabric widgets (22 core definitions in v1.0), Free plus a one-time Pro unlock, passing Google Play review, with a thin Spring Boot backend for weather and purchase verification.

## Accomplished
- Knowledge base: 01 v1.2 (authoritative), project spec, 02–06, DATABASE_DESIGN, PLAN_00–06, Git workflow and `/commit` command.
- Android Studio scaffold: single `:app` module, AGP 9.3.3, Gradle 9.5.0.
- Agent setup: `AGENTS.md` (+ `CLAUDE.md` link), `POLICY_FILES.md`, skills (`backend-api-review`, `java-code-review`, `new-widget`), `/commit` command.
- Docs: Architecture, style guide, this status file.
- Env templates: `local.properties.example`; backend `.env.example`, `docker-compose.yml` (PostgreSQL), `application*.properties`.
- GitHub issue/PR templates; `.gitignore` covers secrets.
- Local git repos for `fabric-widgets` and `fabric-backend` with `main`, `dev`, `prod` (no remote yet).
- GitHub CLI 2.106.1 installed.

## Current version
v0.1 — Foundation, started. No feature code yet.

## Next steps (v0.1)
1. `chore/`: set SDK levels to compile 36 / target 36 / min 31; align the JDK and Kotlin versions.
2. F1: create the 7 modules with Hilt, Compose, Room (schema export), kotlinx.serialization and WorkManager.
3. F2: CI (build, unit tests, lint) and version catalog entries.
4. F3: backend skeleton (health endpoint, error shape, Flyway, per-environment config).
5. F4: spikes S1–S8, each with a written result.
6. Start texture photography and the licence ledger; Play account approval in progress.

## Open decisions
- Weather provider and backend hosting.
- Raw purchase-token storage (DATABASE_DESIGN §7).
- Package and app name (`com.widgets.widgetsapp` in code vs proposed `com.loomwidgets.app`).
- Module dependency graph (Architecture §3, assumption).
- GitHub remotes (local-only for now).
- [Source needed] data from the original 02–06: preset hex values, accent table, stitch path functions, stretch definition names, wave split, Pro gate list.
- Play closed-test requirement for the account type [Verify].
