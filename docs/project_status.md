# Project Status — Fabric Widgets

No dates or deadlines. Progress is tracked by version only.

## End goal
A production-ready Android app with realistic Linen and Denim fabric widgets (22 core definitions in v1.0), Free plus a one-time Pro unlock, passing Google Play review, with a thin Firebase backend (Cloud Functions in TypeScript, Firestore; D5) for weather and purchase verification.

## Accomplished
- Knowledge base: 01 v1.2 (authoritative), project spec, 02–06, DATABASE_DESIGN, PLAN_00–06, Git workflow and `/commit` command.
- Android Studio scaffold: single `:app` module, AGP 9.3.3, Gradle 9.5.0.
- Agent setup: `AGENTS.md` (+ `CLAUDE.md` link), `POLICY_FILES.md`, skills (`backend-api-review`, `java-code-review` (renamed `functions-code-review` with D5, #89), `new-widget`), `/commit` command.
- Rule: each built feature or module gets `docs/features/<name>.md` plus a generated `feature-<name>` skill.
- Docs: Architecture, style guide, this status file.
- Env template: `local.properties.example`.
- GitHub issue/PR templates; `.gitignore` covers secrets.
- Android repo on GitHub (`MannBingradiya/fabric-widgets`, private) with `main`, `dev`, `prod`; issue-based branch flow in use.
- GitHub CLI 2.106.1 installed.
- SDK levels set to compile 37 / target 36 / min 31 (issue #1, merged). Build, lint and unit tests pass.
- JDK aligned to the installed 21 (Gradle daemon and `compileOptions`); Kotlin kept at 2.2.10 (issue #11).
- Dev machine tools checked against the `AGENTS.md` table: JDK 21.0.11, Python 3.11.7 (Pillow 11.1.0, NumPy 2.4.6), Node v24.18.0 and gh 2.106.1 installed in user scope. Decided: keep git 2.56.1 and Android Studio Quail 3 2026.1.3 Canary 3; the backend uses Java 21 (superseded by D5: the backend is TypeScript on Firebase). Docker not installed yet (later found installed, 29.10.2; not needed by the Firebase backend).
- Package and app id decided: keep `com.widgets.widgetsapp` (replaces the proposed `com.loomwidgets.app`).
- F1: 7 modules created with the confirmed dependency graph; Hilt 2.61 (`:app`), KSP 2.3.15, Room 2.8.5 with schema directory, WorkManager 2.12.0, kotlinx.serialization 1.9.0 (issue #13). Build, lint and unit tests pass.

## Current version
v0.5 — Vertical slice (PLAN_02), started. v0.1 — Foundation, **closed** by user decision (#64).

v0.5 plan (approved): D1 Room v1, E2 colour and contrast guard, E1 Fabric Engine (bake off the main thread plus a bitmap cache), E3 tile pipeline (CC0 starter textures until own photos), E4 golden tests (own baked images as references), P1 pin flow (claim in the pin callback first), W1 `clock-an0` plus debug screen, B1 weather endpoint in a new backend repo (local proof; staging waits for hosting; platform changed to Firebase by D5, #89). Robolectric for DAO tests; device checks on the connected realme RMX3997 (Android 16) instead of a Pixel emulator (user decision, #91): no emulator image or hypervisor driver is installed.

v0.5 done:
- D1 (#66): Room schema v1 exported and committed (7 tables), DAOs, `WidgetRepository` (idempotent claim, quick-pick, delete, restore with overlapping ids, reconcile and orphan purge), `ConfigMigrator` with fabric range clamp, Hilt bindings; Robolectric 4.18.1 tests, `core-data` coverage 97% lines, 94% branches.
- E2 (#68): colour resolution and contrast guard in `core-fabric` (`docs/features/core-fabric.md`): 15 presets from the prototype palette (reproduces the 18-of-30 audit), resolver (shade, overrides, secondary text, thread), OKLCH lightness-only guard, build-gate test over every preset × appearance at shade 0 and ±30. User decisions: Slate Light base darkened 4% (`#5d7085`), shade clamped per preset where the guard cannot reach the minimums.
- E1 (#70): Fabric Engine in `core-fabric` (`docs/features/core-fabric.md`): `FabricSpec`, layers 0–9 in the 01 §6 order, 4 shapes, 3 stitch styles plus None (S6 geometry, glyph cache), `TileSource` (texture layers skipped until E3 tiles), `FabricRenderer` (bake on `Dispatchers.Default`, LRU bitmap cache), never-blank fallback. kotlinx-coroutines 1.11.0; Robolectric native graphics in `core-fabric` tests. Device timing (realme, preliminary, during a call): running stitch 4x2 79–217 ms, over the 100 ms budget for some presets; to be measured again. Found: prototype fold map is not seamless, so E3 tiles must be.
- E3 (#72): texture tiles in `core-fabric/src/main/assets/tiles/` (about 3.1 MB): Poly Haven CC0 `rough_linen` (shared by all Linen presets, 0.15 and 0.17 for Ivory/Pearl), `denim_fabric_03` (raw) and `denim_fabric_04` (wash), generated fold and warp maps; reproducible pipeline `scripts/tiles/build_tiles.py` (pinned SHA-256, 02 §7 steps, seamless); `AssetTileSource`; licence ledger rows Verified. Open: own photography to replace the shared linen; Dark presets look strongly mottled (same with prototype maps), to tune in E4 or design review; E1 timing re-run with real tiles.
- Contrast on baked pixels (#75, found by E4): after a bake the guard runs again against the average baked colour behind the text (patch inset 24 dp, 02 §6 step 1); `BakeResult.colors` carries the final text colours. Before, 7 of 12 golden bakes missed a minimum for secondary text or accent.
- E4 (#74): golden tests in `core-fabric`: 12 own bakes as references (3 presets × 3 stitches Light, plus 3 Dark), tolerance compare, record mode `-Pgolden.record`, failure images uploaded by CI, contrast on baked pixels. One-time prototype comparison recorded in the feature doc (information only): Ivory close in tone, Charcoal and Indigo differ in their large fold/streak shapes. Look locked as is; Dark tuning waits for a design review.
- P1a (#78): `:widgets` module with the `clock-an0` provider skeleton (Glance, cloth only; `docs/features/widgets.md`): render path (instance row, `FabricChoice` fabric JSON, exact-size bake with placeholder first), "not set up" state, delete and restore through `WidgetLifecycleWorker` (Glance forbids `goAsync()` in overrides), file deletion limited to app folders, bake eviction per instance. Next: P1b pin request, callback claim, `ConfigureActivity`, minimal debug screen, device check.
- P1b (#80): pin flow: `PinRequester` (pending row 2 min, `requestPinAppWidget` with success callback), `PinCallbackReceiver` claim, `ConfigureActivity` (claim or quick-pick of the five free presets, edge-to-edge), unset widget opens set-up on tap, minimal debug screen. Device (realme): callback claim confirmed (closes the S4 open item), two instances with their own fabrics; remove not confirmed: the launcher keeps the removed widget id, and WorkManager jobs are blocked after a swipe (#81).
- W1a (#83): `clock-an0` dial (prototype dial 0) and system-driven `AnalogClock` hour and minute hands over the cloth, in the colours guarded against the baked pixels; clock bitmaps drawn off the main thread; no second hand (01 §5). Device (realme): hands visible and moving, correct time, readable on Dark cloth.
- W1b (#85): v0.5 debug screen: material, appearance (Light, Dark, System), preset (all, Pro labelled), stitch, live preview of `clock-an0` (cloth plus dial and hands at the current time), "Add to home screen". Device (realme): preview follows each choice, pinned widget matches the preview.
- Backend platform (#89, decision D5, `docs/decisions/D5_BACKEND_FIREBASE.md`): the user moved the backend from Java Spring Boot + PostgreSQL to Firebase (Cloud Functions 2nd gen in TypeScript, Firestore, Secret Manager, Cloud Scheduler, Hosting rewrites). App contract unchanged; every backend rule mapped (two-level cache, Firestore lease for single-flight, HMAC-keyed Firestore rate-limit counters, document id = token hash, append-only migration scripts instead of Flyway, deny-all Firestore rules). App Check (Play Integrity) planned for v0.9; region still open. Backend phases 0–8 replace the backend parts of F3, B1 and M2.
- v0.5 exit device check (#95, realme RMX3997, Android 16; logs and database copies recorded): two `clock-an0` instances with different fabrics (Midnight and Ivory) kept their stored configs through an app force-stop and a phone restart (database rows identical before and after; cloth on screen confirmed by the user), so exit 2 is met on the realme. Bake time: 2x2 widget 292 px median 43.1 ms (ten pins 21.5–28.2 ms), preview 360 px median 42.1 ms with free memory; first bake of a process and memory pressure push it to 158–434 ms. Exit 4 not yet met: bursts of size updates baked up to 11 sizes per widget at 108–479 ms each; first read as a resize (#96, main-size rule), then traced to the launcher stepping through sizes while a widget is dragged or removed (#102, settle-then-bake). On the realme the fix turned 59 removal-burst updates into 1 bake (#104). Parallel start-up bakes (4 at 268–304 ms) are limited to 2 at once (#106; device re-check pending). Bake profile (#108, foreground benchmark on the realme): 4x2 42.6 ms, 3x3 58 ms, 4x5 157 ms, so the 4x2 budget is met by the engine; widget-process bakes ran 3–5 times slower while the launcher was in front. A real 4x2 resize is still to be measured. Removal released ids and ran cleanup this time (#81 updated). After boot the first update process logged nothing and the system held views for only 4 of 12 widgets until the next update.
- realme swipe check (#81): after a swipe from recents, widget updates and the cleanup job ran through WorkManager (no `prevent start`); with the #95 removal result, neither P1b problem repeated.
- Backend progress (separate repo `fabric-backend`, own chat): Phase 0 merged there (#4: repo setup for Firebase, CI with Node 22 and the Firestore emulator, Rules Gate for append-only migration scripts and deny-all `firestore.rules`, `BACKEND_HANDOFF.md`). Phase 1 tools approved by the user: Node.js 22 (user scope, alongside the installed v24), TypeScript, `firebase-tools`, `firebase-functions`, `firebase-admin`, a test runner (Vitest recommended), ESLint and a coverage tool; exact versions checked at install. Phase 1 (Firebase skeleton: Hosting rewrite, `api` function with health and the error shape, log wrapper, deny-all rules with a rules test, `lint`/`build`/`test:ci`) handed to the backend chat. Device checks use the realme instead of a Pixel emulator (#91).
- `:spike` deleted (#87) after W1, as planned: S1–S8 code, DM Sans, prototype-tile extraction. Results stay in `docs/spikes/SPIKE_LOG.md`. S7 was not measured; it is redone later with the real weather worker (user decision).

v0.1 exit criteria (PLAN_01) at close:
1. CI green on a clean checkout: met.
2. All 8 spikes have a recorded result: met. S1, S3, S6, S8 pass; S2 and S4 have a fallback chosen; S5 and S7 carried to v0.5 (allowed by PLAN_01).
3. Provider and hosting decided: weather provider decided (WeatherAPI.com); hosting not decided.
4. Photography and licence ledger started, Play account application in progress: ledger started; photography and Play account not started.

Carried into v0.5 (open when v0.1 closed):
- S5 billing sandbox (needs the Play account) and S7 staleness measurement (realme 4 h with battery saver off and on; Samsung; MIUI with Autostart).
- Backend hosting (D2): platform now Firebase (D5); still needs a monthly budget (Blaze plan, budget alerts) and the main user region. Paid weather tier: needs a budget.
- Play Console account application (one-time registration fee: budget); needed for S5, billing and the 12-tester, 14-day closed test before release.
- App-name trademark check (D4).
- Texture and wallpaper photography (licence ledger rows pending).
- Room schema v1 export (D1, v0.5); PLAN_01 test plan lists it for v0.1. Done in #66.
- S4 on Samsung and MIUI launchers; S4 callback claim confirmed on device; MIUI checks for S1, S2, S3.
- WeatherAPI.com Free key and one test call (air quality on Free, attribution).

## Steps done in v0.1
1. Done: align the JDK and Kotlin versions (`AGENTS.md` tools table).
2. Done: F1, create the 7 modules with Hilt, Compose, Room (schema directory; schema v1 exported in D1, v0.5), kotlinx.serialization and WorkManager.
3. Done: F2, CI (build, unit tests, lint) and version catalog entries (issue #17):
   - Step 1, inspection: done. GitHub Free on a private repo, so rulesets, code scanning, Dependency Review and environment reviewers are not available; CI checks report but cannot block merges.
   - Decisions: JDK 21 in CI; branch types stay `feature`, `bugfix`, `chore`, `docs`, `hotfix` (hotfix from `prod` only); detekt, ktlint, JaCoCo, gitleaks and a diff-coverage tool approved; modules with no source skip coverage until they have code; CODEOWNERS deferred.
   - Step 2, plan: approved. Approvals 0 while solo; no `security.yml` (needs Advanced Security on a private Free repo); `release.yml`, `nightly.yml` and the licence ledger check deferred; UI-only code excluded from coverage; `docs/knowledge/Photos/` stays uncommitted.
   - Step 3, branch model: unchanged.
   - Steps 4–5, workflows and coverage: built. `ci.yml` (Quality, Build and test, CI Gate), `repo-rules.yml` (PR rules, Secret scan, Rules Gate); detekt, ktlint, JaCoCo with `config/coverage.properties` and `scripts/coverage_verify.py`. Baseline: no measurable code after exclusions, so targets 80/70/90 apply from the start with no lowered floor. Draft PR #18: all six checks green on GitHub (after marking `gradlew` executable).
   - Step 6, repo standards: done. PR template (testing, coverage, quality, security checklists), test sections in issue templates, `CONTRIBUTING.md`, `docs/features/ci.md` and skill `feature-ci`, `AGENTS.md` and `/commit` aligned. `CODEOWNERS` waits for real GitHub handles.
   - Step 7, manual GitHub settings: instructions written in `docs/github-settings.md` (current state read through the API). "Automatically delete head branches" was later turned off with approval, to protect `dev`. Rulesets and branch protection confirmed unavailable on Free (API 403).
   - Step 8, verification: done (draft PRs #19–#24, closed). Every CI and rules check fails on its probe. Gaps: `dev`/`prod` had no hooks or workflows (closed by #28 and #29); merges are not blocked on GitHub Free; release approval untested (`release.yml` deferred). Results in `docs/features/ci.md`.
   - Merged: #16 (unit-test rule) and #18 (CI setup).
   - Dependabot removed (#26): its grouped PR #25 failed and was closed; upgrades are done on purpose, one issue each.
   - Added (#32): debug APK artifact on every PR, and a docs-sync warning comment that never fails the PR.
   - Promoted: `main` to `dev` (#28) and `dev` to `prod` (#29). Not an app release: no tag, no signed build, no Play upload.
   - Repaired: #28 had been squashed; #36 merged `main` into `dev` with a merge commit, so later promotions list only new commits.
   - Faster CI (#41): `Scope` job skips the heavy jobs for draft PRs, docs-only changes and `dev → prod`; PRs now open as draft and run full CI once when marked ready.
   - F2 gaps closed (#43): CI also runs on push to `main` (not `dev`/`prod`); release signing placeholder reads the git-ignored `keystore.properties` (unsigned without it); hooks re-tested on `dev` and `prod` (commits blocked).
4. Logging rule (#45): `docs/logging.md`, `POLICY_FILES.md` §12 and `AGENTS.md`. Every code change logs (every function, Timber). Timber is added by the first code task that logs, after approval. Production destination and on-device log file deferred to before go-live (#46).
5. F3: backend, built separately as a new Spring Boot project from scratch (health endpoint, error shape, Flyway, per-environment config); connected to the app later. Superseded by D5 (#89): the skeleton is a Firebase project (D5 Phase 1).
6. F4: spikes S1–S8, each with a written result (`docs/spikes/SPIKE_LOG.md`). Plan: 5 items. Item 1 (#48): debug-only `:spike` module, Glance 1.2.0, Timber 5.0.1 with `DebugTree`, `:spike` skipped in coverage; S5 carried to v0.5 (no Play account). Item 2 (#50): S6 pass (native cloth bake matches the prototype, mean difference 2.4/255); S2 pass on size and errors, fail on the 100 ms bake budget (105–282 ms per 4x2 widget on the Xiaomi), fallback: bitmap cache; MIUI launcher placement test still open. Item 3 (#54): S1 and S3 pass on a realme (Android 16) launcher and app-hosted: baked dial and hands on `AnalogClock`, `TextClock` in bundled DM Sans (OFL); widgets added by `requestPinAppWidget`; bake runs on the main thread (fix: bake off-thread and cache); MIUI not tested. Item 4 (#56): S4 partial on realme (Android 16): pin and success callback work, but the launcher does not start `ConfigureActivity` for pinned widgets; fallback: claim the pending placement in the pin success callback (device confirmation still open); Samsung and MIUI launchers open. S8 pass on realme: edge-to-edge insets and `BackHandler` routing; predictive animation not checked. Item 5 (#58): S7 code done (15-min worker with network constraint, runs recorded to a file, gap stats), measurement open (realme 4 h with battery saver off and on; Samsung; MIUI with Autostart); S4 callback claim still not confirmed on device. F4 open items: S7 measurement, S4 on Samsung and MIUI, S4 callback claim on device, MIUI checks for S1, S2, S3.
7. v0.1 close-out. Decisions document (#60): `docs/decisions/V0.1_DECISIONS.md` (D1 weather provider: WeatherAPI.com decided, paid tier waits for a budget; D2 hosting deferred until a budget and user region are set; D3 hash-only token storage plus the Voided Purchases API decided; D4 package decided, app name needs a trademark check). Licence ledger started (#62): `docs/licences/LICENCE_LEDGER.md` (DM Sans verified; Fraunces, Jost, Nunito and DM Mono licences checked in `google/fonts`, files not added; launcher icon is a template placeholder; prototype tiles not releasable; `docs/knowledge/Photos/` excluded; textures and wallpapers pending photography). Next: S7 measurement or carry-over, Play account status.
8. Texture and wallpaper photography (user); Play account application (user).
9. Optional: GitHub branch protection rulesets for `main`, `dev`, `prod` (GIT_WORKFLOW §7).

## Open decisions
- Backend region and budget (D2; platform decided as Firebase in D5): `docs/decisions/V0.1_DECISIONS.md`, `docs/decisions/D5_BACKEND_FIREBASE.md` §7.
- App Check Android dependencies (Firebase SDK, Play Integrity) need approval before D5 Phase 6 (v0.9).
- App name: trademark check (D4).
- [Source needed] data from the original 02–06: preset hex values, accent table, stitch path functions, stretch definition names, wave split, Pro gate list.
- Play closed-test requirement for the account type [Verify].
- Production log destination and on-device log file, before go-live (#46).
