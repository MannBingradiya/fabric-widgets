# D5 — Backend platform: Firebase

**Status: decided by the user.** The backend moves from Java 21 + Spring Boot + PostgreSQL to **Firebase**. User choices made with this decision:

| Choice | Decision |
|---|---|
| Platform | Firebase (Cloud Functions 2nd gen, Firestore, Secret Manager, Cloud Scheduler, Firebase Hosting rewrites, Cloud Logging) |
| Language | **TypeScript** on Node.js (Cloud Functions for Firebase has no Java runtime) |
| App Check | Planned for **v0.9** (with billing and the closed test); B1 works without it |
| Region | **Open** (part of D2); local emulator work needs none; decide before the first staging deploy. Firestore's region cannot be changed later |
| Repo | Unchanged: `fabric-backend` (separate, private), built in its own chat/folder |

Facts below were checked in the official Firebase docs (Context7) when this decision was written; quotas and prices change, so values marked **[Verify]** must be checked again when the work starts.

---

## 1. What D5 overrides in the knowledge base

`docs/knowledge/` is read-only and `01_FINAL_SYSTEM_DESIGN.md` wins on conflict. **On the points in this table only, D5 wins** (user decision). Everything not listed, such as endpoints, error shape, cache and rate-limit values, billing flow, privacy and tests, stays exactly as the knowledge base says.

| Source (read-only) | What it says | Now (D5) |
|---|---|---|
| 01 §2 D3, §4, §11, diagrams; 05 §1; project_spec §6, §7 | Thin **Spring Boot** service | Thin **Firebase** backend (Cloud Functions, TypeScript) |
| project_spec §6 backend stack | Java 25, Spring Boot 4.2.0 (`RestClient`), PostgreSQL 18.7 + Flyway, Caffeine, ES256 JWT library | Node.js 22 + TypeScript, `firebase-functions`, `firebase-admin`, Firestore, an ES256 JWT library **[to approve]** |
| DATABASE_DESIGN §1, §7 | `purchase_verification` table in PostgreSQL, Flyway V1, JPA entity | Firestore collection `purchase_verifications`, document id = token hash (§5.6) |
| 05 §2, 01 §11 | Cache "in memory" | In memory per instance **plus** a shared Firestore cache document (§5.2) |
| PLAN_01 F3 | Spring Boot skeleton with Flyway | Firebase skeleton (Phase 1) |
| PLAN_02 B1 | Deployed to staging | Unchanged goal; staging is a Firebase project (Phase 4) |
| PLAN_03 M2 | `purchase_verification` Flyway V1; deploy backend to production | Firestore collection and migration scripts; production is a Firebase project (Phases 7–8) |
| GIT_WORKFLOW §8 (`dev` CI) | Backend migration test against PostgreSQL | Migration scripts tested against the Firestore emulator |
| GIT_WORKFLOW §9 | Hosting not chosen; deploy workflow added later | Platform chosen: `dev` deploys the staging project, `prod` the production project (region still open) |
| GIT_WORKFLOW §10.1 | Flyway migrations on the backend | Append-only migration scripts (§5.9) |
| 06 §6, 01 §4, PLAN team lines | Devs B and C (Java/Spring Boot) own the backend | Same owners; the backend language is TypeScript |
| project_spec §5 tooling | Docker for local PostgreSQL | Firebase Emulator Suite; Docker is not needed by the backend |

---

## 2. Why

- No servers to run: no VM, container, TLS or scaling work.
- D2 hosting is partly answered: the platform is chosen; only the region and the budget stay open.
- App Check with Play Integrity can reject calls that do not come from the real app, a stronger guard than the install id.
- Play Real-time developer notifications arrive through Pub/Sub, which Functions can consume directly (optional, faster refund detection).
- Less code to own: no Spring setup, connection pool or Flyway.

