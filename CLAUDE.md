# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A single-module Android home-screen widget (package `fi.savionjunat`, plain Java, no AndroidX or third-party dependencies) that shows the next two commuter trains from Savio station (`SAV`) toward Kerava and toward Helsinki, plus the next two K, R and Z trains departing Helsinki (`HKI`) toward Kerava. Data comes from the Fintraffic Digitraffic live-trains API (no auth; CC BY 4.0). All user-facing strings and the README are in Finnish, so keep new UI text in Finnish.

## Build

- Requires JDK 17 and Android SDK platform 35 (compileSdk/targetSdk 35, minSdk 26). AGP 9.5.3, build-tools 36. `gradle.properties` sets `android.builtInKotlin=false` so AGP 9 does not add kotlin-stdlib (~2 MB) to this pure-Java app; that option is deprecated and goes away in AGP 10.
- Build with the Gradle wrapper (pinned to Gradle 9.9.4, distribution checksum verified) or via Android Studio:
  ```
  ./gradlew --no-daemon :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`.
- Locally, `local.properties` (machine-specific, not for version control) sets `sdk.dir`. If JDK 17 isn't on PATH, set `JAVA_HOME` before running `./gradlew`.
- CI (`.github/workflows/build.yml`) runs the same task on push to `main`/`master` or manual dispatch, and uploads the APK as the `Savion-junat-APK` artifact.
- There are no tests and no lint configuration. Per the README, the app has not been verified on a physical device or against a live API response.

## Architecture

Four classes in `app/src/main/java/fi/savionjunat/`:

- **`TrainData`**: fetches and parses the API. There are two queries: `URL_STRING` (departures at SAV) and `HKI_URL` (`live-trains/station/HKI/KE`, which returns only commuter trains on that stretch). `fetch(url)` uses `HttpURLConnection` (3 s connect / 4 s read timeout, `Digitraffic-User` header, 8 MB cap). `parse(json, now)` turns the SAV JSON into a `Board` with `south` (Helsinki) and `north` (Kerava) lists; `parseHelsinki(json, now)` groups HKI departures by `HKI_LINES` (K, R, Z). Both are pure, sorted by display time, and share `departure()` for the row filtering below. They can be run on the JVM with an `org.json` jar on the classpath.
  - Direction is decided by which of `HKI` or `KE` appears first among the stops *after* SAV. If neither appears, it falls back to the commercial track (`4` = south, `3` = north).
  - `departure()` skips rows that already have an `actualTime`, non-commercial stops (unless cancelled), and trains without a `commuterLineID`. A train with `unknownDelay` stays listed for up to 30 min after its scheduled time.
- **`TrainWidget`** (`AppWidgetProvider`): all refresh and render logic.
  - Refresh triggers: the custom `REFRESH` broadcast (widget tap, `MainActivity.onResume`, exact-alarm permission change), the custom `ALARM` broadcast, and the system `onUpdate` (`updatePeriodMillis` is 30 min as a backstop).
  - Work runs on a single-thread executor under `goAsync()`. Each refresh reschedules the next `ALARM`: 2 min if exact alarms are allowed and the screen is on, otherwise 15 min. It never uses wakeup alarms (`ELAPSED_REALTIME`, not `_WAKEUP`).
  - Each query's last successful JSON is cached separately in SharedPreferences (`cache`: `json`/`last` for Savio, `json_hki`/`last_hki` for Helsinki). On fetch failure, the cached JSON is re-parsed against the current time if it is under 30 min old and shown as stale (orange). The header's update time reflects the Savio query only.
  - `fill()` maps each `Departure` to the status text and colour: cancelled, stale, unknown delay, schedule-only (no `liveEstimateTime`), late, early, or on time, plus the track (`R<n>`). Status strings are deliberately short (`+12 min`, `−2 min`, `Myöh., ei arviota`) because they share a line with the departure time.
- **`MainActivity`**: a programmatic UI with no layout XML. It has buttons to pin the widget and to request the `SCHEDULE_EXACT_ALARM` permission, and it triggers a refresh on resume.
- **`AlarmPermissionReceiver`**: re-triggers a refresh when the exact-alarm permission state changes, so the alarm cadence updates.

## Widget layout

`res/layout/train_widget.xml` has, from top to bottom:

1. A header row ("Saviolta", update time, ↻).
2. Two columns of Savio departures: Keravalle (`north*`) on the left, Helsinkiin (`south*`) on the right. Each departure is one row: the time with line letter (`*_time`) and the status (`*_status`).
3. A "Helsingistä Keravalle" section: a full-width heading styled like "Saviolta", then two columns split by the same vertical divider, with one row per line (K, R, Z). Each row has a fixed line letter and two departures (`hki_k1_time`, `hki_k1_status`, `hki_k2_*`, …); the line letter is not repeated in the time text (`fill(..., showLine=false)`).

Statuses ellipsize if they don't fit.

- The view IDs are referenced by the `NORTH`/`SOUTH`/`HKI` slot arrays in `TrainWidget`, so update both together. Column and row order is set by the layout and by `HKI_LINES`.
- `res/xml/train_widget.xml` sets the default size to 4×2 cells and the minimum height to 170 dp. The content is about 180 dp tall, which fits two rows on the user's Pixel (about 204 dp), so check vertical space before adding rows or enlarging text.
- A widget already on the home screen keeps its old size after an app update. The user has to resize it, or remove it and add it again.

## Code style

The existing Java is deliberately compact: many statements per line and wildcard imports. Match the surrounding style when editing rather than reformatting whole files.
