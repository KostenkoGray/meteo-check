# Meteo Check

Android application for coordinate-based weather and marine conditions.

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

## Data provider
Weather and marine data are provided by [Open-Meteo](https://open-meteo.com/). The free API is intended for non-commercial use and requires attribution under CC BY 4.0. Review current terms before redistribution or commercial use.

Marine current and wave forecasts are model data, not navigational observations. Near-coast model resolution and automatic land/sea selection can be uncertain. Do not use this application as the sole source for navigation or safety-critical decisions.

## Build
Open the project root in Android Studio and sync Gradle. Then run the app configuration on an Android device or emulator.

- Minimum Android: API 26 (Android 8.0)
- Compile SDK: 36
- Java target: 17

## CI artifact

Every successful Android CI run also uploads a debug APK named `meteo-check-debug-apk` as a workflow artifact (retained for 14 days).
