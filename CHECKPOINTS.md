# MLBB Manager — Checkpoint Pengerjaan

Dokumen ini adalah register resmi penyelesaian delapan tahap sesuai aturan di `point.md`.

## Status keseluruhan

- Tahap selesai: **3/8**
- Tahap aktif: **Tahap 4 — Pemain, roster, staf, kontrak dan pengembangan (SIAP DIMULAI)**
- Status proyek: **TAHAP 1–3 SELESAI**
- Aturan batch: satu tahap tepat satu batch; tidak ada sub-batch atau pemecahan tahap.

## Register checkpoint

| Tahap | Nama | Status | Checkpoint |
|---|---|---|---|
| 1 | Fondasi aplikasi dan toolchain | **SELESAI** | Checkpoint 2026-12-15 |
| 2 | Database game dan data dunia | **SELESAI** | Checkpoint 2026-12-15 |
| 3 | Karier GM dan manajemen organisasi | **SELESAI** | Checkpoint 2026-12-15, PR #4 merged |
| 4 | Pemain, roster, staf, kontrak dan pengembangan | **SIAP DIMULAI** | Tahap 3 final dan CI PASS |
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

Seluruh kriteria fondasi database terversi, model domain, migrasi, validasi/import, seed legal generik, indeks/relasi, pengujian relevan dan CI telah terpenuhi. Tahap 3 siap dimulai sebagai satu batch utuh sesuai `point.md`.

---

### Tahap 3 — Karier GM dan manajemen organisasi

