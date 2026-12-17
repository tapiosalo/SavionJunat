# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A single-module Android home-screen widget (package `fi.savionjunat`, plain Java, no AndroidX or third-party dependencies) that shows the next two commuter trains from Savio station (`SAV`) toward Helsinki and toward Kerava. Data comes from the Fintraffic Digitraffic live-trains API (no auth; CC BY 4.0). All user-facing strings and the README are in Finnish, so keep new UI text in Finnish.

## Build

- Requires JDK 17 and Android SDK platform 35 (compileSdk/targetSdk 35, minSdk 26). AGP 8.7.3.
- Build with the Gradle wrapper (pinned to Gradle 8.9, distribution checksum verified) or via Android Studio:
  ```
  ./gradlew --no-daemon :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`.
- Locally, `local.properties` (machine-specific, not for version control) sets `sdk.dir`. If JDK 17 isn't on PATH, set `JAVA_HOME` before running `./gradlew`.
- CI (`.github/workflows/build.yml`) runs the same task on push to `main`/`master` or manual dispatch, and uploads the APK as the `Savion-junat-APK` artifact.
- There are no tests and no lint configuration. Per the README, the app has not been verified on a physical device or against a live API response.

## Architecture

Four classes in `app/src/main/java/fi/savionjunat/`:

- **`TrainData`**: fetches and parses the API. `fetch()` uses `HttpURLConnection` (3 s connect / 4 s read timeout, `Digitraffic-User` header, 8 MB cap). `parse(json, now)` is a pure function that turns the JSON into a `Board` with `south` (Helsinki) and `north` (Kerava) lists of `Departure`s, sorted by display time. It's the place to unit-test if tests are added.
  - Direction is decided by which of `HKI` or `KE` appears first among the stops *after* SAV. If neither appears, it falls back to the commercial track (`4` = south, `3` = north).
  - It skips rows that already have an `actualTime`, non-commercial stops (unless cancelled), and trains without a `commuterLineID`. A train with `unknownDelay` stays listed for up to 30 min after its scheduled time.
- **`TrainWidget`** (`AppWidgetProvider`): all refresh and render logic.
  - Refresh triggers: the custom `REFRESH` broadcast (widget tap, `MainActivity.onResume`, exact-alarm permission change), the custom `ALARM` broadcast, and the system `onUpdate` (`updatePeriodMillis` is 30 min as a backstop).
  - Work runs on a single-thread executor under `goAsync()`. Each refresh reschedules the next `ALARM`: 2 min if exact alarms are allowed and the screen is on, otherwise 15 min. It never uses wakeup alarms (`ELAPSED_REALTIME`, not `_WAKEUP`).
  - The last successful JSON is cached in SharedPreferences (`cache`: `json`, `last`). On fetch failure, the cached JSON is re-parsed against the current time if it is under 30 min old and is shown as stale (orange "Vanha").
  - `fill()` maps each `Departure` to the status text and colour: cancelled, stale, unknown delay, schedule-only (no `liveEstimateTime`), late, early, or on time, plus the track (`R<n>`). Status strings are deliberately short (`+12 min`, `−2 min`, `Myöh., ei arviota`) because they share a line with the departure time.
- **`MainActivity`**: a programmatic UI with no layout XML. It has buttons to pin the widget and to request the `SCHEDULE_EXACT_ALARM` permission, and it triggers a refresh on resume.
- **`AlarmPermissionReceiver`**: re-triggers a refresh when the exact-alarm permission state changes, so the alarm cadence updates.

## Widget layout

`res/layout/train_widget.xml` has a header row ("Saviolta", update time, ↻) above two columns: Keravalle (`north*`) on the left and Helsinkiin (`south*`) on the right. Each departure is a single row: the time (`*_time`) followed by the status (`*_status`), which ellipsizes if it doesn't fit.

- The view IDs (`north1_time`, `south2_status`, `updated`, `refresh`, `root`, …) are referenced by the `SOUTH`/`NORTH` slot arrays in `TrainWidget`, so update both together. Column order is set by the layout only, not the code.
- The widget is designed to fit one home-screen row: `res/xml/train_widget.xml` sets the default size to 4×1 cells (`targetCellWidth`/`targetCellHeight`) and the minimum height to 90 dp. The content is about 80 dp tall, so check vertical space before adding rows or enlarging text. When the widget is taller than one row, the content stays vertically centred.
- A widget already on the home screen keeps its old size after an app update. The user has to resize it, or remove it and add it again.

## Code style

The existing Java is deliberately compact: many statements per line and wildcard imports. Match the surrounding style when editing rather than reformatting whole files.
