---
name: feature-core-network
description: How :core-network fetches weather from MET Norway (RoundedLocation, MetNoClient with the metno.contact User-Agent, MetNoParser for compact, HttpTransport on HttpURLConnection). Use when changing weather requests or parsing, adding another network call, or when a core-network test fails.
---

# core-network

Source of truth: `docs/features/core-network.md`; decision `docs/decisions/WEATHER_SOURCE.md`.

## Key files
- `core-network/src/main/java/com/widgets/widgetsapp/core/network/weather/` — `RoundedLocation.kt`, `MetNoClient.kt`, `MetNoParser.kt`, `WeatherReport.kt`, `HttpTransport.kt`
- `core-network/build.gradle.kts` — `metno.contact` into `BuildConfig.METNO_CONTACT`
- Tests: `core-network/src/test/...` (JVM; `MetNoFixture`, local JDK `HttpServer`)

## Workflows
- Weather goes through `WeatherRepository` in `core-data`, never straight from UI or widgets.
- Builds that fetch weather need `metno.contact` in `local.properties` (non-personal email, website or store app name).

## Rules
- Only `RoundedLocation` (1 decimal) leaves the phone or is stored. Never log a coordinate, a city or the contact.
- Keep MET's rules: identifying User-Agent, honour `Expires`, send `If-Modified-Since`, at most every 30 minutes for one place.
- No new HTTP library without approval (`HttpURLConnection` today).
