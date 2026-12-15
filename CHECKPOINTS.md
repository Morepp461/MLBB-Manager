# MLBB Manager — Checkpoint Pengerjaan

Dokumen ini adalah register resmi penyelesaian delapan tahap sesuai aturan di `point.md`.

## Status keseluruhan

- Tahap selesai: **3/8**
- Tahap aktif: **Tahap 4 — Pemain, roster, staf, kontrak dan pengembangan (SEDANG DISELESAIKAN)**
- Status proyek: **TAHAP 1–3 SELESAI; TAHAP 4 BELUM SELESAI**
- Aturan batch: satu tahap tepat satu batch; tidak ada sub-batch atau pemecahan tahap.

## Register checkpoint

| Tahap | Nama | Status | Checkpoint |
|---|---|---|---|
| 1 | Fondasi aplikasi dan toolchain | **SELESAI** | Checkpoint 2026-12-15 |
| 2 | Database game dan data dunia | **SELESAI** | Checkpoint 2026-12-15 |
| 3 | Karier GM dan manajemen organisasi | **SELESAI** | Checkpoint 2026-12-15, PR #4 merged |
| 4 | Pemain, roster, staf, kontrak dan pengembangan | **IN PROGRESS** | PR #8/#10 merged; paket development league, staf MPL global, pool 40 free agent fiksi + 24 staf fiksi, serta migrasi schema v10 berada di PR #12; menunggu CI dan audit akhir |
| 5 | Kompetisi, kalender dan tim nasional | **TERBLOKIR** | Menunggu Tahap 4 selesai dan lolos QA final |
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

## Status Tahap 4 setelah implementasi koreksi dan audit data terbaru

- **Status:** IN PROGRESS. Tahap 4 belum boleh dinyatakan selesai sebelum CI, validasi migrasi, dan semua batas cakupan data diselesaikan.
- **Branch:** `feat/stage4-mdl-and-global-roster-completion`.
- **PR:** [PR #12 — ready for review](https://github.com/Morepp461/MLBB-Manager/pull/12).
- **Schema:** v10; migrasi aditif/idempotent dari v7/v8/v9, mempertahankan save dan data karier yang sudah ada.
- **Total seed yang diharapkan setelah semua paket terimpor:** 90 organisasi, 107 tim, 695 pemain (655 registrasi kompetitif + 40 free agent fiksi), 188 staf (164 staf factual + 24 kandidat fiksi), 164 penugasan staf factual, 15 kompetisi, dan 23 competition seasons.

### Cakupan kompetisi

- **MPL:** seluruh enam region (ID, PH, MY, KH, SG, MENA), 53 tim dan 358 player registration records.
- **Staf MPL tambahan:** 94 staf dan 94 penugasan pada 43 dari 44 tim di lima region tambahan. EverGarden belum memiliki identitas staf bernama yang dapat diverifikasi dari sumber season.
- **MDL Indonesia S13:** 16 tim, 116 roster records.
- **MDL Philippines S8:** 12 tim, 83 roster records.
- **MAL Malaysia S6:** 12 tim main-stage, 98 roster records. Kompetisi memiliki 16 tim pada keseluruhan tournament/qualifier field, tetapi empat peserta qualifier belum dimasukkan sebagai roster lengkap.
- **Development league total:** 40 tim, 297 player registration records, 49 staf dan 49 penugasan staf.
- **Development teams:** 17 tim academy menggunakan organisasi MPL induk yang sudah ada; organisasi independen memakai ID sendiri.
- **Data nama tim Cambodia:** event memakai nama resmi Queen Phoenix, dengan Galaxy Phoenix dipertahankan sebagai alias organisasi karena perbedaan penamaan sumber.

### Validasi dan batas yang masih terbuka

- Development staff: 49 named assignments across 36/40 teams. Four teams (Kagendra, Cosmic Frogs, Pabz Esports, On Point Esports) have vacant staff positions because no verified names are available; these are accepted vacancies and can be filled during a career. All 17 academy teams have separate staff.

1. CI PR #12 harus PASS pada commit terakhir, termasuk Android build/JVM-Robolectric, migration tests v7/v9, instrumentation compilation, dan native/JNI packaging.
2. EverGarden serta empat tim development tanpa staf terverifikasi diperlakukan sebagai posisi kosong, bukan error data; perekrutan career dapat mengisinya.
3. Paket staf MPL factual menggunakan marker `FACTUAL_REFERENCE`; legal review tetap diperlukan sebelum redistribusi pihak ketiga. Ini bukan open-license grant.
4. Data MAL MY mencakup 12 peserta main-stage dengan roster yang dipublikasikan, bukan seluruh 16 peserta pada qualifier/tournament field.
5. Nama pemain Joshua muncul pada dua roster MPL ID S18 dengan role berbeda. Keduanya dipertahankan sebagai identitas terpisah karena sumber belum membuktikan bahwa keduanya orang yang sama.
6. Rule snapshots MDL/MAL tetap metadata-only dan tidak simulation-ready. Validasi format resmi tetap menjadi Tahap 5.
7. QA runtime pada perangkat Android fisik tetap menjadi release gate Tahap 8.

**Keputusan sementara:** Tahap 4 tetap terbuka sampai CI terbaru dan seluruh pemeriksaan penerimaan lolos. Tahap 5 tetap TERBLOKIR.
