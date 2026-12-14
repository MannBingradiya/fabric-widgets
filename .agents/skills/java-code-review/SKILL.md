---
name: java-code-review
description: Review Java changes in fabric-backend that do not touch the HTTP API (services, repositories, JPA entities, Flyway migrations, config, tests). Use before committing any such change.
---

# Java code review

Review the staged or branch diff. Report findings; do not fix them silently. If the diff touches controllers, DTOs or error handling, use `backend-api-review` too.

## Steps
1. Get the diff (`git diff main...HEAD` or `git diff --cached`) and list the changed files.
2. Check each item below. For each finding give: file:line, the problem, a concrete failure scenario, and a suggested fix.
3. Run the backend tests with the repo's wrapper if it exists (`./gradlew test`). Report the real result. If the wrapper or task does not exist, say so; do not claim the tests passed.
4. End with a verdict: OK to commit, or blocked by N findings.

## Checklist
**Correctness**
- Null handling; `Optional` is not used as a field or parameter.
- Transactions sit on service methods, not controllers; there are no self-invocation `@Transactional` traps.
- Concurrency: shared caches are thread-safe; no check-then-act without a constraint or lock.
- Time is `Instant`/UTC; no `new Date()`.
- Resources are closed; HTTP clients have timeouts. Use `RestClient`, not the deprecated `RestTemplate`.

**Persistence**
- Every schema change is a new Flyway file `V<n>__<desc>.sql`. Existing migration files are never edited.
- The entity matches the migration (names, nullability, lengths, unique constraints).
- No N+1 queries in loops.

**Security and privacy**
- No secrets, tokens or keys in code, tests or committed properties.
- Logs contain no tokens, coordinates or personal data.

**Minimum build**
- No speculative abstractions, unused classes, kill switches or extra config the task did not ask for (POLICY_FILES.md §4).
- No new dependency without a recorded reason and an AGENTS.md row (POLICY_FILES.md §10).

**Tests**
- Changed logic has unit tests. Repository changes have integration tests against PostgreSQL where the project has them.
