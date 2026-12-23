# Battery Panda

A free, open-source, 100% offline Android battery monitoring app built with Kotlin and Jetpack Compose (`com.batterypanda.app`).

[![Android CI](https://github.com/hetanshhx/Battery-Panda/actions/workflows/ci.yml/badge.svg)](https://github.com/hetanshhx/Battery-Panda/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/hetanshhx/Battery-Panda)](https://github.com/hetanshhx/Battery-Panda/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Min SDK](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-green.svg)

## Download & Install

1. Open the [Latest Release](https://github.com/hetanshhx/Battery-Panda/releases/latest) page on your phone.
2. Download `batterypanda-v*.apk` (and optionally verify it against the `.sha256` checksum).
3. Open the downloaded `.apk` and allow installation from your browser/file manager if prompted.

> **Manual & Tracked Updates:** Battery Panda never connects to the internet on its own. You can check for updates manually via **Settings → Check for Updates** (opens GitHub Releases in your browser) or track releases with [Obtainium](https://obtainium.imranr.dev/) using `https://github.com/hetanshhx/Battery-Panda`.

## Features

- **Overview:** Live battery level, charging/discharging current and wattage, voltage, temperature, battery health %, combined hardware + app-tracked battery cycles, auto-cycling **Real-Time Recommendations**, and a **Session Telemetry Log** graph.
- **Usage (7-Day History):** Daily screen-on time, wake-ups, Wi-Fi/Mobile data usage, per-app estimated battery percentage with **Battery Options & Tips**, and an expandable interactive **Daily Timeline** (`All / Charging / Discharging`).
- **Device:** Hardware and software specifications (device model, Android version, security patch, Processor, Graphics/GPU, Display, Battery, Internal Storage, and Memory RAM) read from Android system APIs and translated via a bundled offline device and SoC catalog.
- **Home-Screen Widgets:** Customizable **Compact**, **Overview**, and **Daily Usage** widgets with theme/colour profile options, dot-matrix battery indicator, and trend graphs.
- **Alerts & Battery Modes:** Configurable **Charge Level Alarm** (`80%–100%`), **Thermal Warning**, custom Design Capacity override, and **Dual-Cell Battery (2x)** mode for fast-charging devices.
- **Theming & Privacy:** Light, Dark, and System theme modes with 12 colour profiles and matching adaptive launcher icons—100% offline, no ads, no analytics, and zero internet permission.

## Permissions

Battery Panda does **not** request `INTERNET` permission—all battery data stays on your device.

| Permission | Purpose |
| --- | --- |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep continuous battery monitoring active |
| `POST_NOTIFICATIONS` | Show live monitoring status, charge limit alarms, and thermal warnings |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring automatically after device reboot |
| `PACKAGE_USAGE_STATS` | Read per-app battery/screen usage statistics (optional, user-granted in Settings) |
| `QUERY_ALL_PACKAGES` | Resolve app names and icons for per-app usage breakdown |

## Building Locally

### Requirements

- Android 8.0+ (`minSdk = 26`, `targetSdk = 36`)
- JDK 17
- Android SDK

### Debug & Dev APKs

```powershell
# Standard debug build (com.batterypanda.app)
.\gradlew.bat assembleDebug

# Side-by-side developer build with local diagnostics (com.batterypanda.app.dev)
.\gradlew.bat assembleDev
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
- `app/src/main/assets/` — Bundled offline device model and SoC translation catalogs
- `gradle/` — Gradle wrapper and version catalog (`libs.versions.toml`)
- `.github/` — CI/CD workflows (`ci.yml`, `release.yml`) and issue/PR templates
- `CHANGELOG.md` — Release history
- `CONTRIBUTING.md` — Contribution guidelines
- `LICENSE` — MIT License
