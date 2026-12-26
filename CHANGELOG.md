# Changelog

All notable changes to **Battery Panda** will be documented in this file.

## [2.0.4] - 2026-12-26

### Changed
- Auto-starts **Live Monitoring** on app launch when the toggle is enabled and improved startup sample loading speed
- Updated the **Live Monitoring** notification to show **Charging/Discharging**, **ETA**, and live **Rate**
- Enforced consistent Celsius/Fahrenheit unit display across the entire app, Settings, and notifications
- Refined the app icon (thunder-bolt eye with balanced proportions) and updated **Device** tab icons

### Fixed
- Added a **"Live Monitoring Stopped — Tap to resume"** notification fallback whenever background monitoring stops unexpectedly

## [2.0.3] - 2026-12-25

### Changed
- Improved charging and discharging ETA accuracy using Android's fuel-gauge estimate, CV taper modeling, and 72-hour usage pattern blending
- Smoothed live current and wattage readings using `CURRENT_AVERAGE` where available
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

## [1.2.3] - 2026-12-20

### Added
- Added a hidden Easter egg
- Expanded **Real-Time Recommendations** pool with automatic rotation

### Changed
- UI refinements across Overview and Settings

## [1.2.2] - 2026-12-20

### Added
- **Charge Level Alarm** and **Thermal Warning** notifications in Settings
- Revamped Overview battery display and separate **Telemetry Calculation** and **About** dialogs

### Changed
- General UI improvements and lighter animations for better performance

### Fixed
- UI fixes for Usage empty-day states and toggle pill alignment

## [1.2.1] - 2026-12-20

### Added
- Interactive **Daily Overview** battery timeline on the Usage tab with **All / Charging / Discharging** filters
- Upgraded **Session Telemetry Log** graph with scale, timestamps, and color-coded segments
- Expanded **Real-Time Recommendations** variety and increased sample history retention

### Fixed
- Fixed real-time charging/discharging rate and ETA updates, plus UI alignment fixes

## [1.2.0] - 2026-12-19

### Major Updates
- **7-Day Daily Usage Breakdown:** Per-app battery percentage estimates, wake-ups, data usage, and per-app **Battery Options & Tips**
- **Interactive Telemetry Cards:** Clickable battery metric tiles with detailed breakdowns and preservation tips
- **12 Colour Profiles:** Expanded theme and matching launcher icon options

### Changed
- Improved terminology and layout consistency across the app

### Fixed
- Improved app restart reliability when switching colour profiles

## [1.1.0] - 2026-12-19

### Added
- Manual **Check for Updates** option in Settings while keeping the app 100% offline

### Fixed
- Fixed app restart behavior when applying a new colour profile and launcher icon

## [1.0.0] - 2026-12-19

### Added
- Initial release of Battery Panda (`com.batterypanda.app`)
- Continuous foreground battery health, temperature, current, and drain monitoring
