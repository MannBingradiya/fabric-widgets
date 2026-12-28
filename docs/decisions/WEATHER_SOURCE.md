# Weather source: MET Norway, called from the app

**Status:** the user decided not to build a backend for weather. They chose Firebase as the backend and a free weather API. The route below was chosen by Claude after the user said "continue" without picking between the options offered (#150). The user can change it.

## Decision
The app calls **MET Norway Locationforecast 2.0 `compact`** (`https://api.met.no/weatherapi/locationforecast/2.0/compact`) directly. No backend proxy for weather.

| Option | Why not chosen |
|---|---|
| Open-Meteo free tier | Non-commercial use only. The app sells a Pro upgrade. |
| WeatherAPI.com through a Firebase function (01 §11, the prototype's choice) | A function that calls an outside service needs the Firebase Blaze plan (pay as you go), and the paid WeatherAPI tier was still open. |

## Why MET Norway
- Free, including commercial use, under CC BY 4.0 and NLOD 2.0 (docs.api.met.no FAQ and License).
- No API key, so nothing secret in the APK (01 §11 still holds).
- `compact` has what `wx-wx0` (Current Weather) and `wx-wx2` (Three-day Forecast) show: the current temperature and condition, and enough hourly temperatures for 3 daily highs and lows. Neither widget shows air quality.

## MET's rules, and how the app follows them
- **Identify the app:** every request sends `User-Agent: FabricWidgets/1.0 <contact>`. MET bans generic agents (okhttp, Dalvik, Java) with a 403 and asks for a non-personal email, a working website or a store app name. The contact comes from the `metno.contact` build setting (`local.properties` or `-P`), never from the source. Without it the app makes no weather requests and logs why.
- **At most 4 decimals:** the app sends 1 decimal (about 11 km). That is also our privacy rule: `RoundedLocation` is the only form a place leaves the phone or is stored in.
- **Cache:** no new request before the stored `Expires` (and at least 30 minutes after a fetch; 3 hours when `Expires` is missing). Then `If-Modified-Since` with the stored `Last-Modified`; `304` keeps the stored data. A failed fetch shows the stored data as stale.
- **Credit:** "Data from MET Norway" where weather is shown (with the weather faces, PR 3), and in Licences. MET's weather icons are MIT (Yr.no) if we use them.

## Effects
- **v0.5 exit 5** was "weather endpoint in staging". With this decision it becomes "weather in the app from MET Norway, checked on the realme". No backend deploy is needed for it.
- **Firebase** stays the backend for billing verification (M2, v0.9). Its functions need Blaze then, whatever the weather route.
- `ACCESS_COARSE_LOCATION` (foreground only) and `INTERNET` were already approved; `INTERNET` is declared in `core-network`, `ACCESS_COARSE_LOCATION` in `core-data` (#152).
- **Privacy and Data safety:** the approximate place (1 decimal, about 11 km), from the typed city or from coarse location, is sent to MET Norway to get the forecast. The Play Data safety form and the privacy policy must say so (approximate location, shared with a third party for app functionality, not stored by us off the phone).
- `core-network` uses the platform `HttpURLConnection`, not Retrofit (Retrofit is not installed and would need approval).
- DATABASE_DESIGN's weather cache table is used unchanged: `Expires` and `Last-Modified` are stored inside its JSON.

## Work
1. Client and cache (#150): `MetNoClient`, `MetNoParser`, `RoundedLocation` in `core-network`; `WeatherRepository` in `core-data`.
2. Location: coarse location (asked only when chosen, with a rationale) or a typed city through the platform geocoder; the permission tests moved here from T1.
3. The `wx-wx0` and `wx-wx2` faces, the weather worker with backoff, the weather purge in daily maintenance, the credit, and a realme check (#154). User decisions: the prototype's default sizes only (2x2, 4x2), the credit in the app only (under the weather preview on Detail and in Licences; the faces stay as in the prototype), and an hourly refresh on a network with backoff.

Sources: docs.api.met.no (HowTO, FAQ, Terms of Service, License, locationforecast data model and reference); open-meteo.com terms and pricing.
