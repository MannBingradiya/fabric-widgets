# Contributing — fabric-widgets

The full policy is `docs/knowledge/Git/GIT_WORKFLOW.md` (authoritative). This file is the short, practical version. Agent rules: `AGENTS.md` and `POLICY_FILES.md`.

## Setup after cloning
1. Copy `local.properties.example` to `local.properties` and fill it in (never commit it).
2. Turn on the local git hooks (they block commits on `main`, `dev`, `prod` and any push to them):
   `git config core.hooksPath .githooks`
3. Use JDK 21.

## Branches
Permanent: `main` (integration), `dev` (release candidate), `prod` (production). Never commit or push to them directly.

| Branch | From | PR into | Merge method |
|---|---|---|---|
| `feature/<issue#>-<slug>` | `main` | `main` | Squash |
| `bugfix/<issue#>-<slug>` | `main` | `main` | Squash |
| `chore/<issue#>-<slug>` | `main` | `main` | Squash |
| `docs/<issue#>-<slug>` | `main` | `main` | Squash |
| `main` | | `dev` | Merge commit |
| `dev` | | `prod` | Merge commit |
| `hotfix/<issue#>-<slug>` | `prod` only | `prod`, then `dev`, then `main` | Merge commit |

Slugs are lowercase kebab-case, for example `feature/21-clock-an1-renderer`. CI ("Rules Gate") fails any other direction or name.

## Issue-based flow
1. Open a GitHub issue (templates: Bug, Feature). Every change starts as an issue.
2. `git switch main && git pull --ff-only`, then `git switch -c feature/<issue#>-<slug>`.
3. Write the code **and its unit tests** (`POLICY_FILES.md` §11). Docs-only or config-only changes are exempt.
4. Run the checks locally (below), then commit with `/commit` or by hand in the format below.
5. Push your branch and open a **draft** PR into `main` with the PR template. The body must contain `Closes #<issue>`. Push freely while it is a draft: the heavy CI jobs are skipped.
6. When the work is done and the local checks below pass, mark the PR ready for review (`gh pr ready <N>`). The full CI runs once. Batch later fixes into one push. Docs-only PRs and `dev → prod` promotions also skip the heavy jobs (`docs/features/ci.md`).
7. "CI Gate" and "Rules Gate" must be green and review comments resolved. Squash merge, then delete the branch.

## Hotfix flow
1. Branch `hotfix/<issue#>-<slug>` from the latest `prod`. Make only the minimal fix plus a test that reproduces the bug.
2. PR `hotfix/... → prod`, all required checks green, merge commit, tag a PATCH version, release.
3. After the release, open PR `hotfix/... → dev`, merge (merge commit); then PR `hotfix/... → main`, merge (merge commit). Resolve conflicts on the PR; never merge `prod` itself into them.
4. Check the fix is on `prod`, `dev` and `main`, then delete the hotfix branch.
Each back-merge is a separate PR and needs the maintainer's approval; never merge a hotfix into several branches at once.

## Commit and PR title format
`type(scope): summary`, at most 72 characters, imperative, lowercase start, no trailing period.
- Types: `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci`, `chore`, `assets`
- Scopes: `app`, `fabric`, `data`, `network`, `design`, `feature`, `widgets`, `db`, `billing`, `weather`, `backend`, `docs`, `ci`, `build`, `assets`
- Example: `feat(widgets): add clock-an1 renderer`

## Local checks (same as CI)
```
./gradlew detekt ktlintCheck
./gradlew assembleDebug testDebugUnitTest lintDebug
./gradlew :<module>:createDebugUnitTestCoverageReport   # each module with sources
python scripts/coverage_verify.py
./gradlew assembleRelease
```
`./gradlew ktlintFormat` fixes most style findings locally; CI only checks and never rewrites code.
Coverage targets live in `config/coverage.properties` (80% line, 70% branch, 90% new code). See `docs/features/ci.md`.

## Release signing (local)
0. Create the upload keystore once, outside the repo, and back it up with its password off this PC (a lost upload key needs a Play support request): `keytool -genkeypair -v -keystore <home>/keys/fabric-widgets-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Fabric Widgets"`.
1. Copy `keystore.properties.example` to `keystore.properties` (git-ignored) and fill in `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
2. Keep the keystore outside the repo; `storeFile` may be an absolute path.
3. `./gradlew assembleRelease bundleRelease` then produces a signed `app-release.apk` and `app-release.aab`. Without `keystore.properties` the release build stays unsigned (`app-release-unsigned.apk`), which is what CI builds.

## Never commit
Keystores (`*.jks`, `*.keystore`), `keystore.properties`, `local.properties`, `.env*`, Play service-account JSON, API keys or tokens. CI runs gitleaks on every PR.
Never change `docs/knowledge/` (CI fails the PR).