- **Status:** SELESAI
- **Tanggal selesai:** 2026-12-15
- **Branch implementasi:** `feat/gm-career-organization-management`
- **Pull request:** [PR #4](https://github.com/Morepp461/MLBB-Manager/pull/4), merged
- **Merge commit SHA:** `454dba5ac32f6272781fe78009ec9b646a4eb464`
- **CI setelah merge:** [GitHub Actions 49481258962](https://github.com/Morepp461/MLBB-Manager/actions/runs/49481258962), seluruh job SUCCESS.

#### Hasil yang diselesaikan

- Career entry mendukung Take a Job, Create Organization, dan Unemployed; identitas GM, birth date, nationality, background, difficulty, reputasi global/region/tier, dan specialist strengths divalidasi serta disimpan.
- Siklus pekerjaan GM mencakup aplikasi, beberapa offer dengan masa berlaku dan term berbeda, penerimaan satu offer yang menutup offer pesaing, kontrak aktif 1–6 season, resignation, dismissal, dan pencatatan dismissal compensation.
- Wizard pendirian organisasi dua tahap menyimpan identitas, negara independen, kompetisi, referensi logo lokal, slot pengganti resmi, owner/personality, starting capital, board target, roster capacity, staff plans, ownership history, dan kontrak GM.
- Konfirmasi organisasi dan penggantian slot dilakukan secara atomik. Slot harus berasal dari kompetisi aktif dan official rule snapshot/version yang cocok, memiliki SHA-256 valid, serta memenuhi eligibility; perubahan hanya berlaku pada career dan tidak mengubah aturan dasar.
- Board target revision menyimpan riwayat, season aktual, dan status superseded; riwayat lengkap ditampilkan. Expired offers dan aplikasi terkait ditandai EXPIRED sehingga GM dapat melamar kembali.
- Migrasi database versi 3 → 4 mempertahankan data dunia/seed Tahap 2 dan menambahkan schema karier Tahap 3.

#### Pengujian dan hasil

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting, unit tests, dan clippy | PASS |
| Android assembleDebug dan JVM/Robolectric unit tests | PASS |
| Android instrumentation test source compilation | PASS |
| Native library packaging arm64-v8a, armeabi-v7a, x86_64 | PASS |
| JNI entry point verification | PASS |
| Debug APK artifact upload | PASS |
| GitHub Actions post-merge workflow, seluruh job | PASS |

#### Batasan yang menjadi ruang lingkup Tahap 4/8

- Tahap 3 hanya menyimpan target kapasitas roster 6–10 dan rencana staf terpisah. Registrasi pemain aktual, validasi usia akademi, penunjukan staf, dan pemeriksaan komposisi role masuk Tahap 4.
- Starting capital disimpan sebagai nilai setup career untuk diinisialisasi sistem finansial pada tahap berikutnya. Evaluasi payout bonus signing/performance berada pada simulasi world/finance.
- Seed generik Tahap 2 belum menyediakan definisi slot kompetisi resmi aktif. Wizard fail-closed dan menampilkan empty state sampai paket slot/rules resmi terverifikasi tersedia; tidak membuat slot palsu atau menerima community-imported rules.
- Hosted CI hanya membuktikan build, unit tests, kompilasi instrumentation, packaging, JNI, dan artifact. Runtime QA perangkat Android nyata tetap menjadi release gate Tahap 8.

#### Kriteria penerimaan Tahap 3

Seluruh cakupan karier GM dan pendirian organisasi Tahap 3 telah diimplementasikan, diuji, di-merge ke `main`, dan diverifikasi melalui CI post-merge. Tahap 4 siap dimulai sebagai satu batch utuh sesuai `point.md`.

---

Setiap checkpoint berikutnya harus menambahkan satu entri final dengan bukti commit, test, CI, dan QA. Jangan mengubah status tahap tanpa bukti.


---

### Tahap 4 — Pemain, roster, staf, kontrak dan pengembangan

- **Status:** SELESAI — siap dilanjutkan ke Tahap 5.
- **Tanggal selesai:** 15 Desember 2026.
- **Branch implementasi:** feat/players-roster-staff-development.
- **Pull request:** [PR #6](https://github.com/Morepp461/MLBB-Manager/pull/6), merged (squash).
- **Implementasi final:** 98724b9c7391d1ade6805176a88337f58fbf5372.
- **Merge commit di main:** f9cea550a85d429acc92f200ea9dea88e7e81c6c.
- **CI PR final:** [Run #49491087334](https://github.com/Morepp461/MLBB-Manager/actions/runs/49491087334) — SUCCESS.
- **CI main setelah merge:** [Run #49491579504](https://github.com/Morepp461/MLBB-Manager/actions/runs/49491579504) — SUCCESS.
- **Debug APK artifact:** mlbb-manager-debug-apk, 9,092,666 bytes; tersedia pada halaman CI PR di atas.

#### Hasil implementasi
- Schema SQLite v5 dengan migrasi aditif/idempotent, migration history, foreign-key checks, dan backfill roster registrations lama.
- First team dan academy, roster 6–10, validasi umur academy 13–19, promosi ke first team mulai umur 16, serta peringatan komposisi role.
- Pembuatan dan perekrutan pemain, free agents, release, kontrak 1–6 season, buyout clause, offer/accept/reject/renew.
- Staf dengan spesialisasi, atribut, kontrak, dan assignment terpisah untuk first team serta academy.
- Secondary roles dengan effectiveness penalty; lineup GM berisi lima starter untuk EXP/Jungle/Mid/Gold/Roam dan hingga lima substitute. Validasi roster, role, dan pemain unik; referensi lineup dibersihkan saat pemain dilepas, ditransfer, atau dipinjamkan.
- Scouting report berbentuk rentang potensi dan confidence, program training, fatigue/burnout recovery, scrim, hasil scrim, dan team chemistry.
- Transfer permanen, loan fee, wage sharing, durasi, option to buy, return loan, dan buyout clause. Transisi multi-tabel menggunakan transaksi SQLite; pemain berstatus loan tidak dapat dilepas atau ditransfer sebelum dikembalikan.
- Integrasi layar PLAYERS pada navigasi aplikasi Android serta validasi domain Rust/JNI dengan fallback Kotlin.

#### File/modul utama
- GameDatabase.kt, Stage4Schema.kt.
- PlayerManagementStore.kt, PlayerManagementScreen.kt, MainActivity.kt.
- rust-core/src/domain.rs, rust-core/src/lib.rs.
- Stage4SchemaTest.kt, Stage4ManagementTest.kt.
- DATABASE_SPECIFICATION.md, TESTING_AND_QA.md, INTERNAL_API.md, CHECKPOINTS.md.

#### Pengujian dan QA
- Rust formatting: PASS.
- Rust unit tests: PASS.
- Rust clippy/lints: PASS.
- Build Rust Android libraries: PASS.
- Android debug build dan seluruh JVM/Robolectric tests termasuk Stage 4 roster, academy, staff, contract, transfer, loan, lineup, secondary-role, dan migrasi v4→v5: PASS.
- Compile Android instrumentation tests: PASS.
- Verifikasi library native dan JNI entry point: PASS.
- Upload debug APK artifact: PASS.
- CI ulang pada main setelah merge: PASS.
- Pemeriksaan foreign-key/database integrity pada skenario integrasi Stage 4: PASS.

#### Batas integrasi yang memang menjadi dependensi tahap berikutnya
- Transfer-window dan dual-registration mengikuti konfigurasi kompetisi/eligibility yang dibangun pada Tahap 5; tidak dibuat dengan aturan liga hard-coded.
- Match simulation, draft execution oleh head coach, dan penggunaan lineup oleh match engine terintegrasi pada Tahap 6.
- QA interaksi langsung pada perangkat Android fisik belum dijalankan oleh hosted CI; build, JVM tests, instrumentation compilation, native packaging, dan JNI checks sudah lulus. Uji perangkat dan release APK menjadi bagian hardening/rilis Tahap 8.

**Keputusan checkpoint:** seluruh implementasi dan automated acceptance checks Tahap 4 selesai serta sudah ter-merge ke main. Tidak ada blocker Tahap 4 yang menghalangi pekerjaan Tahap 5.
