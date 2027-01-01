# CI and code quality

## Purpose
Check every PR into `main`, `dev` or `prod`: build, unit tests, Android Lint, detekt, ktlint, coverage, branch and PR rules, Room schema rules and secret scanning. Two gate checks summarise the result: **CI Gate** and **Rules Gate**.

GitHub Free on a private repo cannot enforce rulesets, so the gates report but do not block a merge on the server. Merges into `main` follow the "merge #N" rule in `AGENTS.md`.

## Modules and key files
| File | Role |
|---|---|
| `.github/workflows/ci.yml` | Jobs `Scope`, `Quality`, `Build and test`, `CI Gate` |
| `.github/workflows/repo-rules.yml` | Jobs `PR rules`, `Secret scan`, `Docs sync (warning only)`, `Rules Gate` |
| `build.gradle.kts` (root) | Applies detekt (`dev.detekt`) and ktlint (`org.jlleitschuh.gradle.ktlint`) to every module |
| `<module>/build.gradle.kts` | `enableUnitTestCoverage = true` on the debug build type (JaCoCo) |
| `config/detekt/detekt.yml` | detekt changes on top of the default config |
| `.editorconfig` | ktlint style (`android_studio`) |
| `config/coverage.properties` | The one central file for coverage thresholds and exclusions |
| `scripts/coverage_verify.py` | Checks JaCoCo XML reports against the thresholds; tests in `scripts/test_coverage_verify.py` |
| `scripts/docs_sync.py` | Decides whether a PR needs the docs warning; tests in `scripts/test_docs_sync.py` |
| `scripts/ci_scope.py` | Decides whether `Quality` and `Build and test` run; tests in `scripts/test_ci_scope.py` |

