# MLBB Manager — Checkpoint Pengerjaan

Dokumen ini adalah register resmi penyelesaian delapan tahap sesuai aturan di `point.md`.

## Status keseluruhan

- Tahap selesai: **2/8**
- Tahap aktif: **Tahap 3 — Karier GM dan manajemen organisasi (SIAP DIMULAI)**
- Status proyek: **TAHAP 1–2 SELESAI**
- Aturan batch: satu tahap tepat satu batch; tidak ada sub-batch atau pemecahan tahap.

## Register checkpoint

| Tahap | Nama | Status | Checkpoint |
|---|---|---|---|
| 1 | Fondasi aplikasi dan toolchain | **SELESAI** | Checkpoint 2026-12-15 |
| 2 | Database game dan data dunia | **SELESAI** | Checkpoint 2026-12-15 |
| 3 | Karier GM dan manajemen organisasi | SIAP DIMULAI | Belum dimulai |
| 4 | Pemain, roster, staf, kontrak dan pengembangan | MENUNGGU | Belum dimulai |
| 5 | Kompetisi, kalender dan tim nasional | MENUNGGU | Belum dimulai |
| 6 | Match engine, taktik dan pengalaman pertandingan | MENUNGGU | Belum dimulai |
| 7 | Simulasi dunia, keuangan, sejarah, save dan Database Editor | MENUNGGU | Belum dimulai |
| 8 | Integrasi akhir, hardening, QA dan rilis | MENUNGGU | Belum dimulai |

## Checkpoint final

### Tahap 1 — Fondasi aplikasi dan toolchain

