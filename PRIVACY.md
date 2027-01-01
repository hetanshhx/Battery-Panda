# Privacy Policy

**Battery Panda** (`com.batterypanda.app`) is built to work **completely offline** without collecting or sharing your personal data.

## 1. Zero Internet Access
Battery Panda does **not** request the `INTERNET` permission. It cannot connect to external servers, send telemetry, load ads, or run third-party analytics.

## 2. Data Stored Locally on Your Device
All monitoring data stays inside the app's private storage on your phone:
- **Battery samples** (`battery_samples.tsv`): timestamp, battery level, temperature, voltage, draw (`mA`), charging state, charge counter (`mAh`), and screen-on state.
- **Calculated estimates & preferences**: session capacity estimates, cycle tracking totals, 7-day cached app usage summaries, and your Settings choices.

You can delete logged battery samples anytime from **Settings → Data // Storage → Clear**, or remove all app data by uninstalling Battery Panda.

## 3. Permissions Used
| Permission | Purpose |
| --- | --- |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep Live Monitoring active in the background |
| `POST_NOTIFICATIONS` | Display Live Monitoring status, Charge Level Alarms, and Thermal Warnings |
| `RECEIVE_BOOT_COMPLETED` | Resume Live Monitoring after device reboot when **Start on Boot** is enabled |
| `PACKAGE_USAGE_STATS` | Optional, user-granted permission for the 7-day per-app **Usage** breakdown |
| `QUERY_ALL_PACKAGES` | Resolve installed app names and icons for the local **Usage** tab |

## 4. Third-Party Services
None. Opening external links (such as **Check for Updates**, **Source Code**, or **Report an Issue** on GitHub) launches your device's browser only when you tap them.

## 5. Contact
If you have questions about this Privacy Policy, open an issue on GitHub:
https://github.com/hetanshhx/Battery-Panda/issues
