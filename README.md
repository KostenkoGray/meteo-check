# Капітошка

Android application «Капітошка» (Meteo Check) for coordinate-based weather and marine conditions.

## First implementation (0.1.0)
- Manual WGS84 coordinate entry and device GPS location.
- Current weather conditions from Open-Meteo.
- Four-hour forecast for the next 24 hours (six future points).
- Wind formatted as one line: direction, average speed and gusts in m/s.
- Pressure in mmHg, visibility in cables, cloud cover in octas.
- Marine wave height in centimetres, Douglas sea-state scale and current speed in knots when marine model data are available.
- Saved coordinate points with names, rename and delete.
- Copy current conditions as a plain text report.
- Last successful response cached locally.
- Separate Danube tab with four Ukrainian gauge stations: Reni, Izmail, Kiliia and Vylkove.
- Observed water level and water temperature when published by the station source; reading timestamps and freshness status.
- The River tab calculates the observed water-level change over 24 hours and 7 days from the station's daily reference series; it shows no value when the comparison reading is too far from the target time.

## Data provider
Weather and marine data are provided by [Open-Meteo](https://open-meteo.com/). The free API is intended for non-commercial use and requires attribution under CC BY 4.0. Review current terms before redistribution or commercial use. Danube station readings are provided by [DanubeAlert](https://danubealert.arcm.ro/en/) and must be displayed with source attribution.

Marine current and wave forecasts are model data, not navigational observations. Near-coast model resolution and automatic land/sea selection can be uncertain. Danube gauge level is relative to the local gauge zero and is not water depth. Do not use this application as the sole source for navigation or safety-critical decisions.

## Build
Open the project root in Android Studio and sync Gradle. Then run the app configuration on an Android device or emulator.

- Minimum Android: API 26 (Android 8.0)
- Compile SDK: 36
- Java target: 17

- Compile SDK: 36 (Compose BOM 2026.06.01 / Compose 1.11.x).
