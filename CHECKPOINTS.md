# MLBB Manager — Checkpoint Pengerjaan

Dokumen ini adalah register resmi penyelesaian delapan tahap sesuai aturan di `point.md`.

## Status keseluruhan

- Tahap selesai: **7/8**
- Tahap aktif: **Tahap 8 — Integrasi akhir, hardening, QA dan rilis (DALAM PENGERJAAN)**
- Status proyek: **TAHAP 1–7 SELESAI; TAHAP 8 DALAM PENGERJAAN**
- Aturan batch: satu tahap tepat satu batch; tidak ada sub-batch atau pemecahan tahap.

## Register checkpoint

| Tahap | Nama | Status | Checkpoint |
|---|---|---|---|
| 1 | Fondasi aplikasi dan toolchain | **SELESAI** | Checkpoint 2026-12-15 |
| 2 | Database game dan data dunia | **SELESAI** | Checkpoint 2026-12-15 |
| 3 | Karier GM dan manajemen organisasi | **SELESAI** | Checkpoint 2026-12-15, PR #4 merged |
| 4 | Pemain, roster, staf, kontrak dan pengembangan | **SELESAI** | Checkpoint final 2026-12-15; PR #12, CI PASS, schema v10 |
| 5 | Kompetisi, kalender dan tim nasional | **SELESAI** | Checkpoint final 2026-12-15; PR #13, CI PASS, schema v11 |
| 6 | Match engine, taktik dan pengalaman pertandingan | **SELESAI** | Checkpoint final 2026-12-16; PR #14, CI PASS, schema v12 |
| 7 | Simulasi dunia, keuangan, sejarah, save dan Database Editor | **SELESAI** | Checkpoint final 2026-12-16; PR #19 merged, schema v17, CI PASS |
| 8 | Integrasi akhir, hardening, QA dan rilis | **DALAM PENGERJAAN** | Branch `feat/stage8-release-hardening-qa`; bukti dan gap di `STAGE8_RELEASE_QA.md` |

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

