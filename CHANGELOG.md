# Changelog

All notable changes to **Battery Panda** will be documented in this file.

## [2.0.7] - 2027-01-02

### Changed
- Dispatched Live Monitoring broadcast ticks and widget updates off the main thread for smoother performance
- Cached past-day usage stats and added a 60s refresh cooldown to reduce redundant background queries
- Removed unreliable Android hardware cycle reporting and standardized on app-tracked **Battery Cycles**
- Improved tab-switching fluidity and UI polish across Overview and Settings

### Fixed
- Fixed a `ForegroundServiceDidNotStartInTimeException` crash when changing the **Sampling Interval** repeatedly

## [2.0.6] - 2027-01-01

### Changed
- Switched project license to **GPL-3.0** and added a Privacy Policy (`PRIVACY.md`)
- Updated the bundled offline device catalog (`device_models.tsv`) with 34 new 2025–2026 Android models
- Redesigned Settings **Data // Storage** and **About // Project** sections with log storage details, a Clear confirmation dialog, and organized project links
- Replaced resizable widgets with fixed preset sizes (`2×1`, `2×2`, `4×2` for both **Overview** and **Usage**) and added an app-wise top-apps usage chart on **Usage** widgets

### Fixed
- Fixed **Real-Time Recommendations** getting stuck mid-transition when switching tabs during auto-cycle

## [2.0.5] - 2026-12-30

### Changed
- Improved **Time Left** accuracy using your 24-hour usage pattern and screen-on/off activity
- Improved charging/discharging **Rate** and smoothed live **Draw** readings
- Upgraded the **Live Monitoring** notification with an expandable view (`● LIVE` indicator, auto-repost if dismissed) and a direct **Start** button when monitoring stops
- Standardized UI terminology and formatting across the app and widgets

## [2.0.4] - 2026-12-26

### Changed
- Auto-starts **Live Monitoring** on app launch when the toggle is enabled and improved startup sample loading speed
- Updated the **Live Monitoring** notification to show **Charging/Discharging**, **Time to Full / Time Left**, and live **Draw** (`mA`)
- Enforced consistent Celsius/Fahrenheit unit display across the entire app, Settings, and notifications
- Refined the app icon and updated **Device** tab icons

### Fixed
- Added a **"Live Monitoring Stopped — Tap to resume"** notification fallback whenever Live Monitoring stops unexpectedly

## [2.0.3] - 2026-12-25

### Changed
- Improved **Time to Full** and **Time Left** accuracy using Android's fuel-gauge estimate, CV taper modeling, and 72-hour usage pattern blending
- Smoothed live **Draw** and wattage readings using `CURRENT_AVERAGE` where available
- Optimized background sample storage for faster, lighter disk flushes
- Refreshed the bundled offline device catalog (`24,455` Android 8+ models) and shortened GPU names
- UI polish across Settings (Custom Design Capacity confirmation) and Battery Health accuracy notes

### Fixed
- Fixed a background boot-start crash (`ForegroundServiceStartNotAllowedException`) and added a **"Live Monitoring Stopped — Tap to resume"** notification fallback

## [2.0.2] - 2026-12-23

### Changed
- General UI and navigation refinements across Overview, Device, and Settings
- Focused battery detail popups on their top recommendations while expanding the **Real-Time Recommendations** pool
- Background performance and session tracking improvements

### Fixed
- Fixed auto-cycling and transition jitters in **Real-Time Recommendations** and the hidden Easter egg
- Fixed heading text truncation on longer recommendation cards

## [2.0.1] - 2026-12-22

### Added
- Bundled offline device model and processor (SoC) catalogs for user-friendly hardware names across thousands of Android devices
- Added **Accuracy Notes** to the **Device** tab and battery detail popups

### Changed
- Improved **Usage** tab consistency and **Battery Health** session accuracy
- Reduced background disk writes and screen-off notification updates for lower battery overhead
- Improved **Internal Storage** capacity reporting

### Fixed
- Bug fixes for theme colour persistence and monitoring toggle state synchronization

## [2.0.0] - 2026-12-21

### Major Updates
- **New Device Tab:** Dedicated hardware and software specifications view covering model, OS/security patch, Processor, Graphics (GPU), Display, Battery, Internal Storage, and Memory (RAM)
- **Home-Screen Widgets:** Customizable Nothing-style **Compact**, **Overview**, and **Daily Usage** widgets with live telemetry, dot-matrix indicator, and trend graphs
- **Dual-Cell Battery Support:** Added **Dual-Cell Battery (2x)** mode for fast-charging devices with automatic scaling and setup guidance

### Added
- Combined hardware and app-tracked **Battery Cycles** calculation for accurate partial-cycle tracking
- Default **Charge Level Alarm** (90%) and **Thermal Warning** enabled on first launch

### Changed
- Redesigned bottom navigation into a fixed 4-tab dock (**Overview**, **Usage**, **Device**, **Settings**)
- Revamped **Real-Time Recommendations** into an auto-cycling, swipeable card view
- Background efficiency improvements, automatic service recovery, and UI polish

### Fixed
- Fixed RAM capacity detection and launcher icon accent mismatches
