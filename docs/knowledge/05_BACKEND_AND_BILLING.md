# 05 — Backend and Billing (v2, rebuilt from 01 v1.2)

The original 05 was not available. Endpoint shapes below follow decisions made earlier in this project; field-level details that I could not confirm are marked **[Source needed]** or **[Proposal]**.

## 1. Role
Thin Spring Boot service with two jobs: cached weather proxy and Google Play purchase verification. No user accounts. Hosting platform and weather provider: not yet decided.

## 2. Weather

`GET /api/v1/weather?lat={}&lon={}` or `?q={city}`

- Coordinates rounded to 1 decimal (about 11 km) before use and caching.
- Cache in memory, key = rounded location; fresh TTL 20 min, serve stale on provider error up to 3 hours; single-flight loading per key **[Proposal values]**.
- Response includes current conditions, forecast periods needed by wx widgets, `usEpaIndex` and `pm25`. The app derives air-quality bands from the index only. Exact field list **[Source needed: original 05 §4]**.
- Rate limits **[Proposal]**: 30 requests/hour per `X-Install-Id`, 300/hour per IP.
- Never log precise coordinates or the install id with coordinates.
- Provider keys live in a secret manager; the APK contains none.
- Before choosing a provider, fill this checklist: base URL, auth, request params, response schema, error codes, timeout, retry, rate limits, cache terms, attribution, privacy impact.

Error body (all endpoints):
```json
{ "error": { "code": "RATE_LIMITED", "message": "…", "retryAfterSeconds": 60 } }
```
Codes: `BAD_REQUEST`, `INVALID_LOCATION`, `RATE_LIMITED`, `UPSTREAM_UNAVAILABLE`, `UNAUTHORIZED`, `INTERNAL`.

## 3. Billing

`POST /api/v1/billing/verify` body: `{ productId, purchaseToken, installId }`. Optional `GET /api/v1/billing/status?installId=`.

Why the flow changed: unacknowledged Play purchases are refunded automatically after 3 days **[Verify the current window]**. If only the server acknowledged, a backend outage at purchase time could cost the user their purchase.

Flow:
1. App launches billing flow, receives purchase.
2. **App acknowledges immediately** and unlocks Pro locally.
3. When online, app calls verify. Server: lookup by SHA-256 of token; if new, call Google's purchase API; require purchased state; acknowledge if still unacknowledged (idempotent); upsert row; return signed entitlement.
4. Entitlement is a signed token (ES256; private key on server only; public keys embedded in the app, selected by `kid`). It backs up Play's local state.
5. App re-verifies at most daily. On refund or void, Pro features lock; user settings are kept.

Concurrency: unique constraint on token hash; on violation re-read and return the existing result.

Database: see `DATABASE_DESIGN.md` §7 (`purchase_verification`, Flyway V1).

## 4. Security
HTTPS only. Secrets in a secret manager. No raw tokens or coordinates in logs. Input validation on every parameter. Rate limiting. Dependency updates and key rotation procedure (new `kid`, keep old public key in the app for one release). The decision whether to store the raw purchase token (encrypted) for server-side refund detection is open (see DATABASE_DESIGN §7).

## 5. Privacy and Data safety inputs
City name (manual): sent to backend and weather provider. Rounded coordinates: sent to backend only if the user enables "Use my location". Purchase token: sent to backend for verification. Install id: random UUID used for rate limiting and verification. The Play Data safety form and privacy policy must match this exactly.

## 6. Operations
Environments: dev, staging, production with separate credentials. Health endpoint, structured logs without personal data, alerts on upstream failure rate. Deployment process depends on the hosting choice **[open]**.

## 7. Tests
Weather: cache hit, stale-on-error, single-flight under concurrency, invalid location, upstream timeout, rate limit. Billing: new purchase, duplicate request, pending purchase, refunded, Google API failure, signature verification with `kid` rotation.
