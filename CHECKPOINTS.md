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
- **Implementation commit SHA:** `6a8e4aa2bf5823d4f4cbef7fc6287ee4719b2104`
- **Pull request:** [PR #2](https://github.com/Morepp461/MLBB-Manager/pull/2)
- **CI run:** [GitHub Actions 49466824197](https://github.com/Morepp461/MLBB-Manager/actions/runs/49466824197)
- **CI conclusion:** SUCCESS
- **Build artifact:** `mlbb-manager-debug-apk` (artifact ID `16844744707`).

#### Hasil yang diselesaikan

- SQLite schema v2 dengan relasi untuk referensi dunia, organisasi, owner dan riwayat kepemilikan, tim, pemain, atribut, hero/proficiency, staf, kompetisi, snapshot aturan resmi, season/stage/fixture, registrasi roster, kontrak, transfer/loan, data career, finance, training, scrim, GM, news, rivalry, awards, records, save metadata, event log dan migration history.
- Foreign-key enforcement, WAL, indeks pencarian inti, pemeriksaan `PRAGMA integrity_check` dan `PRAGMA foreign_key_check`.
- Migrasi versi 1 ke 2 mempertahankan tabel dan baris career Tahap 1; downgrade ditolak.
- Rust world-domain types dan validator untuk stable ID, atribut, roster 6–10 pemain, rentang usia akademi 13–19, serta batas usia promosi 16 tahun.
- Community package importer dengan provenance, lisensi, semantic version compatibility, SHA-256, batas ukuran 20 MiB, batas 50.000 record per entitas, validasi relasi dan constraint.
- Import transaksional: kegagalan validasi/foreign key me-rollback metadata package dan semua record; aktivasi package juga transaksional dan hanya satu package aktif.
- Community package tidak dapat mengubah competition rules atau team-slot configuration.
- Seed referensi legal berisi 6 region, 22 country references, 7 language tags dan 5 generic MOBA role labels, dengan manifest, atribusi dan rujukan verifikasi.
- Dokumentasi schema, format package, lisensi/provenance, serta batasan konten diperbarui.

#### Pengujian dan hasil

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting | PASS |
| Rust unit tests | PASS |
| Rust clippy dengan warnings denied | PASS |
| Android debug build / `assembleDebug` | PASS |
| Robolectric schema + seed tests | PASS |
| Foreign-key dan CHECK constraint tests | PASS |
| Atomic import rollback / forbidden rules tests | PASS |
| Valid package import, provenance, checksum dan activation | PASS |
| Version 1 → 2 migration preserving legacy career row | PASS |
| Android instrumentation test compilation | PASS |
| Native ABI packaging (arm64-v8a, armeabi-v7a, x86_64) | PASS |
| JNI entry point verification | PASS |
| Debug APK artifact upload | PASS |

#### QA, lisensi dan batasan yang dicatat

- Runtime instrumentation/emulator smoke test tidak diklaim lulus pada hosted CI karena keterbatasan virtualisasi runner; pengujian perangkat nyata masuk QA Tahap 8.
- Seed saat ini sengaja hanya memuat taksonomi referensi generik. Tidak ada nama/logo/portrait organisasi, pemain, staf, hero, atau kompetisi pihak ketiga yang dibundel tanpa dasar hak redistribusi yang jelas.
- Dataset season MLBB aktual dan aset bermerek memerlukan verifikasi sumber serta hak penggunaan/redistribusi sebelum dapat dibundel. Batasan ini dicatat secara eksplisit, bukan disamarkan sebagai data resmi yang sudah tersedia.
- PR #2 tetap draft dan `main` tidak diubah. Tahap 3 dapat dikembangkan di branch turunan dari hasil Tahap 2.

#### Kriteria penerimaan Tahap 2

Seluruh kriteria fondasi database terversi, model domain, migrasi, validasi/import, seed legal generik, indeks/relasi, pengujian relevan dan CI telah terpenuhi. Tahap 3 telah diselesaikan pada branch `feat/gm-career-organization-management`; bukti final dicatat pada checkpoint Tahap 3 di bawah.

---

Setiap checkpoint berikutnya harus menambahkan satu entri final dengan bukti commit, test, CI, dan QA. Jangan mengubah status tahap tanpa bukti.


## Checkpoint Tahap 3 — GM Career & Organization Management

<badge color="success">COMPLETE</badge>

- Branch: `feat/gm-career-organization-management`.
- Tanggal selesai: 15 Desember 2026.
- Commit implementasi yang diverifikasi CI: `55e42f330e5a3f614222524e004a00728248dcb0`.
- Commit checkpoint/dokumentasi final: `8c2d37dbc859f0ea563f741667d319b640fa57c8`.
- Database schema version 4: migrasi Stage 2 v3 → Stage 3 v4 bersifat additive dan idempotent.
- Career entry: Take a Job, Create Organization, Unemployed.
- GM identity: nama, tanggal lahir/usia, kewarganegaraan, bahasa utama, background, difficulty.
- Reputation: global, regional per wilayah, dan per tier kompetisi; specialist strengths.
- Employment: lamaran kerja, beberapa job offer aktif, masa berlaku offer, kontrak GM 1–6 musim, salary, signing/performance bonus, dismissal compensation, resign, dismissal settlement, dan career event history.
- Organization setup: nama, logo lokal custom, negara organisasi terpisah dari kewarganegaraan GM, kompetisi/slot resmi, first-team dan academy shell, target roster 6–10 pemain masing-masing, rencana staf terpisah, owner personality, starting capital, board target, confidence/patience, dan riwayat revisi target.
- Slot replacement disimpan per-career dan tidak mengubah aturan kompetisi dasar. Validasi mencakup kompetisi aktif, rule snapshot resmi yang cocok, SHA-256 source hash, dan eligibility negara/wilayah.
- Registrasi pemain, kontrak pemain, batas usia academy, perekrutan/penempatan staf, dan komposisi role aktual diteruskan ke Tahap 4. Pengaktifan starting capital ke ledger dan pembayaran bonus diteruskan ke tahap finansial/world simulation.

### Bukti QA final

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting | PASS |
| Rust tests | PASS |
| Rust lints | PASS |
| Android debug build | PASS |
| Android/JVM unit tests | PASS |
| Android instrumentation test compilation | PASS |
| Native library packaging (arm64-v8a, armeabi-v7a, x86_64) | PASS |
| JNI entry-point verification | PASS |
| Debug APK upload | PASS |

- GitHub Actions: [Run #240 — 49480537997](https://github.com/Morepp461/MLBB-Manager/actions/runs/49480537997).
- Debug APK: [mlbb-manager-debug-apk](https://github.com/Morepp461/MLBB-Manager/actions/runs/49480537997/artifacts/16851152700), artifact ID `16851152700`.
- Hosted CI tidak menjalankan sesi runtime di perangkat/emulator nyata; QA perangkat tetap masuk Tahap 8.
- Dataset Stage 2 belum memuat definisi official competition slots. Karena itu wizard menampilkan empty state dan menunggu paket rules/slot resmi terverifikasi; tidak ada slot palsu yang dibuat.
- `main` tidak diubah dan tidak ada merge ke `main`.

**Handoff Tahap 4:** fondasi career dan organisasi selesai. Tahap berikutnya dapat langsung mengerjakan registrasi roster first-team/academy, kontrak pemain, eligibility umur/role, staf, dan manajemen roster aktual.
