# Stage 8 — Release and QA execution record

This file tracks evidence for the final project stage. A checklist item is not complete merely because a workflow or test has been authored; it becomes complete only after the relevant run/device evidence exists.

## Automated release candidate pipeline

- Workflow: `.github/workflows/stage8-release-qa.yml`
- Release version: `1.0.0`
- Android minimum: API 29 (Android 10); target/compile SDK: 35.
- Rust native ABIs: arm64-v8a, armeabi-v7a, x86_64.
- Automated gates: Rust fmt/tests/Clippy, Android debug and release builds, JVM/Robolectric suites, instrumentation source compilation, emulator instrumentation smoke, APK manifest permission audit, ABI packaging, APK signature verification, offline install and launch.
- The release candidate workflow signs with the persistent keystore only when all four secrets are present: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
- If those secrets are absent, CI generates an ephemeral QA-only key. That APK is installable for testing but MUST NOT be treated as a distributable update because the key is intentionally not retained.

## Acceptance matrix

| Requirement | Evidence / status |
|---|---|
| Release variant configured and versioned | Implemented; CI result pending |
| Rust formatting, tests and warnings-as-errors lint | Included in Stage 8 workflow; CI result pending |
| Android debug/release build and JVM tests | Included in Stage 8 workflow; CI result pending |
| Android instrumentation smoke test | Added `Stage8OfflineSmokeTest`; emulator result pending |
| Release APK signed and signature verified | Workflow supports persistent signing secrets; otherwise QA-only ephemeral signing; CI result pending |
| No INTERNET permission in packaged release APK | Explicit packaged-manifest gate added; CI result pending |
| Native libraries for all three declared ABIs | Explicit release artifact check added; CI result pending |
| Offline install and launch with Wi-Fi/mobile data disabled | Emulator gate added; CI result pending |
| Physical-device install, touch/layout and upgrade QA | NOT VERIFIED; requires a real Android device and operator evidence |
| Indonesian/English UI localization | Code-level mapping now covers the Stage 8 screens, navigation, common dynamic labels and operation feedback; automated bilingual unit tests cover representative prefixes and values. Full visual/terminology review on-device remains NOT VERIFIED. |
| Low/mid/high device performance and memory profile | NOT VERIFIED; requires representative physical devices and measurements |
| 60-season world/finance integration smoke | Added a deterministic regression that runs one real world tick in each of 60 seasons, checks 60 completed ticks, 59 season advances, final archive, ledger/integrity and post-archive rejection; CI result pending. This is not a full daily calendar/fixture simulation for all 30 years, which remains broader balance QA. |
| Save migration, restore and recovery regression | Stage 7 migration/save suites passed; Stage 8 rerun pending |
| Third-party data and asset redistribution review | NOT VERIFIED; factual dataset provenance does not itself establish redistribution permission |
| Final persistent release signing key | NOT CONFIGURED unless the four keystore secrets are supplied by the repository owner |

## Current automation notes

- Release QA is triggered by the pull request (or manual dispatch) only; the redundant branch-push trigger was removed to avoid running the same 90-minute release pipeline twice for one PR update.
- A successful CI run is necessary but not sufficient for publication. Emulator-only evidence does not replace physical-device, signing-key ownership, performance, and legal review gates.

## Physical-device test record

Record device model, Android version, APK SHA-256, install/upgrade result, offline state, test date, observed issues and screenshots/log references here after actual device QA. Do not infer device QA from emulator or CI results.

## Release decision

Stage 8 remains **IN PROGRESS** until every applicable acceptance item above has evidence, all P0/P1 blockers are closed, the persistent release signing path is verified, and the physical-device/offline acceptance is recorded. No claim of final release readiness is made by this document.
