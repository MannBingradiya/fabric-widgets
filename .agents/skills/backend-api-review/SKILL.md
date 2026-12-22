---
name: backend-api-review
description: Review a fabric-backend (Firebase, TypeScript) diff that touches the HTTP API (Express handlers in the `api` function, request/response types, error handling, rate limiting, App Check, weather or billing endpoints). Use before committing any such change.
---

# Backend API review

Review the staged or branch diff. Report findings; do not fix them silently. Sources: `docs/decisions/D5_BACKEND_FIREBASE.md` (platform; wins on stack, database and hosting), `docs/knowledge/05_BACKEND_AND_BILLING.md`, `01_FINAL_SYSTEM_DESIGN.md` §11, §12, §14, §15, `DATABASE_DESIGN.md` §7.

## Steps
1. Get the diff (`git diff main...HEAD` or `git diff --cached`). List the endpoints and types it touches.
2. Check each item below. For each finding give: file:line, the rule broken, the impact, and a suggested fix.
3. If the diff also changes other TypeScript code, run `functions-code-review` as well.
4. End with a verdict: OK to commit, or blocked by N findings.

## Checklist
**Contract**
- Only the documented endpoints exist: `GET /api/v1/weather` (`lat`+`lon` or `q`), `POST /api/v1/billing/verify`, optional `GET /api/v1/billing/status`, `GET /api/v1/health`. Anything new needs an approved decision.
- The Hosting rewrite still maps `/api/v1/**` to the `api` function.
- Changes are backward compatible with installed app versions: no removed or renamed fields, and no new required request fields.
- Every error uses the single shape `{ "error": { "code", "message", "retryAfterSeconds" } }`, with codes from `BAD_REQUEST`, `INVALID_LOCATION`, `RATE_LIMITED`, `UPSTREAM_UNAVAILABLE`, `UNAUTHORIZED`, `INTERNAL`. No stack traces or provider text in responses.
- Correct HTTP status per code (D5 §5.5). `RATE_LIMITED` sets `retryAfterSeconds` and `Retry-After`.

**Input and privacy**
- Every parameter is validated (lat/lon range, city length and characters, UUID `X-Install-Id` / `installId`, `productId`).
- Coordinates are rounded to 1 decimal before use, caching or rate limiting. Firestore document ids are hashes, never a city or coordinates.
- Logs (`firebase-functions` logger) never contain coordinates, city, install id, client IP, purchase tokens or their hashes, entitlement tokens, API keys or bodies.
- The raw purchase token is never stored, only its SHA-256 hash as the document id (D3, D5 §5.6).

**Weather**
- Two-level cache keyed by the rounded location: instance memory, then Firestore `weather_cache`; fresh 20 min, stale-on-error up to 3 h; the code checks ages itself (TTL deletion is not immediate). Values are a [Proposal] unless confirmed.
- Single-flight: one in-instance promise per key plus the Firestore lease across instances.
- Upstream timeout set (5 s [Proposal]); no retry inside a request.
- Rate limits per `X-Install-Id` and per IP in one Firestore transaction; keys are HMACs with the secret, never raw ids or IPs.

**Billing**
- Verify is idempotent: read by token hash; `create()` conflict is caught and re-read.
- Server acknowledgement only if still unacknowledged. The client acknowledges first.
- Entitlement is signed ES256; the private key comes from Secret Manager (`defineSecret`), never the repo; `kid` is set.
- From v0.9: App Check checked on every endpoint where enabled; billing uses `consume: true`.

**Security and config**
- No secrets, keys or provider URLs with keys in code, `.secret.local` or committed config. Secrets come from `defineSecret`.
- Firestore rules stay deny-all. `maxInstances` is set. No CORS wildcard unless justified.

**Tests**
- Tests exist for the changed paths (05 §7, D5 §5.13): cache hit, stale-on-error, single-flight, invalid location, timeout, rate limit (install and IP), error shape, privacy log test; new purchase, duplicate, pending, refunded, Google API failure, `kid` rotation, consumed App Check token. Emulator tests for transactions; no real network calls.
