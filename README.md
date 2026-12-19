# Battery Panda

Android battery monitoring app built with Kotlin and Jetpack Compose (`com.batterypanda.app`).

## Features

- Continuous battery health, temperature, current, and drain monitoring via foreground service (`BatteryMonitorService`)
- Per-app usage insights and battery history tracking
- Light, Dark, and System theme modes with 12 dynamic color profiles & matching launcher icons
- Auto-start on device boot (`BootReceiver`)

## Requirements

- Android 8.0+ (`minSdk = 26`, `targetSdk = 36`)
- JDK 17
- Android SDK

## Building Locally

### Debug APK
```powershell
.\gradlew.bat assembleDebug
```

### Unit Tests & Lint
```powershell
.\gradlew.bat testDebugUnitTest lintDebug
```

### Release APK
1. Copy `keystore.properties.example` to `keystore.properties` and fill in your release keystore credentials (or set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` environment variables).
2. Run:
```powershell
.\gradlew.bat assembleRelease
```
The output APK is generated under `app/build/outputs/apk/release/`.

## Project Structure

- `app/` — Android application module (`com.batterypanda.app`)
- `gradle/` — Gradle wrapper and version catalog (`libs.versions.toml`)
- `.github/workflows/` — CI and GitHub Release automation
- `CHANGELOG.md` — Release history
