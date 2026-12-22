---
description: Create a policy-compliant git commit (checks branch, secrets, tests, message format)
argument-hint: [optional hint about the change, e.g. "pending placement fix"]
allowed-tools: Bash(git status:*), Bash(git diff:*), Bash(git branch:*), Bash(git log:*), Bash(git add:*), Bash(git commit:*), Bash(git restore --staged:*), Bash(./gradlew:*)
---

## Context (already collected)

- Current branch: !`git branch --show-current`
- Status: !`git status --short`
- Staged changes: !`git diff --cached --stat`
- Unstaged changes: !`git diff --stat`
- Recent commits (style reference): !`git log --oneline -8`

User hint (may be empty): $ARGUMENTS

## Your task

Create ONE commit following docs/knowledge/Git/GIT_WORKFLOW.md. Do exactly these steps in order. Never push. Never use `--no-verify`, `--amend`, `git add -A` or `git add .`.

### 1. Check the branch
- If the branch is `prod`, `dev` or `main`: STOP. Say direct commits are not allowed and tell the user to create a branch: `feature/<name>`, `bugfix/<name>`, `chore/<name>` or `docs/<name>` from `main` (or `hotfix/<name>` from `prod` for production emergencies). Offer the exact `git switch -c` command, but do not run it unless asked.
- If the branch name does not match `feature/*`, `bugfix/*`, `chore/*`, `docs/*` or `hotfix/*` (lowercase kebab-case), warn and ask whether to continue.

### 2. Check what will be committed
- If nothing is staged and there are changes, choose the specific files that belong to one logical change and stage them by path. If the changes mix unrelated concerns, propose splitting into separate commits and ask which to do first.
- Never stage or commit: `*.jks`, `*.keystore`, `local.properties`, `.env*`, Play service-account JSON, files containing keys, tokens or passwords, build output, `.idea/` or `.gradle/` caches. If any is present, STOP, unstage it with `git restore --staged <path>`, and warn the user.
- Read the diff of what will be committed. If you see a hard-coded secret or API key, STOP and warn.

### 3. Project-specific checks (only when the touched paths match)
- `core-data/` entities, DAOs or the database class changed: the Room schema JSON under the schema directory and a migration (if the version changed) with its migration test must be in the commit. Destructive migration or `fallbackToDestructiveMigration` is not allowed. If missing, stop and say what is missing.
- `core-fabric/` or `widgets/` changed: run the contrast-guard and golden tests with `./gradlew` for those modules and report the result. If they fail, do not commit.
- Other Kotlin module changed: run `./gradlew :<module>:testDebugUnitTest` for the touched modules. Do not invent task names; if a task does not exist, say so and ask.
- Any code change (task, feature, functionality, fix): unit tests covering it must be in the same commit (`POLICY_FILES.md` §11). If they are missing, STOP and say what is missing. Docs-only or config-only changes are exempt; say so in the report.
- Any Kotlin code change: logs must follow `docs/logging.md` (`POLICY_FILES.md` §12): every new or changed function logs, failures log `w`/`e` with the exception, no empty catch, no direct `android.util.Log`, no coordinates, city, tokens, install id or personal data in log text. If missing or violated, STOP and say where.
- New or changed texture, font or wallpaper asset: the licence ledger must be updated in the same commit.
- Backend (`fabric-backend`, Firebase, D5): run the backend lint, unit and emulator tests with that repo's scripts if they exist. Migration scripts (`functions/src/migrations/`) changed: check the new script is added and no old script was edited, renamed or deleted; `firestore.rules` stays deny-all.
- Any added document containing a date, deadline or target date for the project: flag it (project rule: versions and effort only).
- Kotlin or Gradle files changed: run `./gradlew detekt ktlintCheck` (the CI "Quality" job) and report the result. If it fails, do not commit; `./gradlew ktlintFormat` may fix style findings.

If a check cannot be run (tool missing, task name unknown), say so plainly. Do not claim tests passed unless you saw them pass.

### 4. Write the message
Format: `type(scope): summary`
- type: feat, fix, refactor, perf, test, docs, build, ci, chore, assets
- scope: app, fabric, data, network, design, feature, widgets, db, billing, weather, backend, docs, ci, build, assets
- Summary: imperative, lowercase start, no trailing period, at most 72 characters.
- Add a short body only when the reason is not obvious (explain why, not what). Add `Refs: <task>` if the user gave a task id. Do not invent task ids.
- Describe only what is actually in the diff. Do not mention things you did not change.

### 5. Commit and report
- Run `git commit -m "<subject>"` (add a second `-m` for the body if you wrote one).
- Report: the commit hash and message, files included, which checks ran and their results, and anything skipped.
- Next step to tell the user: push the branch and open a **draft** PR into `main` (or into `prod` for a hotfix) using the PR template; mark it ready (`gh pr ready <N>`) only when the task is done and local checks pass (`docs/features/ci.md` "Push and PR flow"). Do not push.

## Hard rules
- One logical change per commit.
- Be honest about anything not verified.
- If anything is unclear (branch purpose, which files belong), ask before committing.