**Accepted downsides**
- The **Blaze** (pay-as-you-go) plan is required to deploy Functions and to call external APIs. It needs a billing card and has **no hard spending cap**, only budget alerts.
- Firebase Functions has no Java; the team writes TypeScript.
- Functions instances share no memory. The shared cache, single-flight and rate limits use Firestore, which costs reads and writes per request.
- There can be a cold start of about 1 s after idle **[Verify]**; the app's worker runs in the background, so users rarely notice.
- Lock-in: Firestore data and triggers do not move to another host as easily as a Spring Boot service would.

---

## 3. App-facing contract (unchanged)

The Android app sees exactly the same API as in 05. The `core-network` client does not change because of D5.

- `GET /api/v1/weather?lat={lat}&lon={lon}` or `GET /api/v1/weather?q={city}`; exactly one of the two forms.
- Header `X-Install-Id` (random UUID from DataStore; rate limiting and verification only).
- Response: current conditions, the forecast periods the weather widgets need, `usEpaIndex` and `pm25`. Exact field list still **[Source needed]**: propose and get approval before coding.
- `POST /api/v1/billing/verify` with `{ productId, purchaseToken, installId }`; optional `GET /api/v1/billing/status?installId=`.
- Health: `GET /api/v1/health` (no data, no secrets).
- One error shape on every endpoint: `{ "error": { "code", "message", "retryAfterSeconds" } }`; codes `BAD_REQUEST`, `INVALID_LOCATION`, `RATE_LIMITED`, `UPSTREAM_UNAVAILABLE`, `UNAUTHORIZED`, `INTERNAL`.
- HTTPS only. Backward compatible once an app version uses it: no removed or renamed fields, no new required request fields.
- From v0.9 (Phase 6): header `X-Firebase-AppCheck` as well; missing or invalid gives `UNAUTHORIZED`.

---

## 4. Architecture on Firebase

```
Android app (core-network, Retrofit; weather worker; billing client)
   │ HTTPS  /api/v1/**   X-Install-Id   (+ X-Firebase-AppCheck from v0.9)
   ▼
Firebase Hosting  ── rewrite /api/v1/** ──►  HTTPS function `api` (Cloud Functions 2nd gen, Node 22, TypeScript, Express router)
                                               ├─ App Check check (v0.9; switchable per environment)
                                               ├─ rate limiter ───────────────► Firestore rate_limits
                                               ├─ GET  /api/v1/weather ─ cache ► Firestore weather_cache ─► WeatherAPI.com (key: Secret Manager)
                                               ├─ POST /api/v1/billing/verify ─► Google Play Developer API (function service account)
                                               │                              └► Firestore purchase_verifications
                                               ├─ GET  /api/v1/billing/status
                                               └─ GET  /api/v1/health
Scheduled function `voidedPurchases` (daily, Cloud Scheduler) ─► Voided Purchases API ─► mark REFUNDED
Pub/Sub function `playNotifications` (optional, RTDN) ─► mark REFUNDED / state changes
Firestore security rules: deny all client access (only the Admin SDK in functions reads or writes)
```

| Part | Firebase service | Note |
|---|---|---|
| API | Cloud Functions 2nd gen, HTTPS (`onRequest`) with one Express app | Hosting rewrite keeps the `/api/v1/...` paths. Hosting has a 60 s request timeout (ours is 5 s upstream) |
| Database | Cloud Firestore (Native mode) | Same region as Functions |
| Secrets | Cloud Secret Manager via `defineSecret` | `WEATHERAPI_KEY`, `ENTITLEMENT_ES256_PRIVATE_KEY`, `RATE_LIMIT_HMAC_KEY` |
| Daily job | `onSchedule` (Cloud Scheduler) | Voided purchases |
| Play notifications (optional) | Pub/Sub trigger | RTDN topic from Play Console |
| Logs | `firebase-functions` logger to Cloud Logging | Structured JSON, which closes the "structured logs" open item |
| Abuse guard (v0.9) | App Check with the Play Integrity provider | Billing uses one-use tokens (`consume: true`) |
| Local dev and tests | Firebase Emulator Suite (Functions, Firestore, Hosting, Pub/Sub) | Needs Java for the Firestore emulator; JDK 21 is installed |

