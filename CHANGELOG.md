# Changelog

All notable changes to **Battery Panda** will be documented in this file.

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
