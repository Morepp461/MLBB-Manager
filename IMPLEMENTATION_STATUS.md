# Implementation Status

Baseline: documentation v1.0  
Active implementation branch: `feat/android-rust-foundation`

## Stage 1 scope

Stage 1 delivers only the application/toolchain foundation. Game systems represented by placeholder navigation remain explicitly unimplemented and are scheduled in later stages.

## Delivered foundation components

- Android native project using Kotlin and Jetpack Compose.
- Android 10+ minimum SDK, landscape-only launcher activity, and offline/no-cloud-backup manifest policy.
- Responsive dashboard shell with explicit placeholder labeling for future modules.
- Career creation entry form and local SQLite career metadata persistence.
- Transactional SQLite insert and input validation for the foundation career record.
- Centralized local-only diagnostic logging and UI-level failure handling.
- Rust library crate with a thin JNI bridge and deterministic seeded smoke-test function.
- Native libraries built for arm64-v8a, armeabi-v7a, and x86_64.
- CI checks Rust formatting, tests and clippy; builds Android; runs emulator instrumentation smoke tests; publishes debug APK artifact.
- Instrumentation coverage for SQLite persistence across store recreation and Rust JNI loading/call determinism.

## Explicitly outside Stage 1

- Full world database and licensed initial data package.
- Full career rules, competition calendar, roster/contract systems.
- Full MLBB match simulation, draft AI, match timeline/map.
- Save ZIP export/import, full schema migrations, checksums, recovery UI.
- Database Editor applications.
- Full localization, accessibility, and device performance validation.

## Engineering rule

Do not represent placeholder screens or sample values as live game simulation. Implement domain behavior behind tested Rust services before exposing it in the UI.
