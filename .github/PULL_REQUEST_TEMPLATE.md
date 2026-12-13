## What changed

## Why
Closes #

## How tested
<!-- Commands run and real results. Do not claim tests passed unless they did. -->

## Screenshots
<!-- Required for UI or widget changes: Linen/Denim × Light/Dark where relevant. -->

## Checklist
- [ ] Branch is `feature|bugfix|chore|docs/<issue#>-<slug>` from `main` (or `hotfix/` from `prod`)
- [ ] Target and merge method are correct (to `main`: squash; promotion and hotfix: merge commit)
- [ ] Commits follow `type(scope): summary` (≤ 72 chars)
- [ ] No secrets, keystores, `local.properties`, `.env` or service-account JSON
- [ ] No new permission beyond INTERNET, ACCESS_NETWORK_STATE, ACCESS_COARSE_LOCATION (or approved)
- [ ] New dependency recorded in `AGENTS.md` with version and reason
- [ ] Room schema JSON plus migration test included (if the schema changed); no destructive migration
- [ ] Contrast-guard and golden tests pass (if `core-fabric` or `widgets` changed)
- [ ] `backend-api-review` / `java-code-review` run (backend changes); findings listed below
- [ ] Licence ledger updated (new texture, font or wallpaper)
- [ ] `docs/project_status.md`, `docs/Architecture.md`, `docs/features/` updated if requirements or features changed
- [ ] No dates or deadlines added to any file

## Review findings
