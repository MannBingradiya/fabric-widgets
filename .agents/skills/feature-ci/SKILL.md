---
name: feature-ci
description: How the fabric-widgets GitHub CI works (CI Gate, Rules Gate, detekt, ktlint, JaCoCo coverage, diff-cover, gitleaks, Dependabot). Use when a CI check fails, when changing workflows, coverage thresholds or exclusions, or when asked what CI checks on a PR.
---

# CI and code quality

Source of truth: `docs/features/ci.md`. Read it before changing anything here.

## Key files
- `.github/workflows/ci.yml`: `Quality`, `Build and test`, `CI Gate`
- `.github/workflows/repo-rules.yml`: `PR rules`, `Secret scan`, `Rules Gate`
- `.github/dependabot.yml`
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
- Coverage under the minimum: add tests. Do not lower thresholds or add exclusions without the user's approval.
- `PR rules`: check branch name `<type>/<issue#>-<slug>`, direction (GIT_WORKFLOW §4), PR title format, `Closes #n`, `docs/knowledge/` untouched, Room schema files.
- `Secret scan`: remove the secret and rotate it; tell the user.

## Rules for changes
- Keep actions pinned to commit SHAs, `permissions` minimal, no `pull_request_target`.
- Keep job names stable (`CI Gate`, `Rules Gate` are the required checks).
- Update `docs/features/ci.md` and this skill in the same PR.
