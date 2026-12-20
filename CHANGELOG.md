# Changelog

All notable changes to **Battery Panda** will be documented in this file.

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