---

## 5. How every backend rule is met

### 5.1 Validation and rounding
- Exactly one of (`lat` and `lon`) or `q`; lat in −90..90, lon in −180..180; `q` length and character checks; `X-Install-Id` must be a UUID. Failures give `BAD_REQUEST` or `INVALID_LOCATION`.
- Coordinates are **rounded to 1 decimal** (about 11 km) before any use: cache key, upstream call, rate limiting, logs (which never contain them anyway).
- Cache key: `ll:<lat1>,<lon1>` or `q:<normalised city>`, where normalised means trimmed, lower-case and with spaces collapsed. Firestore document ids use the SHA-256 of the key, so no city or coordinate appears as an id.

### 5.2 Cache: fresh 20 min, stale-on-error up to 3 h **[Proposal values, unchanged]**
Two levels:
1. **Instance memory** (a small LRU map in the function instance): checked first; free and fast.
2. **Firestore `weather_cache/{sha256(key)}`**: `{ payload, fetchedAt, expireAt }`, shared by all instances.

Read path:
1. Memory, then Firestore. If `now − fetchedAt < 20 min`, serve it (fresh).
2. Otherwise refresh through single-flight (§5.3). On success, write Firestore and memory, then serve.
3. On provider failure or timeout: if the last good value is under 3 h old, serve it (stale-on-error). Otherwise return `UPSTREAM_UNAVAILABLE`.

`expireAt` = `fetchedAt` + 3 h, with a Firestore **TTL policy** on `expireAt`. TTL deletion is not immediate (typically within 24 h), so the code checks the age itself and never trusts that expired documents are gone.

