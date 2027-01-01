---
name: feature-ci
description: How the fabric-widgets GitHub CI works (CI Gate, Rules Gate, Scope skip rules, draft-first push flow, detekt, ktlint, JaCoCo coverage, diff-cover, gitleaks, debug APK artifact, docs-sync warning). Use when a CI check fails, when someone wants to install a PR's APK, when changing workflows, coverage thresholds or exclusions, or when asked what CI checks on a PR.
---

# CI and code quality

Source of truth: `docs/features/ci.md`. Read it before changing anything here.

## Key files
- `.github/workflows/ci.yml`: `Scope`, `Quality`, `Build and test`, `CI Gate`; runs on PRs into `main`/`dev`/`prod`, on push to `main` only, and manually
- `app/build.gradle.kts` + `keystore.properties.example`: release signing from the git-ignored `keystore.properties`; unsigned without it (CI). Version from `gradle.properties` (`version.*`, code = major×10000 + minor×100 + patch); R8 on, keep rules in `app/src/main/keepRules/*.keep`
- `scripts/native_align_check.py`: 64-bit native libraries aligned for 16 KB pages (release APK and AAB in CI)
- `scripts/ci_scope.py` (+ `scripts/test_ci_scope.py`): skips the heavy jobs for draft PRs, docs-only changes and `dev → prod`
- `.github/workflows/repo-rules.yml`: `PR rules`, `Secret scan`, `Docs sync (warning only)`, `Rules Gate`
- `scripts/docs_sync.py` (+ `scripts/test_docs_sync.py`)
- `config/coverage.properties` (thresholds and exclusions), `scripts/coverage_verify.py` (+ `scripts/test_coverage_verify.py`)
- `config/detekt/detekt.yml`, `.editorconfig`, root `build.gradle.kts`

## Reproduce CI locally
```
./gradlew detekt ktlintCheck
./gradlew assembleDebug testDebugUnitTest $(python scripts/coverage_verify.py --print-tasks) lintDebug
python scripts/coverage_verify.py
./gradlew assembleRelease
python -m unittest discover -s scripts
```

## When a check fails
- `Quality`: run `./gradlew ktlintFormat` locally for style; fix detekt findings by hand. CI never formats.
- `Build and test`, coverage task error "no tests were run": the module has sources but no unit tests. Add tests (`POLICY_FILES.md` §11).
- Coverage under the minimum: add tests. Do not lower thresholds or add exclusions without the user's approval. `exclude.modules` (now only `spike`) skips whole modules.
- `PR rules`: check branch name `<type>/<issue#>-<slug>`, direction (GIT_WORKFLOW §4), PR title format, `Closes #n`, `docs/knowledge/` untouched, Room schema files.
- `Secret scan`: remove the secret and rotate it; tell the user.
- `Docs sync` comment: a warning, not a failure. Update `docs/features/<name>.md` or `docs/project_status.md` if behaviour or progress changed.

## Push and PR flow
Open the PR as a draft after the first commit; push freely while draft (heavy CI skipped). Run local checks, then `gh pr ready <N>`: one full CI run. After ready, batch fixes into one push. Small doc fixes ride in the current feature PR. Details: `docs/features/ci.md` "Push and PR flow".

## Install a PR's debug APK
Artifact `debug-apk-pr<number>` on the PR's CI run, kept 3 days. Uninstall the old build first (each run has a new debug key). Steps: `docs/features/ci.md`.

## Rules for changes
- Keep actions pinned to commit SHAs, `permissions` minimal, no `pull_request_target`.
- Keep job names stable (`CI Gate`, `Rules Gate` are the required checks).
- Update `docs/features/ci.md` and this skill in the same PR.
