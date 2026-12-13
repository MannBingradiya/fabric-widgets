# Git Workflow — Fabric Widgets (Loom Widgets)

Status: policy for every developer and for Claude Code. Place this file at `docs/GIT_WORKFLOW.md` in **each** repository (app and backend). A short summary goes in `CLAUDE.md`; the commit command is `.claude/commands/commit.md`.

Labels: **[Verify]** = confirm against the current tool or documentation before relying on it. Names of people and teams in CODEOWNERS are placeholders.

---

## 1. Objective

1. Keep `prod` stable and always releasable.
2. Never let untested or incomplete code reach users.
3. Review and test every change before it moves up.
4. Handle production emergencies through one controlled hotfix path.
5. Keep a clear, traceable history of every change and release.

## 2. Repositories

Two repositories, same rules in both:

| Repo | Contents | Tag prefix |
|---|---|---|
| `fabric-widgets` | Android app (modules in 01 §4) | `app-v` |
| `fabric-backend` | Spring Boot service | `backend-v` |

Workflows, CI steps and deployment targets differ per repo (§9); the branch rules do not.

## 3. Branch hierarchy

```
prod        live production                (top)
  ▲
dev         staging / closed testing
  ▲
main        integration base (the "local" branch)
  ▲
feature/*  bugfix/*  chore/*  docs/*       (temporary)
```

`main` is the integration branch and the repository's default branch. All new work starts from `main`. It is **not** production; `prod` is production.

### 3.1 Permanent branches

| Branch | Purpose | App environment | Backend environment |
|---|---|---|---|
| `main` | Integration of reviewed work | CI debug builds; optional internal test track | CI and integration |
| `dev` | Release candidate, QA | Google Play closed-testing track | Staging |
| `prod` | Exactly what users run | Google Play production track (staged rollout) | Production |

Rules for all three: no direct commits or pushes, no force pushes, no deletion, changes only through approved Pull Requests (PRs) with passing required checks.

### 3.2 Temporary branches

| Pattern | Use | Created from | PR target |
|---|---|---|---|
| `feature/<name>` | New functionality | `main` | `main` |
| `bugfix/<name>` | Non-production bug | `main` | `main` |
| `chore/<name>` | Build, dependencies, CI, refactor without behaviour change | `main` | `main` |
| `docs/<name>` | Documentation only | `main` | `main` |
| `hotfix/<name>` | Urgent production issue only | latest `prod` | `prod`, then back-merged |

Names are lowercase kebab-case, short and specific: `feature/clock-an1-renderer`, `bugfix/pending-placement-expiry`, `hotfix/billing-verify-crash`. Delete the branch after it is merged (hotfix branches after all three merges, §6).

## 4. Allowed merge directions

| Source | Target | Allowed | Merge method |
|---|---|---|---|
| `feature/*`, `bugfix/*`, `chore/*`, `docs/*` | `main` | Yes | Squash |
| `main` | `dev` | Yes (release candidate PR) | Merge commit |
| `dev` | `prod` | Yes (release PR) | Merge commit |
| `hotfix/*` | `prod` | Yes | Merge commit |
| `hotfix/*` | `dev`, then `main` | Yes, only after the production release | Merge commit |
| `feature/*`, `bugfix/*`, `chore/*`, `docs/*` | `dev` or `prod` | No | - |
| `main` | `prod` | No | - |
| `dev` | `main` | No | - |
| `prod` | `dev` or `main` | No (never merge `prod` itself back) | - |

Why the merge methods differ: squash keeps `main` readable, but promotion PRs (`main→dev`, `dev→prod`) and hotfix merges must be merge commits. Squashing or rebasing them rewrites history and makes the branches diverge, so later PRs show false conflicts. Set GitHub's allowed merge methods per ruleset or require it through the PR check (§8).

## 5. Normal development flow

