# AGENTS.md — Fabric Widgets (Android repo `fabric-widgets`)

`CLAUDE.md` is a symlink to this file. Edit only this file. Keep it short: it loads every session. Bulky material lives under `docs/` and is linked.

## Do not hallucinate (every prompt, every session)
Never invent files, APIs, versions, package names, permissions, fields, credentials or requirements. If something is missing, unclear or contradictory, say so and ask. Label guesses **[Assumption]** and unchecked facts **[Verify]**. If it is not in the docs or code, say "not found".

## Goal
A native Android app (Kotlin, Compose, Glance) with realistic Linen and Denim woven-fabric home-screen widgets in Light and Dark. Free tier plus a one-time Pro unlock. Local-first, no accounts. A thin Spring Boot backend handles weather and purchase verification only.

## Ground rules
The full policy is in `POLICY_FILES.md` and applies to every prompt:

@POLICY_FILES.md

Summary: no hallucination; never resolve a conflict silently; plan before you change anything; build the minimum; review before commit; ask before installing anything missing; no dates; only the allowed permissions; never edit `docs/knowledge/`.

## Project context
- Repos: `fabric-widgets` (this Android repo) and `fabric-backend` (Spring Boot, sibling folder `../fabric-backend`). Both are local-only for now (no remote).
- 7 Gradle modules (target, per 01 §4): `app`, `core-fabric`, `core-data`, `core-network`, `core-design`, `feature`, `widgets`. Only `:app` exists today.
- Clean Architecture + MVVM, local-first. The UI goes through ViewModels and repositories only.
- Two runtimes: the Compose app, and launcher widgets (Glance + AndroidRemoteViews). They share definitions, configs and the Fabric Engine, not UI code.
- Dev style: issue-based, small PRs; Claude Code writes boilerplate; humans review Fabric Engine maths and billing line by line.
- Team of 3: Dev A (Android) owns `core-fabric`, widgets and Glance reviews; Devs B and C (Java/Spring) own the backend, then `core-data`, `core-network`, workers and billing. Claude Code Pro.

## Tools and versions
Rule: use the version that is installed. The "Target" column is the spec value, and is used only when installing something new. Add a row for every new tool or dependency.

| Item | Installed / in project | Target (spec) | Note |
|---|---|---|---|
| Android Studio | [Verify] | Quail 3 | |
| AGP | 9.3.3 | 9.3.2+ | |
| Gradle (wrapper) | 9.5.0 | 9.5.0+ | |
| JDK | 21.0.11 installed; Gradle daemon toolchain 25; `compileOptions` Java 11 | 17 | Mismatch, open (C4) |
| Kotlin | 2.2.10 | 2.4.20 [Verify] | Keep 2.2.10 until upgraded on purpose (C3) |
| compile / target / min SDK | 37 / 37 / 36 in `app/build.gradle.kts` | 36 / 36 / 31 | Decided: change to 36/36/31 in a `chore/` branch (C1) |
| Compose BOM | 2026.02.01 | Compose UI 1.13.1 | Which UI version this BOM maps to: [Verify] (C5) |
| Material 3 | via BOM | 1.5.0 | |
| Glance | not added | 1.2.0 | |
| Room | not added | 2.8.5 | |
| DataStore | not added | 1.2.1 | |
| Hilt | not added | 2.60 [Verify] | |
| WorkManager | not added | 2.12.0 [Verify] | |
| Navigation Compose | not added | 2.10.2 | |
| Retrofit / OkHttp | not added | 3.0.0 / 5.4.0 | |
| Play Billing | not added | 9.1.0 | |
| KSP | not added | 2.3.x [Verify] | |
| Spring Boot | backend not created | 4.2.0 | |
| Java (backend) | 21.0.11 installed | 25 | Java 25 not installed |
| PostgreSQL | Docker image `postgres:18.7` (tag exists on Docker Hub; not pulled) | 18.7 | Local dev only (`../fabric-backend/docker-compose.yml`) |
| Flyway | not added | managed by Spring Boot | |
| Docker | 29.9.3 | | Backend and local DB only |
| git | 2.47.1 | | |
| GitHub CLI (`gh`) | 2.106.1 | | Installed for issue/PR workflow (user scope, winget) |
| Python | 3.11.7 | 3 + Pillow/NumPy | Texture pipeline; Pillow/NumPy not checked |

## Git rules
The full policy is in `docs/knowledge/Git/GIT_WORKFLOW.md`. Commit with `/commit` (`.claude/commands/commit.md`).
GitHub branch protection is not enabled: it needs GitHub Pro for a private repo. Instead, after cloning, run `git config core.hooksPath .githooks`. The hooks block commits on `main`/`dev`/`prod` and any push to them. Never bypass them with `--no-verify`.
- Branches: `main` (integration), `dev` (staging / closed test), `prod` (production). All three are protected: never commit to them directly. The only exception was the bootstrap commit.
- Every change starts as a GitHub issue. Branch from `main`: `feature/<issue#>-<slug>`, `bugfix/<issue#>-<slug>`, `chore/<issue#>-<slug>`, `docs/<issue#>-<slug>`. Hotfix: `hotfix/<issue#>-<slug>` from `prod`.
- Feature → `main` by PR, squash merge. Promotion `main` → `dev` → `prod` by PR, merge commit. Never merge `main` straight to `prod`, and never merge `prod` back.
- `git pull --ff-only` before work. Sync from `main` often.
- Commit format `type(scope): summary`, at most 72 characters. Push only your own branch. A human merges PRs.
- Never commit keystores, `local.properties`, `.env*`, service-account JSON or secrets.

## Docker scope
Docker is for the backend and local PostgreSQL only (`../fabric-backend/docker-compose.yml`). Never use it for Android builds.

## Documentation index (read before answering)
| Topic | File |
|---|---|
| Anything (authoritative; wins on conflict) | `docs/knowledge/01_FINAL_SYSTEM_DESIGN.md` |
| Product requirements, stack | `docs/knowledge/project_spec.md` |
| Architecture summary | `docs/Architecture.md` |
| Fabric Engine, contrast, textures | `docs/knowledge/02_FABRIC_ENGINE_SPEC.md` |
| Widget definitions, registry, Free/Pro | `docs/knowledge/03_WIDGET_CATALOGUE.md` |
| Screens and flows | `docs/knowledge/04_SCREENS_AND_FLOWS.md` |
| Backend, weather, billing | `docs/knowledge/05_BACKEND_AND_BILLING.md` |
| Room, DataStore, backend DB | `docs/knowledge/DATABASE_DESIGN.md` |
| Versions, effort, spikes | `docs/knowledge/06_DELIVERY_PLAN.md`, `docs/knowledge/PLAN/PLAN_00` to `PLAN_06` |
| Git and commits | `docs/knowledge/Git/GIT_WORKFLOW.md` |
| Visual design | `docs/design/STYLE_GUIDE.md` |
| Current progress | `docs/project_status.md` |
| Built features | `docs/features/<feature>.md` |

## Docs maintenance
Whenever requirements or features change, update `docs/features/<feature>.md` (only for features that are built), `docs/Architecture.md` and `docs/project_status.md` in the same PR. Never edit `docs/knowledge/`.

## Skills (`.agents/skills/`, linked as `.claude/skills`)
- `backend-api-review` — review diffs that touch backend endpoints, DTOs or error shapes.
- `java-code-review` — review other Java changes.
- `new-widget` — the checklist for adding a widget definition end to end.

Add a new skill only after the same instruction has been given three times.
