# Battery Panda

A free, open-source Android battery monitoring app built with Kotlin and Jetpack Compose (`com.batterypanda.app`).

[![Android CI](https://github.com/hetanshhx/Battery-Panda/actions/workflows/ci.yml/badge.svg)](https://github.com/hetanshhx/Battery-Panda/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/hetanshhx/Battery-Panda)](https://github.com/hetanshhx/Battery-Panda/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Min SDK](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-green.svg)

## Download & Install

1. Open the [Latest Release](https://github.com/hetanshhx/Battery-Panda/releases/latest) page on your phone.
2. Download `batterypanda-v*.apk` (and optionally verify it against the `.sha256` checksum).
3. Open the downloaded `.apk` and allow installation from your browser/file manager if prompted.

> **Automatic Updates:** You can track and install updates directly from GitHub Releases using [Obtainium](https://obtainium.imranr.dev/) by adding `https://github.com/hetanshhx/Battery-Panda`.

## Features

- Continuous battery health, temperature, current, and drain monitoring via a foreground service (`BatteryMonitorService`)
- Per-app usage insights and local battery history tracking
- Light, Dark, and System theme modes with 12 dynamic color profiles & matching adaptive launcher icons
- Optional auto-start on device boot (`BootReceiver`)
- 100% offline, no ads, no analytics, no internet permission required

## Permissions

Battery Panda does **not** request `INTERNET` permission—all battery data stays on your device.

| Permission | Purpose |
| --- | --- |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep continuous battery monitoring active |
| `POST_NOTIFICATIONS` | Show the persistent monitoring notification (Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring automatically after device reboot |
| `PACKAGE_USAGE_STATS` | Read per-app battery/screen usage statistics (optional, user-granted in Settings) |
| `QUERY_ALL_PACKAGES` | Resolve app names and icons for per-app usage breakdown |

## Building Locally

### Requirements

- Android 8.0+ (`minSdk = 26`, `targetSdk = 36`)
- JDK 17
- Android SDK

### Debug APK

```powershell
.\gradlew.bat assembleDebug
```

### Unit Tests & Lint

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
```

### Signed Release APK

1. Copy `keystore.properties.example` to `keystore.properties` and fill in your release keystore credentials (or set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` environment variables).
2. Run:
   ```powershell
   .\gradlew.bat assembleRelease
   ```
   The output APK is generated under `app/build/outputs/apk/release/`.

## Project Structure

- `app/` — Android application module (`com.batterypanda.app`)
- `gradle/` — Gradle wrapper and version catalog (`libs.versions.toml`)
- `.github/` — CI/CD workflows (`ci.yml`, `release.yml`) and issue/PR templates
- `CHANGELOG.md` — Release history
- `CONTRIBUTING.md` — Contribution guidelines
- `LICENSE` — MIT License