1. `git switch main && git pull`, then `git switch -c feature/<name>`.
2. Develop in small commits (§10). Run the tests for the modules you changed.
3. Push and open a PR `feature/<name> → main` using the PR template.
4. Required checks (§8) pass, reviewer approves, **squash merge**, delete the branch.
5. When the planned set of changes is ready for QA: open PR `main → dev` (release candidate). Review the full change set, confirm no unfinished feature is enabled, **merge commit**.
6. `dev` is built and deployed to its environment (app: closed-testing track; backend: staging). Run QA and the version's test plan (`PLAN_*.md`). If anything fails, fix on a new `bugfix/*` from `main` and repeat from step 5.
7. After QA approval: open PR `dev → prod`, confirm migrations are safe and Play/Data safety items are current, **merge commit**.
8. Tag the release (§11), deploy (app: staged rollout on the production track; backend: production), run smoke tests, record the release.

## 6. Hotfix flow (production emergencies only)

A hotfix is for a defect affecting users on `prod` that cannot wait for the normal flow.

1. Branch `hotfix/<name>` from the latest `prod`.
2. Make only the minimal fix. Add a test that reproduces the bug. Run the critical tests.
3. Open PR `hotfix/<name> → prod`. Emergency approval: 1 reviewer plus the release owner **[decide who]**.
4. Merge (merge commit), tag a PATCH version, deploy.
5. After release, open PR `hotfix/<name> → dev`, then PR `hotfix/<name> → main`. Merge each with a merge commit. If conflicts appear, resolve them on the PR; do not merge `prod` into them.
6. Verify the fix exists on `prod`, `dev` and `main`, then delete the hotfix branch.

Never merge all of `dev` into `prod` to ship one fix.

## 7. Branch protection (GitHub Rulesets)

| Rule | `main` | `dev` | `prod` |
|---|---|---|---|
| Pull request required | Yes | Yes | Yes |
| Approvals | 1 | 1 | 2 (the author cannot approve their own PR) |
| Required status checks | CI for PRs into `main` | CI for PRs into `dev` | CI for PRs into `prod` |
| Conversations resolved | Yes | Yes | Yes |
| Force push / deletion | Blocked | Blocked | Blocked |
| Allowed to merge | Maintainers | Maintainers | Release owner(s) only |
| Deployment approval (Environment protection) | - | Optional | Required |

GitHub rulesets cannot restrict which source branch a PR comes from, so add a workflow `.github/workflows/pr-rules.yml` that fails the PR when the source/target pair is not in §4 and when the merge method requirements are not met **[Verify how to detect merge method; use the allowed-merge-methods setting where possible]**.

Add `.github/CODEOWNERS` (placeholder handles):

```
/core-fabric/   @dev-a
/widgets/       @dev-a
/core-data/     @dev-b @dev-c
/fabric-backend/ @dev-b @dev-c
```

and `.github/PULL_REQUEST_TEMPLATE.md` with: what changed, why, related task, how tested, screenshots for UI or widget changes, checklist (§10 rules).

## 8. CI checks by target branch

| PR target | Required checks |
|---|---|
| `main` | Lint, build, unit tests; DAO tests when `core-data` changes; contrast-guard and golden tests when `core-fabric` or `widgets` change; backend: unit and integration tests |
| `dev` | All of the above plus instrumented Room migration tests and widget lifecycle tests; release-variant build; backend: migration test against PostgreSQL |
| `prod` | All of the above plus signed release build, Play pre-launch report reviewed, Data safety and privacy-policy check, licence ledger check |

Run emulator-based tests only on `dev` and `prod` PRs to save CI time. A failed required check blocks the merge; never bypass it.

## 9. Environments and deployment

**App:** `main` produces debug/CI builds. `dev` uploads to the Google Play closed-testing track. `prod` uploads to the production track with a **staged rollout**. Automating uploads needs a tool such as Gradle Play Publisher or fastlane **[Verify current setup]**.

**Backend:** `main` runs CI; `dev` deploys to staging; `prod` deploys to production. Hosting is not yet chosen, so the deploy workflow is added once it is.