## Entry points
- Workflows run on `pull_request` into `main`, `dev`, `prod`; `ci.yml` also on manual `workflow_dispatch`, when a draft PR is marked ready for review, and on `push` to `main` (each merge; full run, no APK upload, no diff-cover). `dev` and `prod` get no push runs.
- Release signing: `app/build.gradle.kts` reads the git-ignored `keystore.properties` (template `keystore.properties.example`, steps in `CONTRIBUTING.md`). Without it, `assembleRelease` builds `app-release-unsigned.apk` and `bundleRelease` an unsigned `app-release.aab`, as in CI.
- Release build (R1a, #166): version from `gradle.properties` (`version.major/minor/patch`; `versionName` `0.9.0`, `versionCode` = major×10000 + minor×100 + patch = 900; raise it for every Play upload). R8 code and resource shrinking on (AGP 9.3 `optimization { enable = true }`; app keep rules in `app/src/main/keepRules/*.keep`, none needed so far); release APK 34 MB to 8.5 MB, AAB 9.9 MB. The mapping file `app/build/outputs/mapping/release/mapping.txt` goes to Play Console with each upload.
- Gradle tasks: `detekt`, `ktlintCheck`, `ktlintFormat` (local only), `assembleDebug`, `testDebugUnitTest`, `:<module>:createDebugUnitTestCoverageReport`, `lintDebug`, `assembleRelease`, `bundleRelease`.
- Scripts: `python scripts/coverage_verify.py`, `python scripts/coverage_verify.py --print-tasks`, `git diff --name-only BASE...HEAD | python scripts/docs_sync.py`, `git diff --name-only BASE...HEAD | python scripts/ci_scope.py` (env `EVENT`, `DRAFT`, `HEAD_REF`, `BASE_REF`), `python -m unittest discover -s scripts`.

## Workflows
### `ci.yml`
0. `Scope` (about 10 s): `scripts/ci_scope.py` decides whether the two heavy jobs run. They are **skipped** for:
   - a draft PR (they run once the PR is marked ready for review);
   - a docs-only change: every changed path is under `docs/`, `.claude/`, `.agents/`, `.github/ISSUE_TEMPLATE/`, is `.github/pull_request_template.md`, or ends in `.md`;
   - a `dev → prod` promotion (the same code passed CI in `main → dev`).
   They always run for a manual run, a push to `main`, `<type>/* → main`, `main → dev`, `hotfix/* → prod` or `dev`, and any change to sources, tests, Gradle files, `config/`, `scripts/` or `.github/workflows/`.
1. `Quality`: wrapper validation, JDK 21, `./gradlew detekt ktlintCheck --continue`.
2. `Build and test`: script unit tests; `assembleDebug testDebugUnitTest <coverage tasks> lintDebug`; upload of the debug APK; `assembleRelease` (unsigned, release config check); `coverage_verify.py`; diff-cover for new code against the PR base.
3. `CI Gate`: always runs; passes only if every needed job (`Scope` included) ended `success` or `skipped`.
Reports (tests, coverage, lint, detekt, ktlint) upload as artifacts, kept 14 days.

### `repo-rules.yml`
1. `PR rules`: allowed merge direction (GIT_WORKFLOW §4) and branch name `<type>/<issue#>-<slug>`; PR title `type(scope): summary` ≤ 72; linked issue `Closes #n` (not for `main→dev` or `dev→prod`); `docs/knowledge/` unchanged; Room: entity/database change needs a `core-data/schemas/` change, a new schema version needs a `*Migration*Test*` file, `fallbackToDestructiveMigration` is rejected.
2. `Secret scan`: gitleaks on the PR commits (no licence key needed for a personal-account repo).
3. `Docs sync (warning only)`: posts one PR comment when code changed but neither `docs/features/` nor `docs/project_status.md` did, and removes it once one of them changes. Never fails the PR and is not part of `Rules Gate`. Promotion PRs are skipped.
   - Counts as code: module sources and resources, `*.gradle.kts`, `gradle/`, `scripts/`, `.github/workflows/`. Test-only changes do not count.
4. `Rules Gate`: same pattern as `CI Gate`; needs `PR rules` and `Secret scan`.

### Push and PR flow (draft first)
Each push to a PR that is ready for review costs one full CI run (6–8 min). Push by task state, not by commit count:
1. First commit of the task done: push and open the PR as a **draft**. CI skips the heavy jobs.
2. While the PR is a draft: commit and push as often as needed. No CI cost. A small task (1–2 commits) may go straight to step 3.
3. All commits done and local checks pass (`./gradlew detekt ktlintCheck testDebugUnitTest`, plus module tests per `/commit`): last push, then `gh pr ready <N>`. One full CI run.
4. After ready: push only to fix CI failures or review findings, all fixes in one push.
Small doc fixes go into the current feature PR, not into a PR of their own.

### Install a PR's debug APK
1. Open the PR, then Checks → CI → Summary → Artifacts, and download `debug-apk-pr<number>` (GitHub login with access to the repo needed). Unzip it to get `app-debug.apk`.
2. Remove any earlier build first: `adb uninstall com.widgets.widgetsapp`. Each CI run signs with a new debug key, so Android refuses to update over another build. This deletes the app's data.
3. `adb install app-debug.apk`, or open the file on an Android 12+ phone (minSdk 31).

The APK is kept 3 days; after that, re-run the CI workflow to get a new one. It is uploaded even when a test or lint check failed, so check the PR status too. If the artifact quota is full (GitHub Free: 500 MB, shared with Packages), the upload shows an error but the PR does not fail.

### Coverage
- Thresholds: 80% line, 70% branch (all modules combined), 90% on new code (diff-cover).
- Coverage tasks run only for modules that have sources. AGP fails that task when such a module has no unit tests, which enforces `POLICY_FILES.md` §11.
- A module with sources but a missing or empty report fails. Modules without sources are skipped and logged.
- Excluded: generated code (R, BuildConfig, Hilt/Dagger, Room `_Impl`, Compose singletons, serializers) and UI-only code (`*/ui/*` packages, Activities, `FabricApp`). Whole modules listed in `exclude.modules` (now `spike`, the debug-only F4 sandbox) are skipped by `coverage_verify.py` and excluded from diff-cover as `<module>/*`; detekt, ktlint and lint still run on them. Changing an exclusion needs an approved decision.
- New-code coverage measures which changed, executable lines in main sources the JVM unit tests ran. It cannot judge assertion quality, does not see instrumented or emulator tests, ignores non-executable and deleted lines and excluded files, and counts moved code as new.

## Data and permissions
- `GITHUB_TOKEN` is `contents: read` everywhere; `Secret scan` adds `pull-requests: read`; `Docs sync` adds `pull-requests: write` for its one comment. No secrets are used or uploaded.
- Third-party actions are pinned to commit SHAs. No `pull_request_target`.
- No app permission changes.

## Tests
- `scripts/test_native_align_check.py` (7 tests, #166): ELF LOAD alignment read, non-ELF rejected, 16 KB libraries pass, a 4 KB library fails, 32-bit libraries skipped, an uncompressed library off a 16 KB zip boundary fails in an APK, exit codes. CI runs `scripts/native_align_check.py` on the release APK and AAB (today: `libandroidx.graphics.path.so` and `libdatastore_shared_counter.so`, both 16 KB aligned) and `apk_secret_scan.py` on the AAB.
- `scripts/test_apk_secret_scan.py` (4 tests, #162): a clean archive passes and namespace URLs are ignored; each secret pattern fails and is masked; plain HTTP is a warning only; usage. Run the scan itself on a built APK or AAB before sharing it: `python scripts/apk_secret_scan.py app/build/outputs/apk/release/app-release-unsigned.apk` (CI scans the release AAB since #166).
- `scripts/test_coverage_verify.py` (9 tests): missing report, skipped module, pass at the minimum, line and branch under the minimum, exclusions, `--print-tasks`, excluded module skipped, excluded module left out of `--print-tasks`.
- `scripts/test_docs_sync.py` (7 tests): what counts as code, what counts as docs, test-only changes, empty diff, comment text, exit code 0.
- `scripts/test_ci_scope.py` (10 tests): manual run, draft, `dev → prod` skip, `main → dev` and `hotfix/*` heavy, empty diff, docs-only paths, build-relevant paths, mixed change, output lines.
- First GitHub run: PR #18, all six checks green.
- Step 8 verification (throwaway draft PRs #19–#24, closed, branches deleted). Results are as they were at test time; the two `dev`/`prod` gaps were closed later by #28 and #29:

| Test | Result |
|---|---|
| Commit on `main` (local) | Blocked by pre-commit hook |
| Commit on `dev`, `prod` (local) | At test time **not blocked** (branches predated `.githooks/`). Re-test (#43, hook script run on `dev` 26f0197 and `prod` ab8eb84, no commit made): blocked, exit 1 |
| Push to `main`, `dev`, `prod` (`git push --dry-run` and hook script) | Blocked by pre-push hook |
| Push to `hotfix/*` | Allowed |
| Failing unit test (#19) | `Build and test` and `CI Gate` fail (`ExampleUnitTest > addition_isCorrect FAILED`) |
| Untested code (#20) | `coverage_verify.py` fails: line 0.0% < 80%, branch 0.0% < 70% |
| Android Lint error (#21) | `lintDebug` fails on `NewApi`; `CI Gate` fails |
| detekt and ktlint (#21, #20) | `detekt` fails (`WildcardImport`, `NewLineAtEndOfFile`); `ktlintMainSourceSetCheck` fails |
| Wrong direction `feature/*` → `dev` (#22) | `PR rules` and `Rules Gate` fail |
| `docs/knowledge/` change (#23) | `PR rules` and `Rules Gate` fail |
| `hotfix/*` → `prod` (#24) | At test time **no checks ran** (`prod` had no workflows). Now: PR #40 into `prod` ran all checks; `test_ci_scope.py` covers `hotfix/* → prod` as a full run |
| Release signing (#43) | No `keystore.properties`: `app-release-unsigned.apk`. Throwaway keystore: `app-release.apk`, `apksigner` shows the test certificate |
| Release approval | Not tested: `release.yml` not built |

## Known limits
- No Dependabot (removed in #26): dependency and action upgrades are done on purpose, each with its own issue. Its grouped PR #25 failed (capitalised title; Kotlin 2.5.0 breaks Hilt 2.61; Compose 1.13.1 needs compileSdk 37.1).
- `dev` and `prod` have had `.githooks/` and the workflows since promotions #28 and #29; both step-8 gaps are closed (re-test in #43, see Tests).
- The push run on `main` costs one full CI run (6–8 min) per merge. It re-checks the merged result; a red run there needs a new issue.
- Release signing is local only. CI has no signing secrets until `release.yml` is built. The upload keystore is not created yet (R1b); the R1a release smoke test used the release APK signed with the debug key (same key as the debug build, so it installs over it).
- CI keeps the R8 mapping file (artifact `r8-mapping-<sha>`, 30 days) only for push runs on `main`.
- CI builds the AAB with `-x checkMetnoContact`: it has no MET contact and its AAB is never shipped. Local and release bundles still stop without `metno.contact` (#150).
- Promotion PRs must be merged with a merge commit; GitHub Free cannot enforce it. #28 (`main → dev`) was squashed by mistake, which made the next promotion conflict. Repaired with a merge commit in #36, after `main` was briefly reset to the files of `dev` (#35).
- `CI Gate` is green on a draft PR, because the heavy jobs are skipped. GitHub cannot merge a draft, and "merge #N" is asked only after the PR is ready and the full CI is green.
- `dev → prod` does not build. Release safety relies on the `main → dev` run on the same code; `release.yml` is not built yet.
- A PR whose last push happened while it was a draft gets its full run from the `ready_for_review` event. Marking a PR back to draft does not cancel a run already started.
- ktlint (`android_studio` style) and detekt allow `java.util.*` wildcard imports by default.
- Merges are not blocked on the server (GitHub Free): a red gate is a signal only.
- Manual GitHub settings (rulesets, Actions, environments): `docs/github-settings.md`.
- GitHub Free, private repo: no rulesets, branch protection, code scanning (CodeQL), Dependency Review, push protection or environment reviewers.
- Not built yet: `release.yml` (needs keystore and Play account), emulator tests (no widget-lifecycle tests yet; planned on PRs into `dev` and `prod`; the E4 golden tests run on the JVM with Robolectric inside `testDebugUnitTest`, and their failure images go to `build-test-reports`), licence-ledger check (no ledger yet), `CODEOWNERS` (handles pending).
- detekt is on a 2.0.0 alpha: only that line supports AGP 9 built-in Kotlin.
