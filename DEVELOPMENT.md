# Developer Setup — MLBB Manager

## Required toolchain

- JDK 17.
- Gradle 8.11.1.
- Android SDK Platform 35 and Android Build Tools compatible with Android Gradle Plugin 8.9.1.
- Android NDK 27.2.12479018.
- Rust stable toolchain.
- Rust targets: `aarch64-linux-android`, `armv7-linux-androideabi`, and `x86_64-linux-android`.
- `cargo-ndk`.

## Build Rust Android libraries

Run from the repository root:

```bash
cd rust-core
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../app/src/main/jniLibs build --release
cd ..
```

## Build and test the Android application

With Gradle 8.11.1 available:

```bash
gradle assembleDebug testDebugUnitTest
gradle compileDebugAndroidTestSources
```

The debug APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

JVM tests use Robolectric to validate local SQLite career persistence and input validation without requiring an emulator.

## Run device instrumentation tests

Connect an Android device or start an accelerated Android emulator with API 29 or later, then run:

```bash
gradle connectedDebugAndroidTest
```

Instrumentation smoke tests verify:
- launcher activity startup and forced landscape orientation;
- local career metadata persistence after closing and recreating the SQLite store;
- packaged Rust JNI library loading and deterministic native invocation.

The hosted Linux CI runner does not expose KVM hardware acceleration. Its software-emulated AVD did not remain responsive enough for ADB instrumentation. CI therefore compiles the instrumentation suite and separately verifies the APK's three native ABI libraries and exported JNI symbol. Run the instrumentation suite on a real device or accelerated emulator when performing device QA.

## Rust quality checks

```bash
cargo fmt --manifest-path rust-core/Cargo.toml --all -- --check
cargo test --manifest-path rust-core/Cargo.toml
cargo clippy --manifest-path rust-core/Cargo.toml --all-targets -- -D warnings
```

## Offline and data policy

- The application requests no network permission.
- Android automatic cloud backup is disabled for the application.
- Logs are local Android logcat diagnostics only.
- Do not add telemetry, remote APIs, sign-in, or cloud-save dependencies without an explicit product decision.
- The Stage 1 SQLite table is only a temporary career-metadata foundation. The versioned game schema and migrations are Stage 2 work.