**Separation:** separate configuration and secrets per environment. Production credentials are never available to `main` or `dev` builds.

## 10. Rules for everyone

1. Never commit secrets: keystores (`*.jks`, `*.keystore`), upload keys, Play service-account JSON, `local.properties`, `.env`, API keys, tokens. They stay out of Git and live in GitHub Secrets or Environment Secrets.
2. Commit Room schema JSON files and migration tests with every schema change. Never use destructive migrations.
3. Update the licence ledger in the same PR as any new texture, font or wallpaper.
4. Increase `versionCode` for every Play upload; `versionName` matches the tag.
5. Keep PRs small and focused: one concern per PR.
6. Never merge without required approvals or with failing checks.
7. Delete temporary branches after merging.
8. Do not add dates, deadlines or target dates to project documents.
9. Unfinished widgets stay out of release builds: use the registry's `wave` field and `BuildConfig` flags. There is no remote feature-flag service.
10. Record every production deployment (version, commit, approver).

### Commit messages

Format: `type(scope): summary`

- Types: `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci`, `chore`, `assets`
- Scopes: `app`, `fabric`, `data`, `network`, `design`, `feature`, `widgets`, `db`, `billing`, `weather`, `backend`, `docs`, `ci`, `build`, `assets`
- Summary: imperative, lowercase start, no period, 72 characters or fewer
- Body (optional): why, not what; footer: `Refs: <task>` or `BREAKING CHANGE: ...`

Examples: `feat(widgets): add clock-an1 renderer`, `fix(data): claim pending placement in one transaction`, `build(db): add migration 1 to 2 for tier 2 tables`.

## 11. Versioning and releases

Tags use SemVer with the repo prefix: `app-v1.0.0`, `backend-v1.0.0`.

| Version | Meaning in this project |
|---|---|
| `v0.1.0` to `v0.9.x` | Pre-release builds from `dev` for closed testing (plan versions v0.1, v0.5, v0.9) |
| `v1.0.0` | First production release from `prod` |
| `v1.0.1`, `v1.1.0` | Tier 2 and later waves (see `PLAN_*.md`) |
| PATCH | Fixes and hotfixes |

Every production release has a tag, release notes, included changes, approver and the previous known-good version.

## 12. Database migration rules

1. Every schema change has a migration (Room on the app; Flyway on the backend).
2. Migrations are reviewed and tested in `dev`/staging before `prod`.
3. Prefer backward-compatible changes; avoid destructive changes in the same release as the code that depends on them.
4. Application rollback does not undo database changes; plan forward fixes.
5. Backend backups and a recovery plan exist before the first production migration.

## 13. Rollback

**App:** Google Play cannot downgrade installed users. If a release is bad: halt the staged rollout, then ship a fix with a higher `versionCode` through the hotfix flow.

**Backend:** redeploy the previous known-good version, verify health, and then fix forward through the hotfix flow. Keep the weather and billing behaviour backward compatible with currently installed app versions.

Always document the incident.

## 14. Using Claude Code with this workflow

- `CLAUDE.md` carries a short summary of §3, §4 and §10 and points here.
- `.claude/commands/commit.md` builds correct commits (`/commit`).
- Suggested later commands: `/pr`, `/hotfix`, `/promote` (these read this file and check source/target and branch names).
- Optional hooks block commits or pushes on `main`, `dev`, `prod` and any force push. GitHub rulesets remain the final authority because hooks only protect local machines **[Verify hook configuration in `/hooks` on your Claude Code version]**.

## 15. Summary diagrams

```
REGULAR FLOW
feature/* | bugfix/* | chore/* | docs/*  ──squash──►  main  ──merge──►  dev  ──merge──►  prod

HOTFIX FLOW
prod ──► hotfix/* ──merge──► prod ──► (release)
                  └──merge──► dev
                  └──merge──► main
```

Final rules: never merge feature/bugfix/chore/docs branches into `dev` or `prod`; never merge `main` into `prod`; never merge `prod` itself back; never deploy without required approval.
