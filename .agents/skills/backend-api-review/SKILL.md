---
name: backend-api-review
description: Review a fabric-backend diff that touches the HTTP API (controllers, request/response DTOs, error handling, rate limiting, weather or billing endpoints). Use before committing any such change.
---

# Backend API review

Review the staged or branch diff. Report findings; do not fix them silently. Sources: `docs/knowledge/05_BACKEND_AND_BILLING.md`, `01_FINAL_SYSTEM_DESIGN.md` §11, §12, §14, §15, `DATABASE_DESIGN.md` §7.

## Steps
1. Get the diff (`git diff main...HEAD` or `git diff --cached`). List the endpoints and DTOs it touches.
2. Check each item below. For each finding give: file:line, the rule broken, the impact, and a suggested fix.
3. If the diff also changes other Java code, run `java-code-review` as well.
4. End with a verdict: OK to commit, or blocked by N findings.

## Checklist
**Contract**
- Only the documented endpoints exist: `GET /api/v1/weather` (`lat`+`lon` or `q`), `POST /api/v1/billing/verify`, optional `GET /api/v1/billing/status`, plus the health endpoint. Anything new needs an approved decision.
- Changes are backward compatible with installed app versions: no removed or renamed fields, and no new required request fields.
- Every error uses the single shape `{ "error": { "code", "message", "retryAfterSeconds" } }`, with codes from `BAD_REQUEST`, `INVALID_LOCATION`, `RATE_LIMITED`, `UPSTREAM_UNAVAILABLE`, `UNAUTHORIZED`, `INTERNAL`.
- Correct HTTP status per code. `RATE_LIMITED` sets `retryAfterSeconds`.

**Input and privacy**
- Every parameter is validated (lat/lon range, city length, UUID `installId`, `productId`).
- Coordinates are rounded to 1 decimal before use, caching or logging.
- Logs never contain precise coordinates, purchase tokens, or the install id next to coordinates.
- The raw purchase token is never stored, only its SHA-256 hash (unless the open decision in DATABASE_DESIGN §7 has changed).

**Weather**
- Cache keyed by the rounded location; stale-on-error; single-flight per key. TTL values are a [Proposal] unless confirmed.
- Upstream timeout is set; retries only on transient failures, with backoff.
- Rate limits are per `X-Install-Id` and per IP.

**Billing**
- Verify is idempotent: lookup by token hash; the unique-constraint violation is caught and re-read.
- Server acknowledgement only if still unacknowledged. The client acknowledges first.
- Entitlement is signed ES256; the private key comes from config/secret, never the repo; `kid` is set.

**Security and config**
- No secrets, keys or provider URLs with keys in code or committed properties. They come from environment variables.
- HTTPS assumed in prod config. No CORS wildcard unless justified.

**Tests**
- Tests exist for the changed paths (see 05 §7): cache hit, stale-on-error, single-flight, invalid location, timeout, rate limit; new purchase, duplicate, pending, refunded, Google API failure, `kid` rotation.
