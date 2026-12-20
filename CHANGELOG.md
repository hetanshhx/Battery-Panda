# Changelog

All notable changes to **Battery Panda** will be documented in this file.

## [1.2.3] - 2026-12-20

### Added
- Added a hidden Easter egg
- Expanded **Real-Time Recommendations** pool and rotated tips automatically over time

### Changed
- Limited **Real-Time Recommendations** on the Stats page to 2 items at a time
- Made the Overview dot-matrix battery widget static with a bolder 4x6 dot grid

### Fixed
- Fixed truncated multi-line subtitles on Settings toggle switches while keeping single-line truncation on **Data // Storage & About** rows

## [1.2.2] - 2026-12-20

### Added
- **Charge Level Alarm** in Settings with **60% / 70% / 80% / 90% / 100%** presets and high-priority notifications when reached
- High-priority **Thermal Warning** notification when battery temperature reaches 42°C / 107.6°F
- Revamped Overview battery display with a Nothing OS–inspired animated 5x8 dot-matrix battery widget
- Separate **Telemetry Calculation** and open-source **About Battery Panda** dialogs in Settings (with MIT License, privacy details, Source Code, and Issue links)

### Changed
- Permanent **Red** (used/discharging) and **Green** (charged) colors on the usage timeline graph regardless of active color profile
- Standardized Settings section headers with `//` design language and clubbed alerts under **ALERTS // NOTIFICATIONS**
- Moved **Check for Updates** below **Telemetry Calculation** with clean single-line subtitles
- Reduced unnecessary dock and swatch animations for lighter UI performance

### Fixed
- Past days with no recorded logs in Usage now show `"No battery samples recorded for this day."` instead of `"Collecting samples..."`
- Fixed top-right **ON / OFF** toggle pill width to remain consistent in both states

## [1.2.1] - 2026-12-20

### Added
- Touch-interactive **Daily Overview** battery timeline dropdown on the Usage tab with **All / Charging / Discharging** filters and exact point inspection (time, level, state, current, voltage, temperature)
- Upgraded **Session Telemetry Log** graph on the Stats tab with `100% / 50% / 0%` scale, timestamps, start-to-end delta, and color-coded **Used** vs. **Charged** segments
- Expanded **Real-Time Recommendations** variety (including screen timeout, Battery Saver, and OLED dark mode checks)
- Increased local sample retention to `2500` samples for multi-day daily timelines

### Fixed
- Fixed real-time charging/discharging rate and ETA calculation to update immediately from live current instead of showing `Pending` / `Calculating...`
- Improved text alignment, single-line header layout, and dropdown arrow placement in **Session Telemetry Log** and **Daily Overview**

## [1.2.0] - 2026-12-19

### Added
- Clickable Stats cards with detailed telemetry dialogs and battery-preservation recommendations
- **Battery Recommendations** card with real-time suggestions (Always-On Display, brightness, temperature, charge level, and drain rate)
- Daily battery usage breakdown for the last 7 days with per-app estimated battery percentage and local 7-day caching
- Per-app **Battery Options & Tips** dialog with a direct shortcut to Android App Battery Settings
- 12 distinct color profiles (Crimson Red, Frost White, Tangerine, Solar Gold, Deep Cobalt, Sky Pulse, Neon Grape, Bubblegum, Mint Lime, Forest Pine, Ocean Teal, Sunset Coral)

### Changed
- Charging source strictly displays **AC**, **USB**, **WIRELESS**, **DOCK**, or **BATTERY** (removed protocol guessing)
- Simplified terminology across Stats and Usage (**Live Charge / Live Draw**, **Battery Cycles**, **Wake-ups**, **Data Downloaded / Uploaded**, **Background Activity**, **Screen Time Share**)
- Improved detail dialog row alignment and removed capacity redundancy between Battery Health and Battery Cycles

### Fixed
- Improved app restart reliability when switching colour profiles and launcher icons

## [1.1.0] - 2026-12-19

### Added
- Manual **Check for Updates** option in Settings (opens GitHub Releases in browser while keeping the app 100% offline with no `INTERNET` permission)
- Dynamic app version display in Settings and the About dialog

### Fixed
- Fixed app restart when applying a new colour profile and launcher icon (`RestartActivity` in isolated `:relaunch` process and task)

## [1.0.0] - 2026-12-19

### Added
- Initial release of Battery Panda (`com.batterypanda.app`)
- Continuous foreground battery health, temperature, current, and drain monitoring
- Per-app usage tracking and battery history storage
- Theme modes (System, Light, Dark) and 12 selectable color profiles with adaptive launcher icons
- Release signing configuration and GitHub Releases CI/CD workflow
