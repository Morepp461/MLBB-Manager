# Implementation Status

Baseline: documentation v1.0  
Active implementation branch: `feat/android-rust-foundation`

## Completed in foundation slice
- Android Gradle project with Kotlin and Jetpack Compose.
- Android 10+ minimum, landscape-only launcher activity.
- First dashboard shell and career creation form.
- Local SQLite career record persistence.
- Rust crate with deterministic match-outcome primitive and JNI entry point.
- CI workflow for Rust tests, Android build, and debug APK artifact.

## Not implemented yet
- Full world database and licensed initial data package.
- Complete career rules, competition calendar, roster/contract systems.
- Full MLBB match simulation, draft AI, and match timeline/map.
- Save ZIP export/import, checksums, migrations, and recovery UI.
- Database Editor applications.
- Full localization, accessibility, and device performance validation.

## Engineering rule
Do not represent placeholder screens or sample values as live game simulation. Implement domain behavior behind tested Rust services before exposing it in the UI.
