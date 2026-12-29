
# AGENTS.md — Fabric Widgets (Android repo `fabric-widgets`)

`CLAUDE.md` is a symlink to this file. Edit only this file. Keep it short: it loads every session. Bulky material lives under `docs/` and is linked.

## Do not hallucinate (every prompt, every session)
Never invent files, APIs, versions, package names, permissions, fields, credentials or requirements. If something is missing, unclear or contradictory, say so and ask. Label guesses **[Assumption]** and unchecked facts **[Verify]**. If it is not in the docs or code, say "not found".

## Goal
A native Android app (Kotlin, Compose, Glance) with realistic Linen and Denim woven-fabric home-screen widgets in Light and Dark. Free tier plus a one-time Pro unlock. Local-first, no accounts. A thin Firebase backend (Cloud Functions in TypeScript, Firestore; decision D5) handles weather and purchase verification only.

## Ground rules
The full policy is in `POLICY_FILES.md` and applies to every prompt:

@POLICY_FILES.md

Summary: no hallucination; never resolve a conflict silently; plan before you change anything; build the minimum; review before commit; unit tests for every code change, passing, before commit; logs in every code change; ask before installing anything missing; no dates; only the allowed permissions; never edit `docs/knowledge/`.

## Project context
- Repos: `fabric-widgets` (this Android repo; GitHub `MannBingradiya/fabric-widgets`, private). `fabric-backend` (GitHub `MannBingradiya/fabric-backend`, private; Firebase: Cloud Functions 2nd gen in TypeScript, Firestore; `docs/decisions/D5_BACKEND_FIREBASE.md`) is built in its own repo and chat, and connected to the app later through `core-network`. No backend code in this repo.
- 7 Gradle modules (per 01 §4): `app`, `core-fabric`, `core-data`, `core-network`, `core-design`, `feature`, `widgets`. All exist (F1); all have code (`core-network` since #150: the MET Norway weather client). The debug-only F4 `:spike` sandbox was deleted after W1 (#87); its results are in `docs/spikes/SPIKE_LOG.md`.
- Clean Architecture + MVVM, local-first. The UI goes through ViewModels and repositories only.
- Two runtimes: the Compose app, and launcher widgets (Glance + AndroidRemoteViews). They share definitions, configs and the Fabric Engine, not UI code.
- Dev style: issue-based, small PRs; Claude Code writes boilerplate; humans review Fabric Engine maths and billing line by line.
- Team of 3: Dev A (Android) owns `core-fabric`, widgets and Glance reviews; Devs B and C (Java background; the backend is TypeScript on Firebase, D5) own the backend, then `core-data`, `core-network`, workers and billing. Claude Code Pro.

## Tools and versions
Rule: use the version that is installed. The "Target" column is the spec value, and is used only when installing something new. Add a row for every new tool or dependency.

| Item | Installed / in project | Target (spec) | Note |
|---|---|---|---|
| Android Studio | Quail 3 2026.1.3 Canary 3 | Quail 3 (stable) | Decided: keep the installed Canary build |
| AGP | 9.3.3 | 9.3.2+ | |
| Gradle (wrapper) | 9.5.0 | 9.5.0+ | |
| JDK | Temurin 21.0.11+10 installed (user scope, `JAVA_HOME`); Gradle daemon toolchain 21; `compileOptions` Java 21 | 17 | Decided: use the installed JDK 21 (C4 closed) |
| Kotlin | 2.2.10 | 2.4.20 [Verify] | Decided: keep 2.2.10 until upgraded on purpose (C3 closed) |
| compile / target / min SDK | 37 / 36 / 31 | 36 / 36 / 31 (01 §3) | Decided: compileSdk 37 because `core-ktx` 1.19.1 needs minCompileSdk 37; SDK platform 36 is not installed |
| Compose BOM | 2026.02.01 | Compose UI 1.13.1 | Which UI version this BOM maps to: [Verify] (C5) |
| Material 3 | via BOM | 1.5.0 | |
| Glance (`glance-appwidget`) | 1.2.0 | 1.2.0 | F4 (#48); `widgets` (`clock-an0`, P1a #78) |
| Room (+ `androidx.room` plugin) | 2.8.5 | 2.8.5 | F1; `core-data`; schema dir `core-data/schemas` |
| DataStore (`datastore-preferences`) | 1.3.0 | 1.3.0 | U1a (#122); `core-data` app settings |
| Hilt (Dagger) | 2.61 | 2.60 [Verify] | F1; `app`, `core-data` (v0.5 D1), `widgets`, `feature` (U1a); latest stable, needs AGP 9 |
| Robolectric | 4.18.1 | 4.18.1 (latest stable; 4.19 is beta) | v0.5 D1 (#66); `testImplementation` only: `core-data` (Room DAO and repository tests) and `core-fabric` (v0.5 E1, #70: bake pixel tests with `GraphicsMode.NATIVE`), `widgets`, `feature` (U1a, #122: Compose UI tests with `ui-test-junit4`), `app` (T1, #146: permission allowlist on the merged manifest) |
| kotlinx-coroutines (core, android) | 1.11.0 | 1.11.0 (latest stable; 1.12.0 is RC) | v0.5 E1 (#70); `core-fabric` (`api` core, `implementation` android): off-thread bake on `Dispatchers.Default`; needs Kotlin stdlib 2.2.20 |
| Pillow, numpy (Python, local dev tools) | Pillow 11.1.0, numpy 2.4.6 (already installed on this PC) | | v0.5 E3 (#72); `scripts/tiles/build_tiles.py` texture pipeline and its tests only; not used in CI (CI checks the committed tiles in Kotlin) |
| WorkManager | 2.12.0 | 2.12.0 | F1; `core-data`; needs minSdk 24 |
| kotlinx.serialization | plugin 2.2.10, json 1.9.0 | | F1; `core-data`; json 1.10+ needs Kotlin 2.3 |
| Navigation Compose | 2.10.2 | 2.10.2 | U1a (#122); `feature` app shell |
| Hilt Navigation Compose | 1.4.0 | 1.4.0 | U1a (#122); `feature` (`hiltViewModel`) |
| Lifecycle ViewModel Compose | 2.11.1 (lifecycle version) | 2.11.1 | U1a (#122); `feature` |
| Retrofit / OkHttp | not added | 3.0.0 / 5.4.0 | |
| Play Billing | not added | 9.1.0 | |
| Timber | 5.0.1 | | Logging (#45), added in #48; `:app` (`LogSetup`, DebugTree), `core-data`, `core-fabric`, `widgets`, `feature`; other modules add it with their first code |
| KSP | 2.3.15 | 2.3.x | F1; needs Kotlin Gradle Plugin 2.2.10+; skip 2.3.13 (defect) |
| detekt (Gradle plugin `dev.detekt`) | 2.0.0-alpha.8 | | F2 CI (#17); all modules via root build; only the 2.0 alphas support AGP 9 built-in Kotlin |
| ktlint-gradle (`org.jlleitschuh.gradle.ktlint`) | 15.0.1 | | F2 CI (#17); all modules; `.editorconfig` style `android_studio`; CI checks only |
| JaCoCo (AGP built-in `enableUnitTestCoverage`) | via AGP 9.3.3 | | F2 CI (#17); thresholds in `config/coverage.properties`, checked by `scripts/coverage_verify.py` |
| diff-cover (Python, CI only) | 12.0.0 | | F2 CI (#17); new-code coverage; installed by pip in CI |
| gitleaks-action | v3.0.0 (SHA-pinned) | | F2 CI (#17); secret scan; no licence key for a personal-account repo |
| Backend stack | lives in `fabric-backend` | | Firebase (D5): Cloud Functions 2nd gen, TypeScript, Node.js 22, Firestore, Emulator Suite; its tools are recorded in that repo's `AGENTS.md`. Replaces Spring Boot, backend Java, PostgreSQL and Flyway |
| Docker | 29.10.2 installed | | Not used by this repo, and not needed by the Firebase backend |
| git | 2.56.1 | | Decided: keep the installed version |
| GitHub CLI (`gh`) | 2.106.1 | | Installed for issue/PR workflow (user scope, official zip) |
| Python | 3.11.7 (user scope); Pillow 11.1.0; NumPy 2.4.6 | 3 + Pillow/NumPy | Texture pipeline; NumPy unused so far (the F4 `s6_compare.py` user of Pillow was deleted with `:spike`, #87) |
| caveman (Claude Code plugin) | 5.1.0 (commit c5fea1e), user scope | | Terse replies; from `juliusbrussee/caveman`; SessionStart hook needs Node |
| Node.js | v24.18.0 (user scope) | | For the caveman SessionStart hook only |

## Unit tests (mandatory before commit)
Every task, feature, functionality or code change gets unit tests before it is committed (`POLICY_FILES.md` §11). Tests go in the same commit and PR, and must pass before `/commit`. No tests or failing tests: no commit. Docs-only or config-only changes are exempt.

## Logging (mandatory in code)
Every code change adds logs as `docs/logging.md` requires (`POLICY_FILES.md` §12): Timber only, every function logs, `w`/`e` with the exception on every failure, and never coordinates, city, tokens, install id or personal data. Production destination and on-device log file are deferred to before go-live (#46).

## Git rules
The full policy is in `docs/knowledge/Git/GIT_WORKFLOW.md`. Commit with `/commit` (`.claude/commands/commit.md`).
GitHub branch protection is not enabled: it needs GitHub Pro for a private repo. Instead, after cloning, run `git config core.hooksPath .githooks`. The hooks block commits on `main`/`dev`/`prod` and any push to them. Never bypass them with `--no-verify`.
- Branches: `main` (integration), `dev` (staging / closed test), `prod` (production). All three are protected: never commit to them directly. The only exception was the bootstrap commit.
- Every change starts as a GitHub issue. Branch from `main`: `feature/<issue#>-<slug>`, `bugfix/<issue#>-<slug>`, `chore/<issue#>-<slug>`, `docs/<issue#>-<slug>`. Hotfix: `hotfix/<issue#>-<slug>` from `prod`.
- Feature → `main` by PR, squash merge. Promotion `main` → `dev` → `prod` by PR, merge commit. Never merge `main` straight to `prod`, and never merge `prod` back.
- `git pull --ff-only` before work. Sync from `main` often.
- Commit format `type(scope): summary`, at most 72 characters. Push only your own branch.
- Claude does the git work for every change: pull, issue, branch, commit, push, PR. Claude merges a PR into `main` (squash) only after the user replies "merge #N" for that PR, having first shown the diff summary and test results. Promotion `main` → `dev` → `prod` happens only on the user's explicit instruction. After a merge: `git pull --ff-only` on `main` and delete the local branch.
- Never commit keystores, `local.properties`, `.env*`, service-account JSON or secrets.
- CI: every PR into `main`, `dev` or `prod` runs "CI Gate" (`ci.yml`) and "Rules Gate" (`repo-rules.yml`); both must be green before asking for "merge #N". On GitHub Free they cannot block a merge on the server. Details: `docs/features/ci.md`. Human guide: `CONTRIBUTING.md`.
- PRs open as draft; push freely while draft, then run local checks and `gh pr ready N` for one full CI run. Heavy CI is skipped for draft, docs-only and `dev → prod` PRs (`scripts/ci_scope.py`).

## Docker scope
Docker is not used by this repo. Never use it for Android builds. The Firebase backend uses the Firebase Emulator Suite instead (D5).

## Documentation index (read before answering)
| Topic | File |
|---|---|
| Anything (authoritative; wins on conflict) | `docs/knowledge/01_FINAL_SYSTEM_DESIGN.md` |
| Product requirements, stack | `docs/knowledge/project_spec.md` |
| Architecture summary | `docs/Architecture.md` |
| Fabric Engine, contrast, textures | `docs/knowledge/02_FABRIC_ENGINE_SPEC.md` |
| Widget definitions, registry, Free/Pro | `docs/knowledge/03_WIDGET_CATALOGUE.md` |
| Screens and flows | `docs/knowledge/04_SCREENS_AND_FLOWS.md` |
| Backend, weather, billing | `docs/knowledge/05_BACKEND_AND_BILLING.md`; platform, data model and backend phases: `docs/decisions/D5_BACKEND_FIREBASE.md` (wins over the knowledge base on stack, database and hosting) |
| Room, DataStore | `docs/knowledge/DATABASE_DESIGN.md` (backend data: Firestore, D5 §5.6) |
| Versions, effort, spikes | `docs/knowledge/06_DELIVERY_PLAN.md`, `docs/knowledge/PLAN/PLAN_00` to `PLAN_06` |
| Git and commits | `docs/knowledge/Git/GIT_WORKFLOW.md`, `CONTRIBUTING.md` |
| Visual design | `docs/design/STYLE_GUIDE.md` |
| Asset licences (fonts, textures, wallpapers, icons) | `docs/licences/LICENCE_LEDGER.md` |
| CI, code quality, coverage | `docs/features/ci.md` |
| App screens, settings, design tokens | `docs/features/feature.md` |
| Pro unlock, Paywall, Pro gates | `docs/features/billing.md` |
| Application logging | `docs/logging.md` |
| Current progress | `docs/project_status.md` |
| Built features and modules (how they are used, workflows) | `docs/features/<name>.md`, then skill `feature-<name>` |

## Docs maintenance
Whenever requirements or features change, update `docs/features/<name>.md`, its `feature-<name>` skill, `docs/Architecture.md` and `docs/project_status.md` in the same PR. Never edit `docs/knowledge/`.

## Feature docs and feature skills
`docs/features/` is the source for one skill per built feature or module, so each feature's usage and workflows are easy to find.
- When a feature or module is built, write `docs/features/<name>.md` with: purpose; module(s) and key files; public entry points (classes, screens, providers, endpoints); main workflows step by step; data and permissions used; tests; known limits.
- In the same PR, generate `.agents/skills/feature-<name>/SKILL.md` from that doc: frontmatter `name` and a `description` saying when to use it, then the key files, the workflows, and a link back to the doc. The doc is the truth; the skill is a short index into it.
- No doc or skill for a feature that is not built yet.

## Skills (`.agents/skills/`, linked as `.claude/skills`)
- `backend-api-review` — review `fabric-backend` diffs that touch the HTTP API (handlers, request/response types, error shape, rate limiting, App Check).
- `functions-code-review` — review other `fabric-backend` TypeScript changes (Firestore transactions, scheduled jobs, migrations, config).
- `new-widget` — the checklist for adding a widget definition end to end.
- `feature-<name>` — one per built feature or module, generated from `docs/features/<name>.md`. Built: `feature-ci`, `feature-logging`, `feature-core-data`, `feature-core-fabric`, `feature-core-network`, `feature-widgets`, `feature-feature` (app screens and `core-design` tokens), `feature-billing` (Pro unlock).

Add any other new skill only after the same instruction has been given three times. Feature skills are exempt from this rule.