Upstream timeout **5 s [Proposal]**; no retry inside a request (the app's worker retries with backoff). Quota maths unchanged: at most 72 upstream calls a day per always-active key; the WeatherAPI.com Free tier (100,000 a month) covers about 46 always-active keys.

### 5.3 Single-flight per key
- **Inside one instance:** concurrent requests for the same key share one pending upstream promise (a map of in-flight promises).
- **Across instances:** a lease in the cache document. In a Firestore transaction an instance sets `refreshUntil = now + 10 s` only if no lease is active, and that instance calls the provider. Others serve the stale value if one exists, or poll the document for up to 2 s **[Proposal]**, then return `UPSTREAM_UNAVAILABLE`.
- `maxInstances` on `api` is capped (for example 10 **[Proposal]**). This bounds the worst case and the cost.
- Test: N concurrent requests for one key produce exactly one provider call, against the Firestore emulator.

### 5.4 Rate limits: 30/h per install, 300/h per IP **[Proposal values, unchanged]**
- Fixed one-hour windows in Firestore: `rate_limits/{scope}:{hmac}:{windowStart}` with `{ count, expireAt }`. `scope` is `install` or `ip`.
- `hmac` = HMAC-SHA256 of the install id or client IP with the secret `RATE_LIMIT_HMAC_KEY`. **No raw install id or IP is stored**, and the stored value cannot be reversed without the secret.
- One Firestore transaction increments both counters. Over the limit gives `RATE_LIMITED` with `retryAfterSeconds` = seconds to the end of the window.
- Client IP comes from the request as seen behind Firebase Hosting (`X-Forwarded-For` handling **[Verify in the emulator and in staging]**).
- TTL policy on `expireAt` (window end + 1 h) cleans old counters.
- Order inside `api`: App Check (v0.9), then validation, then rate limit, then cache.
- Rate limiting covers every endpoint (05 §4), with limits for billing to be proposed in Phase 7.
- Extra guards: `maxInstances` cap, budget alerts (§5.11) and App Check from v0.9.

### 5.5 Error mapping
- One Express error handler produces the error shape for every failure; no stack traces or provider text leak to the client.
- HTTP status per code **[Proposal]**: `BAD_REQUEST` 400, `INVALID_LOCATION` 400, `UNAUTHORIZED` 401, `RATE_LIMITED` 429 (plus a `Retry-After` header), `UPSTREAM_UNAVAILABLE` 503, `INTERNAL` 500.
- WeatherAPI.com errors map to these codes. "No location found" maps to `INVALID_LOCATION`; a key or quota error maps to `UPSTREAM_UNAVAILABLE`, logged as `error`. Provider error codes **[Verify]**.

### 5.6 Billing (Phase 7, v0.9; flow unchanged from 05 §3 and 01 §12)
- The app acknowledges first and unlocks locally. When online it calls verify; it re-verifies at most daily.
- Firestore `purchase_verifications/{tokenHash}`, where `tokenHash` = SHA-256 hex of the purchase token. Fields, matching DATABASE_DESIGN §7:

| Field | Type | Note |
|---|---|---|
| (document id) | string, 64 hex | Token hash; the id makes it unique (replaces `uq_purchase_token_hash`) |
| `productId` | string | |
| `orderId` | string or null | |
| `installId` | string (UUID) | Single-field index (replaces `ix_purchase_install`) |
| `purchaseState` | string | `PURCHASED`, `PENDING`, `CANCELED`, `REFUNDED` |
| `acknowledged` | boolean | |
| `verifiedAt`, `lastCheckedAt`, `createdAt` | timestamp | |
| `schemaVersion` | number | Starts at 1 (§5.9) |

- Verify, all in a transaction:
  1. Read the document by hash. If it exists and is recent, return the existing result.
  2. Otherwise call the Play Developer API purchase check (the function's service account needs Play Console API access, so no JSON key file is needed), require `PURCHASED`, and acknowledge if still unacknowledged (idempotent).
  3. Write the document with `create()`. If the document already exists (a concurrent duplicate), re-read and return the existing result, which replaces the unique-violation handling.
- **Signed entitlement:** ES256 JWT; the private key comes only from Secret Manager; header `kid`; public keys are embedded in the app and chosen by `kid`. Rotation: new `kid`, old public key kept in the app for one release.
- **Raw token is never stored or logged** (D3 unchanged). The `voidedPurchases` daily job lists voided purchases, hashes each token and marks matching documents `REFUNDED`. The Voided Purchases API covers 30 days, with a quota of 6,000 queries a day.
- Optional `playNotifications` (RTDN over Pub/Sub) marks refunds within minutes. This is offered as an option, not built by default (POLICY §4).
- App Check on billing uses one-use tokens (`verifyToken(token, { consume: true })`); an already-consumed token gives `UNAUTHORIZED`.

### 5.7 Firestore security rules
`firestore.rules` denies every read and write (`allow read, write: if false;`). Only the Admin SDK in the functions touches data. A rules test proves the app or anyone else cannot read or write any collection.

### 5.8 Secrets and accounts
- `defineSecret` for `WEATHERAPI_KEY`, `ENTITLEMENT_ES256_PRIVATE_KEY` and `RATE_LIMIT_HMAC_KEY`, set per Firebase project.
- Locally, a git-ignored `functions/.secret.local` holds the emulator values. It is never committed, and the free WeatherAPI.com key for the live check (Phase 3) goes there.
- Play Developer API access uses the function's runtime service account, granted in Play Console. No service-account JSON in the repo or on developer machines.
- CI deploys (Phase 4) use **Workload Identity Federation** from GitHub Actions, so there is no long-lived key in GitHub secrets **[Verify setup on GitHub Free]**.
- Production secrets never reach `main` or `dev` builds: they live only in the production project.

### 5.9 Schema changes (replaces Flyway)
Firestore has no schema, but the GIT_WORKFLOW §10 rules still apply:
- Every document carries `schemaVersion`.
- Every change to stored data is a new, **append-only** migration script, `functions/src/migrations/NNN_<lowercase_desc>.ts`, run by a one-off admin command. It is idempotent and tested against the emulator. Existing scripts are never edited, renamed or deleted, and the Rules Gate checks this.
- `firestore.indexes.json` and the TTL policies are version-controlled and deployed with the code.
- Migrations are tested in staging before production. Backups and a recovery plan exist before the first production migration (GIT_WORKFLOW §10.5): Firestore point-in-time recovery and/or scheduled exports **[Verify cost]**.

### 5.10 Environments and deploys
| Environment | Firebase project | Git branch | Notes |
|---|---|---|---|
| dev | none: local Emulator Suite (a `demo-` project id, which never touches the cloud) | work branches, `main` CI | Free; needs no Blaze |
| staging | `fabric-staging` **[name to confirm]** | `dev` deploys | Needs Blaze, region and budget |
| production | `fabric-prod` **[name to confirm]** | `prod` deploys | Needs Blaze; separate secrets |

- `.firebaserc` aliases map to the projects.
- `main` runs CI only (build, lint, unit and emulator tests, coverage).
- Rollback: redeploy the previous `backend-v` tag, check health, then fix forward through the hotfix flow (GIT_WORKFLOW §12).

### 5.11 Cost controls
- Blaze plan with **budget alerts** (for example at 50%, 90% and 100% of a monthly budget the user sets). Alerts do not stop spending.
- `maxInstances` caps on every function; `minInstances` = 0 (no idle cost).
- Firestore cost per weather request: one transaction for the two rate-limit counters (2 reads, 2 writes), plus the cache read when instance memory misses, plus one write per refresh. The free daily quotas (about 50,000 reads and 20,000 writes **[Verify]**) cover roughly 10,000 weather requests a day before charges start.
- Cloud Scheduler includes a small number of free jobs per billing account **[Verify]**; we need one.

### 5.12 Logging and privacy
- `firebase-functions` `logger` only (structured; Cloud Logging). This replaces SLF4J/Logback in the backend logging rules.
- Never log coordinates (raw or rounded), city, install id, client IP, purchase tokens or their hashes, entitlement tokens, API keys, URLs containing a key, request or response bodies. Log categories instead: `source=coords|city`, error code, HTTP status, duration, cache `hit|miss|stale|join`, and which limit was hit (`install|ip`).
- Privacy and Data safety inputs (05 §5 and 01 §15) are unchanged, plus three points:
  - data is processed and stored in Google Cloud in the chosen region;
  - rate-limit counters hold an HMAC of the install id and of the IP for up to about a day;
  - from v0.9, App Check uses Play Integrity on the device.

  The privacy policy and Data safety form must state these.

### 5.13 Tests (05 §7 and PLAN_02 and PLAN_03, unchanged list; tool: emulator plus a fake provider)
- Weather: cache hit, stale-on-error, single-flight under concurrency, invalid location, upstream timeout, rate limit per install and per IP, error-shape mapping, the privacy log test (no coordinates, city, install id or key in captured logs).
- Rules: Firestore rules deny all.
- Billing: new purchase, duplicate request (concurrent `create()`), pending purchase, refunded (voided job), Google API failure, signature check with `kid` rotation, App Check consumed token.
- Coverage: 80% line, 70% branch, 90% new code (same targets as both repos). No real network calls in tests.

---

## 6. Phase-wise backend tasks (replaces the backend parts of PLAN_01 F3, PLAN_02 B1 and PLAN_03 M2)

Each phase is its own issue, branch and draft PR in the repo named. Tools are installed only after approval and recorded in that repo's `AGENTS.md` tools table.

| Phase | Version | Repo | Content | Needs |
|---|---|---|---|---|
| 0. Repo setup for Firebase | v0.5 | fabric-backend (#3) | `AGENTS.md`, `POLICY_FILES.md`, `docs/` and `BACKEND_HANDOFF.md` rewritten for Firebase; local hooks; CI and Rules Gate for Node (migration scripts append-only, `firestore.rules` stays deny-all); skills `backend-api-review` and `functions-code-review`; `dev` and `prod` branches | Nothing new installed |
| 1. F3-FB skeleton | v0.5 | fabric-backend | `firebase.json` (Hosting rewrite `/api/v1/**` to `api`, emulators), `functions/` (TypeScript, Node 22), Express app with `GET /api/v1/health` and the error handler, logger wrapper, per-environment config (`.firebaserc`, params, secrets), deny-all `firestore.rules` plus rules test, `firestore.indexes.json`, test runner with emulator, ESLint, coverage, CI job `Build and test` | Approval for: `firebase-tools` CLI, Node 22, TypeScript, test runner, ESLint, coverage tool (versions **[Verify]** at install) |
| 2. B1 weather (mock provider) | v0.5 | fabric-backend | Response shape proposed and approved first; validation and rounding (§5.1); two-level cache (§5.2); single-flight (§5.3); rate limits (§5.4); error mapping (§5.5); fake provider; all tests in §5.13 (weather, rules, privacy) | Phase 1 |
| 3. B1 live check | v0.5 | fabric-backend | A free WeatherAPI.com key in `functions/.secret.local` (local only); one test call `aqi=yes&days=3`; verify the **[Verify]** items of the D1 API checklist in `V0.1_DECISIONS.md` (provider errors, air quality on Free, attribution and caching terms); map provider errors | The user creates the free key |
| 4. B1 staging deploy | v0.5 exit | fabric-backend | Blaze on `fabric-staging`, region chosen, budget alerts, TTL policies, secrets set, Workload Identity Federation, deploy workflow on `dev`, smoke test of all endpoints; PLAN_02 exit 5 ("answers from staging with cache behaviour proven") | **D2: budget and region**; billing card |
| 5. App weather client | v0.5/v0.9 (Android) | fabric-widgets | `core-network` Retrofit client (base URL per build type: the Firebase Emulator Suite on the PC for debug, reached from the connected realme through `adb reverse`, staging for `dev`, production for release), weather worker (30–60 min, network constraint, backoff, expedited on tap), `weather_snapshot` cache, error handling per 01 §14, S7 measurement redone with this worker, #81 noted | Retrofit, OkHttp approval (already in the spec) |
| 6. A1 App Check | v0.9 | both | Android: Firebase App Check SDK with the Play Integrity provider, debug provider for debug builds, `google-services` setup; backend: `X-Firebase-AppCheck` check switched on per environment, `consume: true` for billing; Data safety and privacy policy updated | Approval for the Android dependencies (new Google data flow); Play Console app set up |
| 7. M2-FB billing | v0.9 | fabric-backend | `POST /api/v1/billing/verify`, optional `GET /api/v1/billing/status`, Firestore `purchase_verifications` with migration script `001_purchase_verifications.ts` (`schemaVersion` 1, index), ES256 entitlement with `kid`, server acknowledgement backup, `voidedPurchases` daily job, billing rate limits, optional RTDN; all billing tests; humans review billing line by line | Play Console account (registration fee: budget), Play Developer API access for the service account, ES256 JWT library approval |
| 8. Production | v0.9 ("backend in production") | fabric-backend | `fabric-prod` project, separate secrets, deploy workflow on `prod`, alerts on upstream failure rate, budget alerts, backups and a recovery plan before the first production migration, rollback check, `backend-v` tags | Budget; Phase 4 done |

---

## 7. Still open

1. **D2 region and monthly budget**, needed before Phase 4; the Firestore region is permanent.
2. Paid WeatherAPI.com tier (budget).
3. Google Play Console registration fee (budget), needed for Phases 6–8.
4. Firebase project names and whether the user's Google account or a team account owns them.
5. Versions of `firebase-tools`, `firebase-functions`, `firebase-admin`, TypeScript, the test runner and the JWT library **[Verify at install]**. Supported runtimes when checked: Node.js 22 and 20 (18 deprecated). The installed Node is v24, which is not a Functions runtime, so Node 22 is needed for parity.
6. The production log destination for the app (#46): Crashlytics would now reuse the same Firebase project, but it still needs explicit approval and a Data safety update.
7. The team learns TypeScript, so humans still review billing line by line.
