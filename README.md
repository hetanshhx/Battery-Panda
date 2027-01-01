<div align="center">

<img src=".github/assets/battery-panda-icon.svg" width="96" alt="Battery Panda icon" />

# Battery Panda

**An offline battery monitoring app for Android.**

[![Android CI](https://github.com/hetanshhx/Battery-Panda/actions/workflows/ci.yml/badge.svg)](https://github.com/hetanshhx/Battery-Panda/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/hetanshhx/Battery-Panda)](https://github.com/hetanshhx/Battery-Panda/releases/latest)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
![Min SDK](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-green.svg)
![Offline](https://img.shields.io/badge/Network-Offline%20Only-lightgrey.svg)

</div>

---

## Overview

Battery Panda (`com.batterypanda.app`) monitors battery health, live draw, wattage, temperature, charge cycles, per-app usage, and hardware specs—completely offline with **zero internet permission**, **no ads**, and **no analytics**.

## Features

- **Battery Overview:** Live battery percentage, **Time to Full / Time Left** (using a 24-hour circadian and screen-on/off model), charging/discharging **Rate** (`%/hr`), smoothed **Draw** (`mA`) and wattage (`W`), **Battery Health**, temperature, combined hardware + app-tracked cycles, auto-cycling **Real-Time Recommendations**, and a **Session Telemetry Log** graph.
- **Usage (7-Day History):** Daily screen-on time, wake-ups, Wi-Fi/Mobile data usage, per-app estimated battery percentage with **Battery Options & Tips**, and an expandable **Daily Timeline** (`All / Charging / Discharging`).
- **Device Specifications:** Model, Android version, security patch, Processor, Graphics (GPU), Display, Battery, Internal Storage, and Memory (RAM) read from Android system APIs and translated via a bundled offline device and SoC catalog.
- **Home-Screen Widgets:** Customizable **Compact**, **Overview**, and **Daily Usage** widgets with theme/colour options, dot-matrix indicator, and trend graphs.
- **Live Monitoring & Alerts:** Persistent expandable notification with `● LIVE` status, **Charge Level Alarm** (`80%–100%`), **Thermal Warning**, custom Design Capacity override, and **Dual-Cell Battery (2x)** mode.
- **Themes & Icons:** Light, Dark, and System theme modes with 12 colour profiles and matching adaptive launcher icons.

## Download & Install

1. Open the [Latest Release](https://github.com/hetanshhx/Battery-Panda/releases/latest) page on your phone.
2. Download `batterypanda-v*.apk` from **Assets** (and optionally verify it against the `.sha256` checksum).
3. Open the `.apk` and allow installation from your browser or file manager if prompted.

> **Updates:** Battery Panda never connects to the internet on its own. Check manually via **Settings → Check for Updates** or track releases with [Obtainium](https://obtainium.imranr.dev/) (`https://github.com/hetanshhx/Battery-Panda`).

## Privacy & Permissions

Battery Panda does **not** request `INTERNET` permission—all battery data stays locally on your device. See [PRIVACY.md](PRIVACY.md) for full details.

| Permission | Purpose |
| --- | --- |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep **Live Monitoring** active in the background |
| `POST_NOTIFICATIONS` | Show live monitoring status, charge level alarms, and thermal warnings |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring automatically after device reboot |
| `PACKAGE_USAGE_STATS` | Read per-app battery/screen usage statistics (optional, user-granted in Settings) |
| `QUERY_ALL_PACKAGES` | Resolve app names and icons for the per-app **Usage** breakdown |

## Building Locally

### Requirements

- Android 8.0+ (`minSdk = 26`, `targetSdk = 36`)
- JDK 17
- Android SDK

### Commands

```powershell
# Debug APK (com.batterypanda.app)
.\gradlew.bat assembleDebug

# Side-by-side developer APK with local diagnostics (com.batterypanda.app.dev)
.\gradlew.bat assembleDev

# Unit tests & Lint
.\gradlew.bat testDebugUnitTest lintDebug
```

### Signed Release APK

1. Copy `keystore.properties.example` to `keystore.properties` and fill in your keystore credentials (or set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`).
2. Run `.\gradlew.bat assembleRelease` (output under `app/build/outputs/apk/release/`).

## Project Structure

- `app/` — Android application module (`com.batterypanda.app`)
- `app/src/main/assets/` — Bundled offline device model and SoC translation catalogs
- `gradle/` — Gradle wrapper and version catalog (`libs.versions.toml`)
- `.github/` — CI/CD workflows (`ci.yml`, `release.yml`) and issue/PR templates
- `CHANGELOG.md` — Release history
- `CONTRIBUTING.md` — Contribution guidelines
- `PRIVACY.md` — Privacy Policy

## License

Battery Panda is free and open-source software licensed under **GPL-3.0** — see [LICENSE](LICENSE) for details.