- **Status:** SELESAI
- **Tanggal selesai:** 2026-12-15
- **Branch:** `feat/android-rust-foundation`
- **Implementation commit SHA:** `795ad385a9749724ef3bf4f74ab32ce0e82d1abd`
- **Pull request:** [PR #1](https://github.com/Morepp461/MLBB-Manager/pull/1)
- **CI run:** [GitHub Actions 49462244773](https://github.com/Morepp461/MLBB-Manager/actions/runs/49462244773)
- **Build artifact:** `mlbb-manager-debug-apk` (debug APK berhasil dihasilkan dan diunggah).

#### Hasil yang diselesaikan

- Android native project Kotlin + Jetpack Compose, minimum Android 10, landscape-only.
- Dashboard shell dan navigasi dasar dengan placeholder yang jelas untuk modul tahap berikutnya.
- SQLite lokal untuk metadata career awal, operasi insert transaksional, validasi input, dan error handling.
- Logging lokal tanpa telemetry atau koneksi jaringan.
- Android manifest tanpa permission internet dan dengan automatic cloud backup dinonaktifkan.
- Rust core crate dan JNI bridge untuk native entry point awal.
- Native library untuk arm64-v8a, armeabi-v7a, dan x86_64.
- Dokumentasi setup developer dan status implementasi diperbarui.

#### Pengujian dan hasil

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting | PASS |
| Rust unit tests | PASS |
| Rust clippy dengan `-D warnings` | PASS |
| Android `assembleDebug` | PASS |
| Robolectric SQLite persistence test | PASS |
| Robolectric invalid-input validation test | PASS |
| Android instrumentation test compilation | PASS |
| APK packaging untuk 3 ABI native | PASS |
| Exported JNI symbol verification | PASS |
| Upload debug APK artifact | PASS |

#### QA dan batasan yang dicatat

- CI hosted Linux tidak menyediakan KVM/hardware virtualization.
- Percobaan Android emulator software-only tidak menghasilkan ADB device yang kompatibel/stabil; karena itu runtime instrumentation tidak diklaim lulus.
- Pengujian instrumentation tetap tersedia dan harus dijalankan pada perangkat Android nyata atau emulator dengan akselerasi ketika QA perangkat dilakukan pada Tahap 8.
- Batasan tersebut tidak menghalangi kriteria fondasi Tahap 1: build, tes domain/lokal, kompilasi instrumentation, verifikasi ABI/JNI, dan CI semuanya lulus.

#### Kriteria penerimaan Tahap 1

Seluruh kriteria fondasi aplikasi/toolchain terpenuhi. Tidak ada fitur sistem permainan tahap berikutnya yang diklaim selesai.

---

### Tahap 2 — Database game dan data dunia

- **Status:** SELESAI
- **Tanggal selesai:** 2026-12-15
- **Branch:** `feat/game-database-world-data`
- **Implementation commit SHA:** `139e4630b1f740a95f3d631e2283bfd26ef80557`
- **Pull request:** [PR #2](https://github.com/Morepp461/MLBB-Manager/pull/2) — Draft, belum di-merge.
- **CI run:** [GitHub Actions 49470248387](https://github.com/Morepp461/MLBB-Manager/actions/runs/49470248387) — SUCCESS.
- **Build artifact:** [`mlbb-manager-debug-apk`](https://github.com/Morepp461/MLBB-Manager/actions/runs/49470248387/artifacts/16845658625), artifact ID `16845658625`, ukuran 8,859,910 bytes.
- **Main branch:** tetap pada `0e1e086a42d63e701b592a32b95d25eeec658fc7`; tidak diubah.

#### Hasil yang diselesaikan

- SQLite schema/data version **3** dengan relasi untuk wilayah/negara/bahasa, organisasi, owner dan riwayat kepemilikan, tim utama/akademi, pemain/citizenship/atribut, hero/proficiency, staf/atribut/penugasan, kompetisi/rule snapshots/season/stage/fixture, registrasi roster, kontrak, transfer/loan, career, finance, training, scrim, GM, news, rivalry, awards, records, save metadata, event log, import history dan migration history.
- Foreign-key enforcement, WAL, indeks pencarian inti, `PRAGMA integrity_check` dan `PRAGMA foreign_key_check`.
- Migrasi v1 → v2 mempertahankan career rows Tahap 1; migrasi v2 → v3 menambahkan seed kompetisi dan roster; downgrade ditolak.
- Rust world-domain model dan validator untuk stable ID, atribut 1–100, roster 6–10 pemain, usia akademi 13–19, dan usia promosi minimum 16.
- Community JSON package importer dengan provenance/lisensi, semantic-version compatibility, SHA-256, batas 20 MiB dan 50.000 record per entitas, validasi relasi, rollback transaksional, serta aktivasi satu database pada satu waktu.
- Importer memvalidasi roster aktif 6–10 pemain per tim dan season. Importer menolak perubahan `competition_rules`, `team_slots`, dan `slot_configuration`.
- Seed referensi: 7 wilayah (termasuk International), 23 referensi negara, 7 language tags, dan 5 role labels generik.
- Katalog metadata kompetisi 2026: MPL Indonesia S18, MPL Philippines S18, MPL Malaysia S18, MPL Cambodia S11, MCT Southeast Asia 2026, MCT Americas 2026 Split 2, MTC Türkiye S8, dan M8 World Championship 2026.
- Snapshot roster MPL Indonesia S18: 9 organisasi, 9 tim utama, 64 pemain, 21 staf, 64 registrasi pemain dan 21 penugasan staf.
- Arsip MSC 2017–2026: 10 season records, edisi 2020 tercatat dibatalkan, dan 18 catatan juara/runner-up. Tim historis ditandai tidak aktif.
- Dokumentasi schema/import, format package, atribusi, lisensi, dan batasan data tersedia di `database/SCHEMA_AND_IMPORT.md` dan `database/seed/README.md`.

#### Pengujian dan hasil

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting | PASS |
| Rust unit tests | PASS |
| Rust lints | PASS |
| Android debug build / `assembleDebug` | PASS |
| Seluruh Android/JVM/Robolectric unit tests | PASS |
| Schema, seed, foreign-key dan CHECK constraint tests | PASS |
| Import valid, provenance, checksum dan activation | PASS |
| Import rollback dan larangan perubahan rules/slots | PASS |
| Validasi roster aktif 6–10 pemain | PASS |
| Migrasi v1 → v3 mempertahankan career lama | PASS |
| Android instrumentation test compilation | PASS |
| Native ABI packaging (arm64-v8a, armeabi-v7a, x86_64) | PASS |
| JNI entry point verification | PASS |
| Debug APK artifact upload | PASS |

#### Batasan yang dicatat secara eksplisit

- Seed roster aktif terperinci saat ini tersedia untuk MPL Indonesia S18. Liga regional lain pada katalog 2026 baru memiliki metadata kompetisi; roster mereka belum diklaim tersedia sebagai pilihan tim aktif sampai paket roster terverifikasi ditambahkan.
- Arsip MSC memuat season, status pembatalan, juara dan runner-up dari 2017–2026; bukan arsip lengkap seluruh pertandingan, statistik, dan roster historis semua liga.
- Rule snapshots yang belum diverifikasi ditandai `is_official=0`, `metadata_only=true`, dan `simulation_ready=false`. Simulasi format kompetisi tidak boleh menggunakannya; konfigurasi resmi masuk Tahap 5.
- Hosted CI tidak menyediakan Android runtime/emulator terakselerasi yang kompatibel. Instrumentation test berhasil dikompilasi, tetapi runtime device QA tetap menjadi bagian Tahap 8.
- Tidak ada logo, portrait, atau media pihak ketiga yang dibundel. Data referensi generik CC0; paket roster dan fakta historis yang bersumber dari Liquipedia memakai atribusi dan CC BY-SA 3.0.

#### Kriteria penerimaan Tahap 2

Seluruh kriteria Tahap 2 pada `point.md` terpenuhi: schema terversi, model domain, migrasi, validasi/import, seed awal legal dan terverifikasi, indeks/relasi inti, pengujian relevan, dokumentasi, serta CI berhasil. Tahap 3 — Karier GM dan manajemen organisasi — **SIAP DIMULAI** sebagai satu batch utuh.
