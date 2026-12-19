# Contributing to Battery Panda

Thank you for your interest in contributing to **Battery Panda**!

## Getting Started

1. Fork the repository and clone your fork.
2. Open the project in Android Studio (JDK 17, Android SDK 36) or use the Gradle wrapper from the command line.
3. Run tests and lint before making changes:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
```

On macOS / Linux:

```bash
./gradlew testDebugUnitTest lintDebug
```

## Making Changes

- Create a feature or fix branch from `master`.
- Keep changes focused and follow Kotlin official code style (`kotlin.code.style=official` in `gradle.properties`).
- Add or update unit tests for any behavior changes.
- Verify `testDebugUnitTest`, `lintDebug`, and `assembleDebug` pass locally.
- Do not commit `keystore.properties`, `local.properties`, or any `.jks` / `.keystore` / `.apk` files.

## Pull Requests

- Fill out the pull request template with a clear summary and testing notes.
- Ensure the GitHub Actions **Android CI** workflow passes on your PR.
