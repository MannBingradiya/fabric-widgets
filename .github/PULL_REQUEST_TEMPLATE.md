## What changed

## Why
Closes #

## How tested
<!-- Commands run and real results. Do not claim tests passed unless they did. -->

## Screenshots
<!-- Required for UI or widget changes: Linen/Denim × Light/Dark where relevant. -->

## Checklist

### Branch and commits
- [ ] Branch is `feature|bugfix|chore|docs/<issue#>-<slug>` from `main` (or `hotfix/<issue#>-<slug>` from `prod`)
- [ ] Target and merge method are correct (to `main`: squash; promotion and hotfix: merge commit)
- [ ] PR title and commits follow `type(scope): summary` (≤ 72 chars)

### Testing
- [ ] Every code change has unit tests in this PR (`POLICY_FILES.md` §11); docs-only or config-only changes are exempt
- [ ] `./gradlew testDebugUnitTest` passes locally
- [ ] Room schema JSON plus migration test included (if the schema changed); no destructive migration
- [ ] Contrast-guard and golden tests pass (if `core-fabric` or `widgets` changed)

### Coverage
- [ ] Coverage stays at or above `config/coverage.properties` (80% line, 70% branch, 90% new code)
- [ ] No coverage exclusion added without an approved decision

### Quality
- [ ] `./gradlew detekt ktlintCheck lintDebug` passes locally
- [ ] "CI Gate" and "Rules Gate" are green
- [ ] `backend-api-review` / `functions-code-review` run (backend changes, in `fabric-backend`); findings listed below

### Security and privacy
- [ ] No secrets, keystores, `local.properties`, `.env` or service-account JSON
- [ ] No new permission beyond INTERNET, ACCESS_NETWORK_STATE, ACCESS_COARSE_LOCATION (or approved)
- [ ] New dependency recorded in `AGENTS.md` with version and reason
- [ ] No tokens, coordinates or personal data in logs
- [ ] Logs added per `docs/logging.md` (every function; `w`/`e` with exception on failures; no empty catch)

### Docs
- [ ] Licence ledger updated (new texture, font or wallpaper)
- [ ] `docs/project_status.md`, `docs/Architecture.md`, `docs/features/` updated if requirements or features changed
- [ ] No dates or deadlines added to any file
- [ ] `docs/knowledge/` not changed

## Review findings
