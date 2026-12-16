# CI and code quality

## Purpose
Check every PR into `main`, `dev` or `prod`: build, unit tests, Android Lint, detekt, ktlint, coverage, branch and PR rules, Room schema rules and secret scanning. Two gate checks summarise the result: **CI Gate** and **Rules Gate**.

GitHub Free on a private repo cannot enforce rulesets, so the gates report but do not block a merge on the server. Merges into `main` follow the "merge #N" rule in `AGENTS.md`.

## Modules and key files
| File | Role |
|---|---|
| `.github/workflows/ci.yml` | Jobs `Quality`, `Build and test`, `CI Gate` |
| `.github/workflows/repo-rules.yml` | Jobs `PR rules`, `Secret scan`, `Rules Gate` |
| `.github/dependabot.yml` | Weekly grouped Gradle and GitHub Actions update PRs into `main` |
| `build.gradle.kts` (root) | Applies detekt (`dev.detekt`) and ktlint (`org.jlleitschuh.gradle.ktlint`) to every module |
| `<module>/build.gradle.kts` | `enableUnitTestCoverage = true` on the debug build type (JaCoCo) |
| `config/detekt/detekt.yml` | detekt changes on top of the default config |
| `.editorconfig` | ktlint style (`android_studio`) |
| `config/coverage.properties` | The one central file for coverage thresholds and exclusions |
| `scripts/coverage_verify.py` | Checks JaCoCo XML reports against the thresholds; tests in `scripts/test_coverage_verify.py` |

## Entry points
- Workflows run on `pull_request` into `main`, `dev`, `prod`; `ci.yml` also on manual `workflow_dispatch`.
- Gradle tasks: `detekt`, `ktlintCheck`, `ktlintFormat` (local only), `assembleDebug`, `testDebugUnitTest`, `:<module>:createDebugUnitTestCoverageReport`, `lintDebug`, `assembleRelease`.
- Scripts: `python scripts/coverage_verify.py`, `python scripts/coverage_verify.py --print-tasks`, `python -m unittest discover -s scripts`.

## Workflows
### `ci.yml`
1. `Quality`: wrapper validation, JDK 21, `./gradlew detekt ktlintCheck --continue`.
2. `Build and test`: script unit tests; `assembleDebug testDebugUnitTest <coverage tasks> lintDebug`; `assembleRelease` (unsigned, release config check); `coverage_verify.py`; diff-cover for new code against the PR base.
3. `CI Gate`: always runs; passes only if every needed job ended `success` or `skipped`.
Reports (tests, coverage, lint, detekt, ktlint) upload as artifacts, kept 14 days.

### `repo-rules.yml`
1. `PR rules`: allowed merge direction (GIT_WORKFLOW §4) and branch name `<type>/<issue#>-<slug>`; PR title `type(scope): summary` ≤ 72; linked issue `Closes #n` (not for `main→dev`, `dev→prod` or Dependabot); `docs/knowledge/` unchanged; Room: entity/database change needs a `core-data/schemas/` change, a new schema version needs a `*Migration*Test*` file, `fallbackToDestructiveMigration` is rejected.
2. `Secret scan`: gitleaks on the PR commits (no licence key needed for a personal-account repo).
3. `Rules Gate`: same pattern as `CI Gate`.

### Coverage
- Thresholds: 80% line, 70% branch (all modules combined), 90% on new code (diff-cover).
- Coverage tasks run only for modules that have sources. AGP fails that task when such a module has no unit tests, which enforces `POLICY_FILES.md` §11.
- A module with sources but a missing or empty report fails. Modules without sources are skipped and logged.
- Excluded: generated code (R, BuildConfig, Hilt/Dagger, Room `_Impl`, Compose singletons, serializers) and UI-only code (`*/ui/*` packages, Activities, `FabricApp`). Changing an exclusion needs an approved decision.
- New-code coverage measures which changed, executable lines in main sources the JVM unit tests ran. It cannot judge assertion quality, does not see instrumented or emulator tests, ignores non-executable and deleted lines and excluded files, and counts moved code as new.

## Data and permissions
- `GITHUB_TOKEN` is `contents: read` everywhere; `Secret scan` adds `pull-requests: read`. No secrets are used or uploaded.
- Third-party actions are pinned to commit SHAs. No `pull_request_target`.
- No app permission changes.

## Tests
- `scripts/test_coverage_verify.py` (7 tests): missing report, skipped module, pass at the minimum, line and branch under the minimum, exclusions, `--print-tasks`.
- First GitHub run: PR #18, all six checks green.

## Known limits
- Manual GitHub settings (rulesets, Actions, Dependabot, environments): `docs/github-settings.md`.
- GitHub Free, private repo: no rulesets, branch protection, code scanning (CodeQL), Dependency Review, push protection or environment reviewers.
- Not built yet: `release.yml` (needs keystore and Play account), emulator tests (no golden or widget-lifecycle tests yet; planned on PRs into `dev` and `prod`), licence-ledger check (no ledger yet), `CODEOWNERS` (handles pending).
- detekt is on a 2.0.0 alpha: only that line supports AGP 9 built-in Kotlin.
