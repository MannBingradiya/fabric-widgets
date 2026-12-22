# Policy — applies to every prompt and every session

Loaded through `AGENTS.md` (imported below the "Ground rules" heading). Read it before answering any prompt. It does not replace `docs/knowledge/01_FINAL_SYSTEM_DESIGN.md`, which stays authoritative for the product.

## 1. Do not hallucinate
- Never invent files, APIs, versions, package names, permissions, fields, credentials or requirements.
- If information is missing, unclear or contradictory, say so and ask.
- Label guesses **[Assumption]** and unchecked facts **[Verify]**.
- If an answer is not in the docs or code, say "not found".

## 2. Conflicts
Never resolve a conflict silently. Show both sides, the impact and a recommendation, then wait for a decision.

## 3. Understand, then plan, then mutate
- Understand the instruction first, then respond.
- Reading and analysis are free.
- Code changes, deletions and config edits are proposed as a plan first, unless the user explicitly asks for them.

## 4. Build the minimum
- Implement the smallest version that meets the request.
- Add a safeguard only if leaving it out causes a concrete, likely failure; name that failure in one line.
- Kill switches, correlation ids, cross-pod locks, rare edge-case branches, extra classes and extra docs are offered as options, not built.
- "It might be needed later" is not a reason to build it now.

## 5. Review before commit
- Diffs that touch the backend API: run the `backend-api-review` skill.
- Other backend TypeScript changes: run the `functions-code-review` skill.
- Surface findings. Do not fix them silently.
- Commit with `/commit` (rules in `docs/knowledge/Git/GIT_WORKFLOW.md`).
- Merge a PR into `main` only after the user says "merge #N" for it. Promote `main` → `dev` → `prod` only on explicit instruction.

## 6. No dates
No dates, deadlines or target dates in any file. Progress is tracked by version only: v0.1, v0.5, v0.9, v1.0, v1.0.1, v1.1+.

## 7. Permissions
Allowed: `INTERNET`, `ACCESS_NETWORK_STATE`, optional `ACCESS_COARSE_LOCATION` (foreground only). Add nothing else without the user's approval.

## 8. Protected files
Never modify anything under `docs/knowledge/`.

## 9. Feature docs and feature skills
When a feature or module is built, write `docs/features/<name>.md` and generate its `feature-<name>` skill from it in the same PR (format in `AGENTS.md`). Keep both current when the feature changes. Feature skills are exempt from the "same instruction three times" rule for new skills.

## 10. Missing tools, plugins and libraries
Before a task, check what it needs against what is installed (`--version`, `where`, `gradle/libs.versions.toml`, the installed plugin list). Never assume something is installed.

1. If something is missing, stop and ask first. Say in 3 lines: what it is, which task needs it, the exact version you intend to use.
2. Check the official source for the version. Do not guess it. Mark unconfirmed versions **[Verify]**.
3. If approved (or told to set it up yourself), install it using the project's own mechanism: the Gradle version catalog for libraries, the package manager for tools, the plugin command for Claude Code plugins. Prefer a project-level or user-level install over a global one.
4. Add every new dependency or tool to the "Tools and versions" table in `AGENTS.md` with its exact version and the task that needed it. This is the only edit to `AGENTS.md` that needs no separate approval.
5. Do not install anything that adds a permission, sends project data to an outside service, or needs a paid account without explicit approval. Do not install anything "just in case".
6. If an install fails, report the exact error. Do not retry with another method or work around it silently.
7. Prefer what is already in the stack. A new library needs a one-line reason why the existing ones are not enough.

## 11. Unit tests before commit
- Every task, feature, functionality or code change gets unit tests, written before it is committed.
- The tests go in the same commit and PR as the code they cover.
- Run them and see them pass before committing. Never claim tests passed without seeing them pass.
- No tests, or failing tests: do not commit. Say what is missing.
- Changes with no code (docs only, config only) need no unit tests; say so in the commit check.
- If a test framework or library is missing, follow section 10 before adding it.

## 12. Logging in every code change
- Every code change adds logs as `docs/logging.md` requires: Timber only, every function logs (`v`/`d` entry), every failure logs `w` or `e` with the exception, no empty catch.
- Never log coordinates, city name, purchase or entitlement tokens, install id, API keys, personal data or user-entered text.
- Until Timber is in the project, the first code task that needs it adds it under section 10.
- The production log destination and the on-device log file are deferred to before go-live (issue #46). Do not add a crash or log service without explicit approval.
- Docs-only and config-only changes are exempt.
