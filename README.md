# 🖊️ Galaxy S Pen Tracker

[![CI](https://github.com/vamsi2577/galaxy-spen-tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/vamsi2577/galaxy-spen-tracker/actions/workflows/ci.yml)
[![CodeQL](https://github.com/vamsi2577/galaxy-spen-tracker/actions/workflows/codeql.yml/badge.svg)](https://github.com/vamsi2577/galaxy-spen-tracker/actions/workflows/codeql.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%2012%2B-3DDC84.svg)](#)

An Android app that records the **precise location and time** every time the S Pen
is removed from a Samsung Galaxy device, keeps a **persistent notification** while
the pen is out, and **alerts you when you walk away** from where you left it.

Built because Samsung's built-in alert is motion-based, doesn't store *where* the
pen was left, and the Galaxy S25 Ultra's built-in S Pen has no Bluetooth — so
SmartThings Find can't locate it. This app fills that gap.

> ⚠️ **It protects against the _next_ loss.** It cannot find a pen that was already
> lost before the app was installed — there's no historical location to recover and
> the built-in S Pen has no radio of its own.

---

## Features

- **Precise location + timestamp** captured the moment the pen leaves the slot (GPS / fused location).
- **Persistent, non-dismissible notification** while the pen is out, showing where and when it was removed.
- **Distance alert** — a geofence around the removal point notifies you (sound + vibration) when you move away.
- **History log** of every removal with map, address, and outcome (returned / alerted / dismissed).
- **Map view** of the exact spot using **OpenStreetMap** (no API key, no Google account required).
- **Survives reboots and battery saver** via a foreground service + boot receiver.

## How detection works

The app uses multiple redundant signals so a single OS/firmware change can't silently break it:

1. **Samsung system setting `pen_magnetic_detected`** (primary) — read on startup and watched live via a `ContentObserver`. The most reliable signal.
2. **Samsung S Pen broadcasts** (`SPEN_REMOVED` / `SPEN_INSERT`) — secondary.
3. **`InputDeviceListener`** (AOSP) — fallback, works regardless of One UI version.

On startup the app reconciles with the real hardware state, so it correctly shows
"pen out" even if it was removed while the app wasn't running.

## Tech stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM, single-activity |
| DI | Hilt |
| Persistence | Room + DataStore |
| Location | FusedLocationProvider + Geofencing API |
| Maps | osmdroid (OpenStreetMap) — **no API key** |
| Min / Target SDK | 31 (Android 12) / 35 (Android 15) |

## Building

No API keys or secrets are required.

```bash
# 1. Clone
git clone https://github.com/vamsi2577/galaxy-spen-tracker.git
cd galaxy-spen-tracker

# 2. Point Gradle at your Android SDK (Android Studio does this automatically).
#    Create local.properties (it is git-ignored) with:
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# 3. Build a debug APK
./gradlew assembleDebug      # Windows: gradlew.bat assembleDebug

# 4. Install onto a connected device
./gradlew installDebug
```

Or just open the project folder in **Android Studio** and press **Run**.

> Requires **JDK 17** and **Android Gradle Plugin 8.7.2** (Android Studio Ladybug or newer).

## Permissions

| Permission | Why |
|------------|-----|
| `ACCESS_FINE_LOCATION` | Precise GPS at the moment of removal |
| `ACCESS_BACKGROUND_LOCATION` | Geofence works while the app is closed (grant **"Allow all the time"**) |
| `POST_NOTIFICATIONS` | Persistent + alert notifications |
| `FOREGROUND_SERVICE` / `..._LOCATION` | Keep the monitor alive |
| `RECEIVE_BOOT_COMPLETED` | Restore monitoring after reboot |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Reliable alerts under battery saver |

For best reliability, grant background location as **"Allow all the time"** and add
the app to the battery-optimization allowlist (there's a one-tap button in Settings).

## Privacy

All data stays **on your device**. There is no backend, no analytics, and no
account. Location history lives only in the app's local database and is never
transmitted anywhere. Map tiles are fetched from the public OpenStreetMap servers.

## Compatibility

Designed and tested on the **Galaxy S25 Ultra (SM-S938x, One UI / Android 16)**.
Should work on other Samsung S Pen devices, though the exact system-setting keys
and broadcasts can vary by One UI version.

## Contributing

Issues and pull requests are welcome. CI runs a debug build, lint, and CodeQL on
every PR. Please don't commit `local.properties`, keystores, or any secrets.

## License

[MIT](LICENSE)