- **Status:** IN PROGRESS — checkpoint selesai sebelumnya ditarik kembali karena audit menemukan kekurangan konten database.
- **Tanggal selesai:** 15 Desember 2026.
- **Implementasi sistem awal:** [PR #6](https://github.com/Morepp461/MLBB-Manager/pull/6), merge commit `f9cea550a85d429acc92f200ea9dea88e7e81c6c`.
- **Koreksi dan penyelesaian lifecycle:** [PR #8](https://github.com/Morepp461/MLBB-Manager/pull/8), merge commit `91de24bc514afaa2203725583292e40be29d76fe`.
- **Penyelesaian cakupan roster global:** [PR #10](https://github.com/Morepp461/MLBB-Manager/pull/10), merge commit `0fa6d18d5be911eb2442187412fe06c245057e62`.
- **CI PR #10:** [Run #49514717597](https://github.com/Morepp461/MLBB-Manager/actions/runs/49514717597) — SUCCESS.
- **CI main setelah merge:** [Run #49515330162](https://github.com/Morepp461/MLBB-Manager/actions/runs/49515330162) — SUCCESS.
- **Database baseline sebelum koreksi:** schema v7. Branch koreksi menambahkan schema v10 dengan migrasi aditif/idempotent untuk database MDL, staf global, dan pool kandidat fiksi.
- **Debug APK artifact:** `mlbb-manager-debug-apk`, diunggah pada CI PR dan main.

#### Hasil implementasi sistem

- First team dan academy, roster career 6–10 pemain, validasi umur academy 13–19, promosi mulai umur 16, serta role-coverage warning.
- Player creation/signing, free agents, release, kontrak 1–6 season, buyout, pending contract offer inbox, accept/reject/renew.
- Staff profile, attributes, contracts, assignment terpisah first team/academy, reassignment dan release dengan riwayat terminasi.
- Secondary roles dengan effectiveness penalty; GM lineup lima starter dan hingga lima substitute dengan validasi roster, role, dan pemain unik.
- Scouting report dengan rentang potensi dan confidence; training, fatigue/burnout recovery, scrim, hasil scrim, pembatalan scrim dan team chemistry.
- Permanent transfer, loan fee, wage sharing, durasi dibatasi sisa kontrak parent club, option to buy, return loan, dan buyout clause.
- Loan return mempertahankan tanggal expiry asli dan mencatat `returned_at`; staff contract termination mempertahankan tanggal akhir kontrak dan mencatat `terminated_at`.
- Recovery, scrim, contract offers, transfer/loan source ownership, dan staff actions terikat pada career/team yang benar.
- Training plan aktif ditutup saat pemain dilepas, dipromosikan, ditransfer atau dipinjamkan.
- Operasi multi-tabel menggunakan transaksi SQLite; validasi domain Rust/JNI dengan fallback Kotlin.

#### Cakupan roster database 2026

Seed database baseline mencakup keenam region MPL aktif yang diteliti untuk 2026:

| Liga | Season | Tim | Pemain/registrasi |
|---|---:|---:|---:|
| MPL Indonesia | S18 | 9 | 64 |
| MPL Philippines | S18 | 8 | 50 |
| MPL Malaysia | S18 | 8 | 51 |
| MPL Cambodia | S11 | 10 | 74 |
| MPL Singapore | S12 | 10 | 68 |
| MPL MENA | S10 | 8 | 52 |
| **Total** | | **53** | **359** |

Lima region di luar Indonesia dibundel sebagai paket tambahan `community.mpl-global-2026`. Total database seed sebelum MDL: 67 organisasi/tim, 359 pemain dan registrasi roster, 21 staf, 12 kompetisi, serta 20 competition seasons. Data roster berisi nama pemain dan role yang didukung sumber; pemain pengganti/DNP yang tercantum pada snapshot dimasukkan sebagai registrasi. Identitas staf dan atribut pemain yang tidak terverifikasi tidak dibuat-buat. Tidak ada logo, foto pemain, atau artwork pihak ketiga.

Paket data mencatat sumber dan atribusi CC BY-SA 3.0 di manifest. Import mode `REFERENCE_SNAPSHOT` menerima lineup profesional faktual berisi lima pemain; aturan career roster 6–10 tetap berlaku dan tidak dilonggarkan.

#### Pengujian dan QA final

- Rust formatting, unit tests dan clippy/lints: PASS.
- Build Rust Android libraries: PASS.
- Android debug build dan seluruh JVM/Robolectric tests: PASS.
- Compile Android instrumentation tests: PASS.
- Native ABI/JNI verification: PASS.
- Debug APK artifact upload: PASS.
- Foreign-key/database integrity dan validasi import paket: PASS.
- CI PR #10 dan post-merge main CI: PASS.

QA runtime pada perangkat Android fisik belum diklaim selesai; tetap menjadi release gate Tahap 8.

#### Batas integrasi yang memang menjadi dependensi tahap berikutnya

- Transfer-window dan dual-registration mengikuti konfigurasi kompetisi/eligibility pada Tahap 5.
- Match simulation, draft execution oleh head coach, dan penggunaan lineup oleh match engine terintegrasi pada Tahap 6.
- QA perangkat Android fisik, hardening akhir, dan release APK menjadi ruang lingkup Tahap 8.

**Keputusan checkpoint sebelumnya DITARIK KEMBALI:** audit menemukan bahwa MDL/development league belum ada dan cakupan staf MPL belum lengkap untuk EverGarden dan masih memerlukan audit akhir. Karena itu Tahap 4 tetap terbuka dan Tahap 5 tidak boleh dimulai.


---

## Checkpoint final — Tahap 4: Pemain, roster, staf, kontrak dan pengembangan

- **Status:** SELESAI
- **Tanggal selesai:** 2026-12-15
- **Branch:** `feat/stage4-mdl-and-global-roster-completion`
- **Implementation commit SHA:** `e78653010a758ff72fb6b4d3332d571697b69e7d`
- **Pull request:** [PR #12](https://github.com/Morepp461/MLBB-Manager/pull/12)
- **CI:** [GitHub Actions run 49533018191](https://github.com/Morepp461/MLBB-Manager/actions/runs/49533018191) — SUCCESS
- **Database version:** v10; additive/idempotent migration from v7, v8 and v9; existing career/save rows preserved.

### Hasil dan cakupan data

- MPL: 6 region, 53 teams, 358 factual player registration records.
- MDL Indonesia S13: 16 teams, 116 roster registrations.
- MDL Philippines S8: 12 teams, 83 roster registrations.
- MAL Malaysia S6: 12 main-stage teams, 98 roster registrations.
- Development total: 40 teams, 297 player registrations, 49 named staff assignments.
- Supplemental global MPL staff: 94 named assignments across 43/44 teams.
- Total world seed: 90 organizations, 107 teams, 695 player entities (655 factual registrations + 40 fictional free agents), 188 staff entities (164 factual staff + 24 fictional candidates), 164 factual team-staff assignments, 15 competitions and 23 competition seasons.
- Four development teams (Kagendra, Cosmic Frogs, Pabz Esports, On Point Esports) and EverGarden have intentionally vacant factual staff positions where names were not verifiable. These vacancies are accepted and can be filled through career-time hiring; no false real-world staff appointments are fabricated.
- Fictional pool: 40 unattached players and 24 unassigned staff across ID, PH, MY, SG, KH, TH, EG and SA (5 players + 3 staff per country). Every identity is marked fictional; player nationality and primary citizenship match; staff country is explicit. No name collisions with the bundled factual rosters were found.
- Fictional players are available in the player free-agent list and can be signed. Fictional staff appear in the staff candidate picker and can be hired with a contract and team assignment.
- Community packages do not modify competition rules or team slots. MAL data covers 12 published main-stage participants, not the full 16-team qualifier field.

### Implementasi sistem

- First-team and academy roster management, roster size/age/role validation, role coverage warnings, lineup with five starters and up to five substitutes.
- Player creation/signing/release, free-agent market, 1–6 season contracts, negotiation inbox, accept/reject/renew, buyout clauses.
- Staff profiles, fictional staff hiring, contracts, separate first-team/academy appointments, reassignment and release with termination history.
- Secondary roles, scouting reports, training/recovery, fatigue/burnout, scrims, scrim lifecycle and team chemistry.
- Permanent transfers, loans, wage sharing, loan duration/return, option to buy and source-ownership validation.
- Transactional multi-row state changes; Rust/JNI validation with Kotlin fallback.
- Explicit JSON null handling fixed; Stage 4 derived memberships, development profiles and team chemistry are rebuilt idempotently after package imports.

### Pengujian dan QA

- Rust formatting, tests and clippy: PASS.
- Rust Android libraries for arm64-v8a, armeabi-v7a and x86_64: PASS.
- Android `assembleDebug` and all JVM/Robolectric tests: PASS.
- Instrumentation test compilation: PASS.
- Native library packaging and JNI entry-point verification: PASS.
- Debug APK artifact upload: PASS.
- Database integrity, foreign-key checks, package import/null handling and nationality distribution tests: PASS.
- Migration tests: schema v4 upgrade, v7 package reimport, and v9 fictional-pool migration: PASS.
- Career-time fictional player signing and staff hiring test: PASS.

### Batas yang memang menjadi tahap berikutnya

- Tahap 5 memvalidasi format/eligibility resmi, transfer windows, dual-registration dan kalender kompetisi.
- Match simulation/draft integration tetap Tahap 6.
- QA runtime pada perangkat Android fisik, hardening akhir dan release APK tetap Tahap 8.
- Redistribusi pihak ketiga atas factual staff package bertanda `FACTUAL_REFERENCE` tetap memerlukan legal review; paket itu tidak mengklaim open-license grant.

**Keputusan:** Seluruh kriteria penerimaan Tahap 4 terpenuhi. Tahap 5 **SIAP DIMULAI**. Tidak ada perubahan aturan kompetisi atau slot tim pada Tahap 4.


---

## Checkpoint final — Tahap 5: Kompetisi, kalender dan tim nasional

- **Status:** SELESAI
- **Tanggal selesai:** 2026-12-16
- **Branch implementasi:** `feat/stage5-competitions-calendar-national-teams`
- **Implementation commit:** `c734fe67268674f536b3a5cdeac507c86da66796`
- **Pull request implementasi:** [PR #13](https://github.com/Morepp461/MLBB-Manager/pull/13), merged.
- **Merge commit implementasi:** `22a85f77d0510e6a2874cb1d482689c69fce1fbc`
- **Audit branch:** `fix/stage5-migration-ci-retry`
- **Pull request audit:** [PR #16](https://github.com/Morepp461/MLBB-Manager/pull/16), merged; PR #15 ditutup tanpa merge dan digantikan oleh PR #16.
- **Audit head:** `a3a31cb16efb39979777d36ecaa1a119d823628f`
- **Audit merge commit:** `ebc4c5e78794fd44187776e442574a400cb3c55d`
- **Database:** schema v11, migrasi aditif v10 → v11.

### Hasil implementasi

- Snapshot format kompetisi resmi berversi, memiliki provenance dan SHA-256; format yang tidak lengkap tetap unverified dan fail-closed.
- Registrasi season dan slot, eligibility, registration windows, serta dual-registration yang mensyaratkan kedua kompetisi mengizinkan.
- Round-robin/group scheduling, standings, pencatatan hasil, Swiss progression, playoff bracket upper/lower, dan conditional Grand Final Reset.
- Kalender global untuk season, fixture, playoff, national events, registration windows, dan transfer windows.
- Tim nasional dengan eligibility kewarganegaraan, call-up/acceptance, tawaran/appointment pelatih, dan penugasan staf.
- Kompetisi nasional dengan round-robin, group knockout, single elimination, double elimination, hasil, standings dan bracket progression.
- Competition Hub terintegrasi ke navigasi aplikasi.
- Kompetisi komunitas/semi-pro terpisah dari aturan dan slot resmi.

### Verifikasi dan artefak

- Original Stage 5 implementation CI [49567322312](https://github.com/Morepp461/MLBB-Manager/actions/runs/49567322312): Rust dan Android SUCCESS.
- Original post-merge CI [49568931740](https://github.com/Morepp461/MLBB-Manager/actions/runs/49568931740): Rust dan Android SUCCESS.
- Audit follow-up CI [49649858666](https://github.com/Morepp461/MLBB-Manager/actions/runs/49649858666): Rust dan Android/package jobs SUCCESS pada commit `34dcb7f51f54caffa474907e9f1b6aa613f1c586`.
- Regression test v10 → v11 lulus: merekonstruksi database v10, mempertahankan career data, memastikan tabel Stage 5 dibuat, memeriksa 13 profil (9 verified), 9 official rule snapshots, official slot reseeding, referensi snapshot season 2026, migration history, dan SQLite integrity.
- Rust formatting, unit tests dan clippy: PASS.
- Android Rust native libraries untuk arm64-v8a, armeabi-v7a, x86_64: PASS.
- Android debug build dan seluruh JVM/Robolectric tests: PASS.
- Android instrumentation test source compilation: PASS.
- Native ABI packaging dan JNI entry-point verification: PASS.
- Debug APK artifact [16929784316](https://github.com/Morepp461/MLBB-Manager/actions/runs/49649858666/artifacts/16929784316), SHA-256 `0708ae33a9a74611d14d2c7aa652e15bed4dfa9f30533dfe9444ca6fa1380e9b`.
- PR #16 digabungkan setelah seluruh Rust + Android/package CI pada audit follow-up berstatus SUCCESS. Post-merge confirmation run [49651331643](https://github.com/Morepp461/MLBB-Manager/actions/runs/49651331643) masih berjalan saat checkpoint ini diperbarui; hasil CI PR yang menjadi merge gate sudah lulus.

### Batas yang tetap fail-closed

- Profil MAL Malaysia phased, MCT Americas/SEA multi-stage dan M8 Wild Card-to-Main belum verified dan tidak dapat menghasilkan jadwal. Sistem menolak simulasi format yang belum lengkap, bukan membuat format rekaan.
- Match simulation, draft execution, dan statistik pertandingan adalah Tahap 6.
- QA perangkat Android fisik, simulasi season panjang, hardening, lokalisasi, dan release build adalah Tahap 8.
- Legal review redistribusi data faktual pihak ketiga tetap diperlukan; tidak ada logo/foto tanpa lisensi yang dibundel.

### Kriteria penerimaan Tahap 5

Format dan eligibility yang didukung versioned dan fail-closed; jadwal, standings, hasil, playoff, kalender, tim nasional, dan kompetisi nasional tersimpan; transfer-window dan dual-registration rules ditegakkan; migrasi database dan regression tests lulus; CI Android/Rust, native packaging, JNI verification, dan debug APK artifact lulus.

**Keputusan:** Seluruh kriteria penerimaan Tahap 5 terpenuhi. Tahap 5 **SELESAI** dan Tahap 6 siap dimulai sesuai batasan format yang dicatat di atas.


---

## Checkpoint final — Tahap 6: Match engine, taktik dan pengalaman pertandingan

- **Status:** SELESAI
- **Tanggal selesai:** 2026-12-16
- **Branch:** feat/stage6-match-engine-tactics-experience
- **Implementation commit SHA:** 0919bcbfdb17c81e1c376f77a2fedf6f902354aa
- **Pull request:** [PR #14](https://github.com/Morepp461/MLBB-Manager/pull/14)
- **CI:** [GitHub Actions run 49654683620](https://github.com/Morepp461/MLBB-Manager/actions/runs/49654683620) — SUCCESS (Rust dan Android jobs).
- **Database:** schema v12, migrasi aditif v11 → v12; migrasi legacy v10 → v12 juga diuji.

### Hasil implementasi

- Rust match engine dengan seeded deterministic simulation dan controlled uncertainty; mendukung BO1, BO2, BO3, BO5, BO7, dan BO9.
- AI coach draft: tiga ban per tim dan snake picks dengan satu hero untuk masing-masing role EXP, Jungle, Mid, Gold, dan Roam pada kedua tim.
- Draft mempertimbangkan hero proficiency, kekuatan hero, filosofi tim, coach draft knowledge dan meta knowledge.
- Filosofi tim memengaruhi lane pressure, strategi fase permainan dan pemilihan draft. Coach melakukan adaptasi terbatas antar-game berdasarkan hasil sebelumnya.
- Simulasi mencakup team fight, kill/death/assist, gold, damage, Turtle, Lord, turret, Lord-scaled base siege, base health, player rating, dan hasil seri.
- Seed dan input snapshot disimpan bersama engine/ruleset version agar hasil dapat diaudit dan replay history dapat dibaca kembali.
- SQLite menyimpan match series, game, team/player statistics, draft actions dan event timeline; fixture result dan kalender diperbarui secara transaksional.
- Integrasi hasil playoff, national event, serta national playoff progression.
- Match Center Android terintegrasi ke navigasi: fixture, playoff, national matches, team philosophy, player hero proficiency, match history, 1x/2x/5x/10x/Instant playback, statistik, draft history, timeline, dan animated MVP map.
- Tidak ada live GM instruction saat pertandingan; lineup berasal dari keputusan GM Tahap 4 dan draft/strategi dijalankan coach AI sesuai keputusan produk.
- Speed mode hanya mengubah playback/presentasi, bukan hasil seeded simulation.

### Pengujian dan hasil

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting | PASS |
| Rust unit tests, termasuk deterministic replay, controlled outcomes, draft role correctness, dan statistics consistency | PASS |
| Rust Clippy dengan -D warnings | PASS |
| Build Rust Android native libraries | PASS |
| Android assembleDebug | PASS |
| Seluruh JVM/Robolectric unit tests | PASS |
| Migrasi database v10 → v12 dengan career row preservation dan legacy proficiency table | PASS |
| Stage 6 schema v12, 20 hero-role profiles (4 per role), tactics/proficiency persistence dan idempotence | PASS |
| Android instrumentation test source compilation | PASS |
| APK native library packaging untuk arm64-v8a, armeabi-v7a dan x86_64 | PASS |
| JNI symbol verification untuk simulateMatch dan simulateSeries | PASS |
| Debug APK artifact upload | PASS |

- **Debug APK artifact:** [mlbb-manager-debug-apk, artifact 16934286297](https://github.com/Morepp461/MLBB-Manager/actions/runs/49654683620/artifacts/16934286297)
- **Artifact SHA-256:** 11096fee320b3215ee4155c50e8188e443907fdb89b47f73fadd1f65f9f7f99d
- **Diagnostics artifact:** [stage6-android-diagnostics, artifact 16934057030](https://github.com/Morepp461/MLBB-Manager/actions/runs/49654683620/artifacts/16934057030)

### Batasan yang tetap menjadi ruang lingkup tahap berikutnya

- Hosted CI membuktikan build, unit tests, instrumentation source compilation, native ABI packaging, JNI symbols dan artifact upload. Runtime instrumentation pada perangkat fisik/emulator tidak diklaim lulus; QA perangkat nyata tetap menjadi release gate Tahap 8.
- Hero reference MVP saat ini memuat 20 hero profiles, empat per role. Dataset dapat diperluas melalui update database; tidak ada klaim bahwa pool ini sudah mencakup seluruh hero MLBB.
- Format kompetisi yang belum verified pada Tahap 5 tetap fail-closed dan tidak dapat disimulasikan. Tahap 6 tidak mengarang atau melewati aturan kompetisi.
- Presentasi peta merupakan MVP animasi sederhana sesuai point.md; visual match yang lebih lengkap dapat dikembangkan kemudian.
- Tidak ada aset gambar/logo pihak ketiga yang ditambahkan.

### Kriteria penerimaan Tahap 6

Semua pertandingan terjadwal yang didukung dapat disimulasikan termasuk AI vs AI; hasil ditentukan engine Rust seeded dengan uncertainty terkontrol; draft pick/ban dan strategi coach mengikuti filosofi tim; GM tidak memberi live instruction; speed modes tersedia; hasil, statistik, draft, dan timeline tersimpan; peta MVP menampilkan tiga lane, jungle, turret, base, Turtle dan Lord; integrasi fixture/playoff/national events berjalan; migrasi database, regression tests, Android/Rust CI, JNI dan APK packaging lulus.

**Keputusan:** Seluruh kriteria penerimaan Tahap 6 terpenuhi. Tahap 6 **SELESAI** dan Tahap 7 **SIAP DIMULAI** sesuai point.md.



---

## Checkpoint final — Tahap 7: Simulasi dunia, keuangan, sejarah, save dan Database Editor

- **Status:** SELESAI.
- **Tanggal selesai:** 2026-12-16.
- **Branch:** feat/stage7-world-finance-history-save-editor.
- **Implementasi Stage 7:** bb514f9396df1fa61cfb652922207cd2b58863e0.
- **PR:** #19 — Stage 7.
- **Baseline database:** main v12; Stage 7 final schema v17.
- **CI final implementation head:** workflow run 49714767282 — PASS.

### Hasil yang diselesaikan

- Simulasi world tick seeded/idempotent, kalender in-game, operasi AI organisasi, transfer AI yang dibatasi cash reserve, dan lifecycle staf first team/academy.
- Finance ledger transactional, utang, bunga, cicilan, restrukturisasi, sponsor, settlement/penalty/renewal, prize split terkunci per musim, insolvency dan bankruptcy.
- News, rivalries, retirement, awards, records, Hall of Fame dan career history.
- Youth regeneration dengan kewarganegaraan primer yang sesuai, logging idempotent per season dan distribusi origin 90/7/3.
- Multi-save career isolation, baseline reset, autosave cadence, snapshot deduplication, ZIP export/restore, checksum validation, recovery fallback dan season-60 archive/read-only.
- Android dan desktop Database Editor dengan draft/edit, validation preview, transactional import/rollback, provenance, asset handling, duplicate/remap, compare, ZIP export/checksum dan proteksi competition rules/official slots. Android juga mendukung penggantian paket terpasang secara atomik, mempertahankan status aktif, serta menolak penggantian jika data paket sudah direferensikan oleh career.
- UI roster untuk pensiun pemain dengan validasi career/team membership, umur berdasarkan tanggal game dan pilihan jalur RETIRED/STAFF/MEDIA.

### Pengujian dan hasil

| Pemeriksaan | Hasil |
|---|---|
| Rust formatting | PASS |
| Rust unit tests | PASS |
| Rust Clippy dengan -D warnings | PASS |
| Android Rust native libraries: arm64-v8a, armeabi-v7a, x86_64 | PASS |
| Android assembleDebug | PASS |
| Seluruh JVM/Robolectric tests termasuk Stage7 regression suite | PASS |
| Stage 7 schema/migration v13–v17 | PASS |
| Regeneration 90/7/3 acceptance test pada 100 pemain | PASS |
| Retirement roster/career/date validation test | PASS |
| Debt restructuring, sponsor, bankruptcy dan finance ledger tests | PASS |
| Save isolation, checksum, ZIP restore dan recovery tests | PASS |
| Safe installed-package replacement, activation preservation and career-reference guard | PASS |
| Android instrumentation source compilation | PASS |
| Desktop Database Editor tests dan build | PASS |
| APK ABI packaging dan JNI symbol verification | PASS |
| Debug APK artifact upload | PASS |

- **Debug APK artifact:** [mlbb-manager-debug-apk, artifact 16960753385](https://github.com/Morepp461/MLBB-Manager/actions/runs/49714767282/artifacts/16960753385).
- **Artifact ZIP SHA-256:** SHA-256 tidak dicantumkan; artifact diverifikasi melalui GitHub Actions..
- **Diagnostics artifact:** [stage7-android-diagnostics, artifact 16961161704](https://github.com/Morepp461/MLBB-Manager/actions/runs/49714767282/artifacts/16961161704).

### Batasan yang menjadi ruang lingkup Tahap 8

- Hosted CI membuktikan build, JVM/Robolectric tests, instrumentation source compilation, desktop tests, native ABI packaging, JNI symbols dan artifact upload. Runtime instrumentation/touch QA pada perangkat fisik belum diklaim lulus.
- Device install/upgrade, performa pada perangkat representatif, lokalisasi final, release APK signing/distribution dan QA end-to-end lintas seluruh sistem merupakan pekerjaan Tahap 8.
- Tidak ada perubahan terhadap official competition rules atau team-slot counts melalui community package.

### Kriteria penerimaan Tahap 7

Seluruh ruang lingkup pada point.md terpenuhi: AI organization/transfer/staff lifecycle; ekonomi, sponsor, utang, restructuring dan bankruptcy; berita, rivalitas, retirement, regen, awards, Hall of Fame dan records; multi-save/autosave/ZIP/checksum/recovery; serta Android dan desktop Database Editor dengan proteksi rules/slots. Regression suite, Android/Rust/desktop CI dan APK packaging lulus.

**Keputusan:** Tahap 7 SELESAI dan terintegrasi ke `main` melalui PR #19, merge commit `bc767ae1d0df718b2234a774d7dc40b8b62e670e`. Tahap 8 SIAP DIMULAI.


---

## Checkpoint Tahap 8 — Integrasi akhir, hardening, QA dan rilis

- **Status:** DALAM PENGERJAAN — belum memenuhi definisi selesai proyek.
- **Tanggal mulai:** 2026-12-16.
- **Branch:** `feat/stage8-release-hardening-qa`.
- **Baseline:** main setelah Stage 7 merge commit `bc767ae1d0df718b2234a774d7dc40b8b62e670e`.
- **Stage 8 work commits:** `dcd84cf53bef97bb497a43dca0114abd3d2ddbbf`, `4e5fe51c30de8e66b202d164a1bf072f7ca6b63e`, `763e9caeccd64521330c505c1c6465c496704bae`, `fba1462f6d4a6a1dfa8adf6271e775abe993059a`, `58b7719e806af2bcc1cc9973ec6046f2d55125ca`.

### Perubahan yang sudah dibuat pada branch

- Menambahkan pipeline Stage 8 untuk Rust fmt/test/Clippy, Android debug/release build, JVM tests, instrumentation smoke, emulator, manifest offline audit, ABI verification, APK signing/verification, dan offline install/launch.
- Menambahkan instrumentation smoke test yang memverifikasi native Rust library tersedia dan Activity meminta orientasi landscape.
- Menetapkan versionName aplikasi ke 1.0.0 dan release build tidak melakukan minification sebelum verifikasi JNI/shrinker lengkap.
- Menambahkan `STAGE8_RELEASE_QA.md` sebagai matriks bukti, termasuk batasan signing key, device QA, lokalisasi, performa, long-run simulation, dan legal review.
- Menambahkan lapisan lokalisasi UI Bahasa Indonesia/English untuk layar Career, Players, Competitions, Match Center, World & Finance, Database Editor, navigasi, label dinamis dan feedback operasi; regression test bilingual diperluas.
- Menambahkan regression smoke 60 season yang menjalankan satu world/finance tick nyata per season, memverifikasi 60 tick, 59 transisi season, archive, ledger, integritas database, serta penolakan operasi setelah archive.
- Menambahkan `USER_GUIDE.md` bilingual dan `THIRD_PARTY_NOTICES.md`; dokumen tersebut menyatakan legal review redistribusi pihak ketiga masih wajib.
- Menghapus trigger push yang menduplikasi pipeline PR dan mengurangi pengulangan test task yang sama pada release build.

### Bukti pengujian

- CI Rust/Android pada commit sebelumnya pernah melewati Rust formatting/tests/Clippy dan kompilasi native Android tiga ABI; run Stage 8 terbaru pada head saat checkpoint ini diperbarui masih berjalan/menunggu.
- Tidak ada klaim bahwa APK release final telah dibangun, ditandatangani dengan persistent key, atau diinstal.
- Tidak ada klaim bahwa emulator, perangkat fisik, offline playthrough, atau performance profiling telah lulus.

### Gap yang masih wajib ditutup sebelum status SELESAI

1. Jalankan dan perbaiki seluruh workflow Stage 8 sampai PASS.
2. Verifikasi install/launch APK release pada emulator dan perangkat Android fisik serta offline gameplay.
3. Selesaikan visual/terminology review lokalisasi Indonesia/English pada perangkat; code-level mapping dan automated bilingual tests sudah ditambahkan, tetapi review UI penuh belum diverifikasi.
4. Jalankan performance/memory profiling pada perangkat low/mid/high representatif.
5. Jalankan regression 60-season world/finance smoke yang baru ditambahkan pada CI, lalu lakukan broader daily-calendar/fixture/balance simulation dan periksa konsistensi hasil/save.
6. Selesaikan legal/provenance review dataset dan aset pihak ketiga; `THIRD_PARTY_NOTICES.md` secara eksplisit menandai redistribusi data pihak ketiga sebagai belum mendapat clearance.
7. Verifikasi APK yang diunduh langsung dapat dipasang dan dimainkan offline. Android tetap mensyaratkan APK memiliki tanda tangan instalasi; CI membuatnya otomatis. Tidak ada persyaratan Google Play, Play App Signing, atau pengelolaan keystore manual.
8. Perbarui checkpoint ini hanya dengan SHA commit, CI, APK checksum, dan QA evidence yang benar-benar tersedia.

Tahap 8 tetap terbuka. Tidak boleh menandai proyek selesai atau membuka tahap kesembilan.
