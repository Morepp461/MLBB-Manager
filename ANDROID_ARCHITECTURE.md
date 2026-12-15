# Android Architecture

## 1. Overview

Arsitektur:
- Android native UI layer
- Rust domain/simulation core
- SQLite persistence
- Asset package storage
- Localization resources
- Background job orchestration

## 2. Android target

- Minimum Android 10 (API 29).
- Landscape-only orientation.
- Responsive layout untuk ukuran layar dan density berbeda.
- Target perangkat low/mid/high.
- Offline after installation; tidak ada runtime dependency pada server.

## 3. Rust core

Rust menangani:
- domain rules,
- career state transitions,
- world simulation,
- match engine,
- AI decisions,
- validation,
- deterministic random seed,
- save serialization/migrations.

Android menangani:
- UI,
- lifecycle,
- navigation,
- file picker,
- notification lokal,
- accessibility,
- app packaging.

## 4. FFI boundary

Gunakan UniFFI atau JNI wrapper tipis. Kontrak FFI memakai DTO versioned dan hasil bertipe. Jangan expose SQLite connection mentah ke UI. Operasi domain melalui command API.

## 5. Threading

- Main thread: UI saja.
- Simulation worker: Rust background thread.
- DB writer: serialized transaction queue.
- Long jobs: progress/cancellation token.
- UI menerima immutable result snapshot.

## 6. Performance profiles

- Low: batasi parallelism, gunakan batch simulation, kurangi detail visual map.
- Medium: default simulation concurrency.
- High: parallel processing untuk organisasi/fixtures independen dengan determinism.
Semua profil harus mempertahankan hasil logis yang sama untuk seed dan input identik.

## 7. Offline constraints

Tidak ada login, telemetry wajib, remote API, cloud sync, atau server dependency. Optional crash report hanya jika kelak disetujui secara eksplisit dan tidak mengirim data pribadi/save tanpa consent. MVP tidak memerlukan koneksi internet setelah APK dan asset/database terpasang.

## 8. Security

- Android sandbox.
- Encrypt sensitive local data if any; ordinary game state does not necessarily require encryption.
- Validate imported files and prevent path traversal.
- Use app-private storage by default.
- User export uses Android Storage Access Framework.
- No hidden network access.

## 9. App lifecycle

Handle process death, backgrounding, low memory, rotation lock, interrupted save, and interrupted import. Persist transaction checkpoints before returning to UI.
