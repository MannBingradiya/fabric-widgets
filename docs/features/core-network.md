# core-network

## Purpose
Talks to services outside the phone. Today: weather from MET Norway Locationforecast 2.0 `compact`, called directly from the app (decision `docs/decisions/WEATHER_SOURCE.md`, #150). No Retrofit and no other HTTP library: the platform `HttpURLConnection`.

## Key files
- `core-network/src/main/java/com/widgets/widgetsapp/core/network/weather/`
  - `RoundedLocation.kt`: a place rounded to 1 decimal (about 11 km). The only form a place leaves the phone or is stored in. `key` is the query text and the cache key; `toString` hides it; `parse(key)` reads a stored key back (null when invalid, #152).
  - `MetNoClient.kt`: `fetch(location, lastModified)` returns `FetchResult.Fresh` (body, `Expires`, `Last-Modified`), `NotModified` or `Failed(code, reason)`. Sends `User-Agent: FabricWidgets/1.0 <contact>` and `If-Modified-Since`. `fromBuild()` uses `BuildConfig.METNO_CONTACT`.
  - `MetNoParser.kt`: `parse(body, zone, now)` gives a `WeatherReport`: the temperature and symbol of the last entry at or before `now` (the first entry when there is none, or without `now`), days before `now`'s local date dropped, and 3 local days with high, low (from the hourly temperatures; `compact` has no daily values) and the symbol nearest local noon. Missing symbols fall back to the 6- or 12-hour period, then `unknown`. Null when there is no usable timeseries.
  - `WeatherReport.kt`: `WeatherReport`, `DayForecast` (Celsius; units are converted at display).
  - `HttpTransport.kt`: `HttpTransport` (one GET; tests stand in for it) and `UrlConnectionTransport` (15 s timeouts, no redirects, error bodies read).
- `core-network/src/main/AndroidManifest.xml`: `INTERNET`.
- `core-network/build.gradle.kts`: `metno.contact` from `local.properties` or `-P` into `BuildConfig.METNO_CONTACT`.

## Workflows
- Weather for a place: `WeatherRepository.weather(RoundedLocation.of(lat, lon))` in `core-data` (cache rules there), which calls `MetNoClient.fetch`.
- Set the contact for a build that should fetch weather: add `metno.contact=<non-personal email, website or store app name>` to `local.properties`. Never commit it, never hard-code it. Without it `MetNoClient.enabled` is false and no request is made. `:app:bundleRelease` stops without a contact (`checkMetnoContact`, #157), so a store bundle always fetches; `assembleRelease` (CI) is not checked.

## Data and permissions
- `INTERNET` (approved). Only `RoundedLocation` goes out. No key and no secret.
- Logs: HTTP codes and counts only. Never a coordinate, a city or the contact.

## Tests
`./gradlew :core-network:testDebugUnitTest` (JVM):
- `MetNoParserTest`: current entry (also the latest past entry with `now`, past days dropped); local days with high, low and the noon symbol; the zone moves the day boundary; symbol fallbacks; broken bodies give null. The fixture `MetNoFixture` is hand-made in the documented shape, not a recorded response.
- `RoundedLocationTest`: 1-decimal rounding, shared keys nearby, hidden `toString`, range check.
- `MetNoClientTest`: fresh with `Expires` and `Last-Modified`, the URL and User-Agent; `304` with `If-Modified-Since`; HTTP and network errors; no contact means no request; RFC 1123 dates; `UrlConnectionTransport` against a local JDK `HttpServer` (headers out, body and error body in); the build client follows the build contact.

## Known limits
- No `altitude` parameter yet (MET's own topography is used; it may be off in hilly places).
