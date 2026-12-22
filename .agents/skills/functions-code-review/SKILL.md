---
name: functions-code-review
description: Review fabric-backend (Firebase Cloud Functions, TypeScript) changes that do not touch the HTTP API (services, Firestore transactions, cache, scheduled and Pub/Sub functions, migration scripts, rules, indexes, config, tests). Use before committing any such change.
---

# Functions code review

Review the staged or branch diff. Report findings; do not fix them silently. If the diff touches the `api` handlers, request/response types or error handling, use `backend-api-review` too. Platform rules: `docs/decisions/D5_BACKEND_FIREBASE.md`.

## Steps
1. Get the diff (`git diff main...HEAD` or `git diff --cached`) and list the changed files.
2. Check each item below. For each finding give: file:line, the problem, a concrete failure scenario, and a suggested fix.
3. Run the backend checks with the repo's scripts if they exist (lint, unit and emulator tests, coverage; the exact commands are in that repo's `AGENTS.md`). Report the real result. If a script does not exist, say so; do not claim the tests passed.
4. End with a verdict: OK to commit, or blocked by N findings.

## Checklist
**Correctness**
- TypeScript `strict`; no `any` without a reason; every promise awaited or returned (no floating promises).
- Firestore read-modify-write only inside a transaction; transactions have no side effects (no provider calls, no logs of data) because they can retry.
- Concurrency: the in-instance single-flight map removes its entry on success and failure; the Firestore lease has an expiry.
- Time from one clock helper (UTC, injectable for tests); no local-time logic.
- HTTP clients have timeouts; global state (Admin SDK, clients, caches) is initialised once per instance.

**Persistence**
- Every change to stored data is a new append-only script `functions/src/migrations/NNN_<desc>.ts`; existing scripts are never edited, renamed or deleted; scripts are idempotent.
- Documents carry `schemaVersion`; `firestore.indexes.json` and TTL fields match the code.
- `firestore.rules` stays deny-all.

**Security and privacy**
- No secrets, tokens or keys in code, tests, fixtures or committed config; secrets only through `defineSecret`; `functions/.secret.local` stays git-ignored.
- Logs contain no coordinates, city, install id, IP, tokens, hashes of tokens, keys or bodies.

**Minimum build**
- No speculative abstractions, unused modules, kill switches or extra config the task did not ask for (POLICY_FILES.md §4).
- No new dependency without a recorded reason and an `AGENTS.md` row (POLICY_FILES.md §10).

**Tests**
- Changed logic has unit tests. Transactions, rules and migrations have emulator tests. No real network calls.
