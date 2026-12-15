# MLBB Manager — Paket Dokumentasi Lengkap v1.0


---

# Dokumen: AI_SIMULATION_SPECIFICATION.md

# AI Simulation Specification

## 1. AI domains

Separate AI agents/services:
- organization strategy,
- roster planning,
- transfer negotiation,
- scouting,
- coaching/draft,
- training,
- finance,
- owner/board,
- national team selection.

## 2. Decision loop

Each AI decision:
1. observe relevant state;
2. generate legal candidate actions;
3. score candidates against objectives/personality/budget;
4. account for uncertainty and risk;
5. choose action;
6. apply action transactionally;
7. record rationale/event.

## 3. Organization personalities

Examples:
- aggressive transfer buyer,
- youth-first,
- superstar buyer,
- financially conservative,
- academy builder,
- coach-churn organization.

Traits influence priorities, not guaranteed actions.

## 4. AI fairness

AI must obey the same roster, contract, registration, and competition rules as the player. No hidden access to future player potential beyond scouting uncertainty. Difficulty modifies decision quality and tolerance, not rule compliance.

## 5. Match and calendar simulation

All matches simulated, including AI vs AI. Scheduler processes events chronologically. Parallelize only independent operations and preserve deterministic event ordering.

## 6. Scouting uncertainty

Scouts produce estimates and confidence ranges. Accuracy depends on scout attributes, observation duration, region knowledge, and player visibility. Exact attributes are not automatically known.

## 7. Delegation

Delegated AI staff act within scope, budget, and risk settings. Every action is logged and reviewable. High-impact actions can require confirmation based on GM configuration.

## 8. Reproducibility

Use per-career seeded RNG streams or deterministic event seed derivation. Save seeds and engine version. Unit tests verify same inputs yield same decisions/results.


---

# Dokumen: ANDROID_ARCHITECTURE.md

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


---

# Dokumen: CAREER_SYSTEM.md

# Career System — General Manager

## 1. Peran dan batas kewenangan

Pemain selalu mengendalikan GM. GM tidak menjadi owner, coach, atau pemain. Owner/board menentukan arah kepemilikan dan target organisasi. Head coach memimpin aspek teknis pertandingan, termasuk draft. GM memilih roster pertandingan dan filosofi permainan, mengelola sumber daya, serta bertanggung jawab pada board.

## 2. Identitas GM

Profil:
- nama,
- usia,
- kewarganegaraan,
- bahasa,
- latar belakang,
- reputasi global dan regional,
- pengalaman,
- riwayat pekerjaan,
- pencapaian,
- preferensi/keahlian.

Latar belakang yang tersedia mencakup beginner, former pro, former coach, analyst, dan experienced manager. Pengaruhnya harus berupa modifier awal yang wajar, bukan jaminan sukses.

## 3. Kontrak GM

Kontrak menyimpan organisasi, tanggal mulai/akhir, gaji, bonus, target, klausul, status, dan riwayat negosiasi. Kompensasi pemecatan dihitung dari ketentuan kontrak. Bonus dapat terkait target individu/organisasi.

## 4. Reputasi

Reputasi dipisah:
- global,
- regional,
- tier kompetisi,
- bidang keahlian (roster building, finance, youth development, performance).

Reputasi diperbarui dari pencapaian, stabilitas finansial, kualitas rekrutmen, pengembangan pemain, dan kegagalan. Hasil satu season tidak boleh menjadi satu-satunya penentu.

## 5. Pekerjaan dan lamaran

- GM dapat mencari lowongan dan mengajukan lamaran.
- Organisasi mengevaluasi reputasi, pengalaman, kecocokan, ekspektasi gaji, dan kebutuhan.
- Beberapa tawaran dapat aktif bersamaan.
- GM memilih satu tawaran; menerima satu otomatis menutup/menolak tawaran lain sesuai tenggat.
- Saat unemployed, kalender tetap berjalan dan lowongan dapat muncul.
- GM dapat mengundurkan diri.
- GM yang dipecat dapat melamar pekerjaan lain seperti Football Manager.
- Pemilik baru boleh mempertahankan atau mengganti GM.

## 6. Board dan pemecatan

Board menetapkan target awal season dan dapat mengubah target di tengah season. Perubahan harus memiliki alasan dan disampaikan melalui inbox. Evaluasi mencakup:
- hasil kompetisi,
- target board,
- keuangan,
- pengembangan akademi,
- kualitas roster,
- hubungan dengan owner/board,
- kepatuhan dan stabilitas organisasi.

Pemecatan tidak boleh diblokir karena roster sedang tidak ideal. AI successor mengambil alih dan memperbaiki kondisi organisasi. Kompensasi mengikuti kontrak.

## 7. Kesulitan

- **Noob:** toleransi board lebih besar, bantuan dan penjelasan lebih banyak, AI lawan lebih konservatif.
- **Medium:** keseimbangan standar.
- **Proplayer:** ekspektasi lebih tinggi, AI lebih adaptif, kesalahan lebih mahal.
- **God:** tantangan tertinggi dan margin kesalahan kecil.

Kesulitan tidak boleh mengubah aturan kompetisi atau membuat hasil pertandingan ditentukan secara curang. Perbedaan berada pada toleransi board, kualitas keputusan AI, ekonomi, dan kompleksitas tantangan.

## 8. Delegasi

Delegasi opsional. GM dapat:
- melakukan sendiri,
- menunjuk staf,
- menggunakan rekomendasi otomatis coach/staf,
- mengambil kembali kendali kapan saja.

Setiap delegasi memiliki scope, batas anggaran, prioritas, dan log tindakan. Tindakan berisiko tinggi (kontrak besar, transfer mahal, perubahan starting five jika diaktifkan) dapat memerlukan approval GM.

## 9. Tim nasional

GM dapat ditawari posisi pelatih tim nasional. Kelayakan bergantung reputasi, pengalaman, kewarganegaraan/eligibility bila aturan memerlukan, dan keputusan federasi. Posisi ini merupakan jabatan tambahan, bukan perubahan role karier utama GM organisasi.

## 10. Arsip akhir karier

Setelah 60 season, career masuk read-only archive. Semua layar sejarah tetap tersedia. Tidak ada kalender, pertandingan, transfer, atau perubahan dunia baru.


---

# Dokumen: COMPETITION_SYSTEM.md

# Competition System

## 1. Prinsip

Kompetisi mengikuti format dan slot yang ditentukan database resmi yang dibundel dengan game. Community database tidak boleh mengubah aturan kompetisi atau jumlah slot. Perubahan dunia nyata ditangani melalui update resmi game berikutnya.

## 2. Cakupan

Database awal mencakup kompetisi profesional dan internasional MLBB yang relevan dan dapat diverifikasi: liga regional/MPL, MDL/development leagues, MSC, M Series, Esports World Cup, Games of the Future, IESF, SEA Games, invitational, dan turnamen lain yang memenuhi standar data.

Tidak semua event harus aktif pada setiap season; kalender mengikuti konfigurasi season dalam database.

## 3. Struktur format

Competition definition harus mendukung:
- regular season,
- group stage,
- round robin,
- single/double elimination,
- upper/lower bracket,
- playoffs,
- grand final,
- BO series per stage,
- tie-breaker,
- map/game scoring,
- qualification slots,
- roster registration windows,
- import restrictions,
- eligibility.

Format disimpan sebagai konfigurasi resmi yang versioned, bukan hard-coded ke UI.

## 4. Liga dan relegasi

Tidak ada promosi/degradasi. Liga profesional memiliki slot tetap sesuai konfigurasi. Kompetisi komunitas/semi-pro menjadi wadah pengembangan pemain muda dan tidak menjadi jalur kualifikasi regional.

## 5. Slot pengganti

Jika organisasi keluar/bangkrut, replacement candidate harus:
- memenuhi eligibility,
- tidak melanggar batas afiliasi/ownership,
- memenuhi kriteria liga/region,
- ditentukan oleh proses yang konsisten dan dapat dijelaskan.

Contoh prinsip: tim akademi dari organisasi yang sudah memiliki tim di liga yang sama tidak otomatis eligible untuk mengambil slot jika aturan afiliasi melarangnya.

## 6. Kalender

- Kalender global mengikuti kompetisi yang disertakan.
- Jadwal pertandingan profesional umumnya Jumat–Minggu, kecuali event khusus.
- Scrim umumnya Selasa–Rabu.
- Kalender menyimpan tanggal, zona waktu, venue/region jika relevan, stage, registration deadline, dan event.

## 7. Tim nasional

Mendukung pemanggilan pemain, staff selection, national coach, camp, roster registration, dan kompetisi tim nasional. Eligibility mengikuti aturan kewarganegaraan dan naturalisasi negara terkait.

## 8. Data format

Setiap competition package memiliki:
- competition_id,
- region_id,
- season_id,
- format_version,
- stage definitions,
- schedule template,
- slot configuration,
- qualification rules,
- roster rules,
- import/eligibility rules,
- source provenance,
- effective dates.

## 9. Update dan kompatibilitas

Update game dapat menyediakan competition package baru. Save lama tetap memakai snapshot aturan yang sudah digunakan saat career dimulai, kecuali migrasi resmi secara eksplisit disediakan. Jangan mengubah bracket atau slot pada career yang sedang berjalan secara diam-diam.


---

# Dokumen: DATABASE_EDITOR_SPEC.md

# Database Editor Specification

## 1. Produk

Database Editor adalah aplikasi terpisah dari game dan tersedia untuk:
- Android,
- desktop.

Editor mengelola database package komunitas. Format package harus sama agar dapat dipertukarkan antara Android dan desktop.

## 2. Editable content

Dapat diubah:
- nama dan identitas pemain,
- atribut, potensi, role, hero pool,
- organisasi, owner, staf,
- roster dan akademi,
- liga/turnamen sebagai konten non-rule sesuai schema yang diizinkan,
- hero data,
- sejarah dan pencapaian,
- sponsor dan fasilitas,
- foto/logo hanya jika pengguna memiliki hak penggunaan.

Tidak dapat diubah:
- aturan kompetisi,
- jumlah slot tim,
- slot qualification,
- aturan import/eligibility inti yang dikunci oleh game.

## 3. Import/export

- Native package format berbasis ZIP dengan manifest dan SQLite/JSON payload tervalidasi.
- Export menghasilkan file dengan checksum.
- Import menjalankan validation preview.
- Error ditampilkan per record dan field.
- Import gagal tidak boleh merusak package yang sedang aktif.
- Editor dapat menyimpan draft, validate, export, duplicate, dan compare package.

## 4. Validation

Validasi:
- schema/version compatibility,
- duplicate IDs,
- broken references,
- invalid dates/ages,
- roster limits,
- missing required fields,
- asset size/type,
- unsafe path traversal,
- package checksum,
- prohibited edits to competition rules/slots.

## 5. UX

Navigasi:
- Dashboard
- People
- Organizations
- Teams & Academy
- Staff
- Competitions (content metadata only)
- Heroes
- History
- Assets
- Validation
- Export

## 6. Safety and trust

Tampilkan asal data, lisensi, author, perubahan, dan tanggal. Editor tidak boleh menghapus provenance. Pengguna bertanggung jawab memastikan hak penggunaan data/aset yang mereka impor.

## 7. Technical architecture

Gunakan core schema/validator bersama Rust library agar Android dan desktop menghasilkan package yang kompatibel. UI dapat native Android dan desktop toolkit yang dipilih saat implementasi.


---

# Dokumen: DATABASE_SPECIFICATION.md

# Database Specification

## 1. Database layers

Pisahkan:
1. **Base database:** data dunia dan ruleset yang dibundel.
2. **Active database package:** satu paket database komunitas/official yang sedang dipilih.
3. **Career save database:** state unik tiap career.
4. **Asset package:** logo, portrait, icons, localization media.
5. **Event/history store:** histori dan event career.

Satu active database pada satu waktu; beberapa file package dapat disimpan dan ditukar.

## 2. SQLite

Gunakan SQLite dengan foreign keys aktif, WAL mode untuk operasi normal, transaksi untuk perubahan atomik, dan migration version. Hindari menyimpan blob besar di tabel utama; aset disimpan sebagai file terpisah dengan hash.

## 3. Domain entities

- Country, Region, Language
- Organization, Owner, OwnershipHistory
- Team, RosterRegistration, TeamStaff
- Player, PlayerCitizenship, PlayerAttribute, PlayerHeroProficiency
- Staff, StaffAttribute, StaffContract
- Contract, Transfer, Loan
- Competition, Season, Stage, Fixture, RegistrationRule
- Match, Game, DraftAction, MatchEvent, PlayerMatchStat, TeamMatchStat
- Sponsor, SponsorshipContract
- FinanceAccount, FinanceTransaction, LoanAgreement
- Facility, TrainingPlan, TrainingSession, Scrim
- ManagerProfile, ManagerContract, JobOffer, JobApplication
- NewsItem, Rivalry, Award, HallOfFameEntry, Record
- SaveMetadata, EventLog, MigrationHistory

## 4. Data integrity

- Stable UUID/ULID identifiers.
- Unique constraints for roster registration per competition.
- Foreign keys for ownership and team membership.
- Date constraints for contracts and events.
- Checks for roster size and age eligibility.
- Competition rule snapshots immutable within a career.
- Transactions for transfers, match completion, financial postings, and saves.

## 5. Versioning

Setiap database package memiliki:
- package_id,
- semantic version,
- minimum/maximum game schema compatibility,
- content schema version,
- source and license manifest,
- checksum,
- creation timestamp,
- author metadata.

Importer menolak package malformed/incompatible tanpa mengubah database aktif atau save.

## 6. Suggested table strategy

Gunakan normalized relational tables untuk entitas inti. Gunakan JSON columns hanya untuk konfigurasi fleksibel seperti tactical profile, source metadata, atau extensible attributes, dengan schema validation. Hindari JSON untuk data yang memerlukan query/filter/join rutin.

## 7. Save snapshots and events

Career save menggunakan state tables ditambah append-only event log. Event penting menyimpan before/after reference atau payload ringkas. Periodic snapshot mempercepat load dan recovery.

## 8. Query and performance

Index:
- player current team/status/role,
- contract expiry,
- fixture date/competition,
- organization region,
- news timestamp/category,
- transfer window,
- player career history,
- match season/team/player.

Gunakan pagination dan materialized summaries untuk dashboard. Jalankan simulasi berat di background worker Rust, bukan main thread Android.

## 9. Migration

Migration berurutan, transaksional, dan memiliki rollback strategy bila aman. Untuk migrasi yang tidak dapat di-rollback, buat backup sebelum perubahan. Save lama tidak boleh diubah diam-diam oleh update database dunia.


---

# Dokumen: DATA_SOURCES_AND_LICENSING.md

# Data Sources and Licensing

## 1. Data policy

Use only data that can be lawfully collected, stored, modified, and distributed. Public availability does not automatically grant redistribution rights.

## 2. Data categories

- factual results and match records,
- team/player/staff names,
- logos and trademarks,
- photographs and portraits,
- hero names and game assets,
- competition names and branding,
- community-created fictional content.

Each record/package should track source, retrieval date, license/permission, attribution requirements, and permitted use.

## 3. Real-world identity

If rights to use real names/likeness/logos are unavailable, use fictionalized identities and original assets. Merely changing a name does not necessarily remove trademark, copyright, publicity, or trade dress concerns. Avoid confusingly similar logos, portraits, and distinctive protected visual designs.

## 4. Community database

Community content is user-provided and must include provenance/license declaration. Importer should display a rights reminder. The game should not imply endorsement by Moonton, MPL, teams, players, or tournament organizers unless authorized.

## 5. Assets

Do not bundle third-party logos, photos, fonts, music, or artwork without appropriate rights. Prefer original artwork, commissioned assets, or properly licensed assets. Keep attribution manifest where required.

## 6. Accuracy

Record confidence and source quality. Historical records should distinguish confirmed, estimated, and unknown values. Never fabricate exact statistics to fill gaps; mark unknown or estimated.

## 7. Update process

Official database updates are versioned and reviewed. Competition rules and slot changes are distributed through official game updates, not community database edits.


---

# Dokumen: ERD.md

# Entity Relationship Overview

```mermaid
erDiagram
  COUNTRY ||--o{ PLAYER_CITIZENSHIP : has
  ORGANIZATION ||--o{ TEAM : owns
  ORGANIZATION ||--o{ OWNERSHIP_HISTORY : records
  TEAM ||--o{ ROSTER_REGISTRATION : registers
  PLAYER ||--o{ ROSTER_REGISTRATION : joins
  TEAM ||--o{ TEAM_STAFF : employs
  STAFF ||--o{ TEAM_STAFF : assigned
  PLAYER ||--o{ PLAYER_ATTRIBUTE : has
  PLAYER ||--o{ PLAYER_HERO_PROFICIENCY : practices
  ORGANIZATION ||--o{ SPONSORSHIP_CONTRACT : signs
  SPONSOR ||--o{ SPONSORSHIP_CONTRACT : provides
  ORGANIZATION ||--o{ FINANCE_TRANSACTION : posts
  ORGANIZATION ||--o{ LOAN_AGREEMENT : borrows
  COMPETITION ||--o{ COMPETITION_SEASON : runs
  COMPETITION_SEASON ||--o{ STAGE : contains
  STAGE ||--o{ FIXTURE : schedules
  FIXTURE ||--o| MATCH : resolves
  MATCH ||--o{ GAME : contains
  GAME ||--o{ DRAFT_ACTION : records
  GAME ||--o{ MATCH_EVENT : emits
  GAME ||--o{ PLAYER_MATCH_STAT : measures
  GM_PROFILE ||--o{ GM_CONTRACT : signs
  ORGANIZATION ||--o{ GM_CONTRACT : employs
  CAREER_SAVE ||--o{ EVENT_LOG : records
```

## Relationship notes

- `Organization` owns one or more `Team` entities; every organization in the baseline has a first team and academy team.
- `RosterRegistration` is season/competition scoped; a player may have multiple registrations only where rules permit.
- `CompetitionSeason` references immutable competition rule snapshots.
- `Match` is the fixture result container; each BO game is a `Game`.
- `CareerSave` owns all dynamic state and event history for an independent world.
- `DatabasePackage` is separate from career state and is versioned.


---

# Dokumen: FINANCIAL_SYSTEM.md

# Financial System

## 1. Prinsip

Semua nominal menggunakan USD. Organisasi memakai satu global budget. Keuangan adalah simulasi jangka panjang yang memengaruhi stabilitas, reputasi, kemampuan mempertahankan roster, dan risiko kebangkrutan.

## 2. Pendapatan

- sponsorship,
- tournament prize money,
- merchandise,
- media/appearance revenue jika tersedia dalam model data,
- owner investment,
- transfer income,
- other approved income.

## 3. Pengeluaran

- player salaries,
- staff salaries,
- transfer fees,
- loan fees,
- signing bonuses,
- academy operations,
- training/facilities,
- bootcamp/travel,
- medical/performance,
- operating costs,
- interest and debt repayment.

## 4. Global budget

Satu saldo dan proyeksi cash flow menjadi sumber utama. UI boleh memecah laporan berdasarkan kategori, tetapi bukan budget silo yang mengunci pengeluaran secara terpisah.

## 5. Prize money split

Pada awal season, organisasi menetapkan persentase hadiah yang dialokasikan kepada pemain dan staf. Hadiah diterima organisasi terlebih dahulu, lalu distribusi mengikuti kebijakan dan kontrak. Motivasi dipengaruhi persepsi keadilan, ekspektasi, dan besaran alokasi:
- terlalu rendah: motivasi dan komitmen mengejar gelar dapat turun;
- seimbang: motivasi positif;
- terlalu tinggi: over-motivation dapat meningkatkan tekanan, kecemasan performa, atau konflik ekspektasi.

Efek tidak boleh berupa bonus linear tanpa batas. Tampilkan estimasi konsekuensi sebelum konfirmasi.

## 6. Sponsor

Sponsor memiliki nilai, durasi, pembayaran, target, bonus, penalti, reputasi, dan klausul. GM dapat memperpanjang, menegosiasikan, atau mengakhiri kontrak sesuai persyaratan. Target dapat berupa exposure, hasil, aktivitas, atau reputasi.

## 7. Utang dan kebangkrutan

Organisasi dapat mengambil pinjaman, membayar bunga, mengalami tunggakan, restrukturisasi, dan kebangkrutan. Model harus menampilkan:
- principal,
- interest rate,
- payment schedule,
- maturity,
- collateral/covenant jika digunakan,
- default status.

Bunga dan risiko harus transparan. Jangan membuat pinjaman sebagai uang gratis. Kebangkrutan dapat menyebabkan perubahan owner, restrukturisasi, pembubaran, dan pelepasan pemain/staf sesuai kontrak serta aturan kompetisi.

## 8. Salary cap

Tidak ada salary cap generik. Jika suatu kompetisi memiliki aturan khusus yang benar-benar dibundel sebagai aturan resmi, implementasi harus mengikutinya. Namun baseline saat ini tidak mengaktifkan salary cap umum.

## 9. Akuisisi

Owner/AI dapat menjual dan mengakuisisi organisasi. GM pemain tidak memiliki kontrol jual/beli organisasi. Akuisisi menyimpan histori nama, owner, prestasi, dan identitas organisasi.


---

# Dokumen: FLOWS.md

# Key User Flows

## 1. New career

1. Select active database package.
2. Choose difficulty.
3. Create GM profile and background.
4. Choose employed organization, create organization, or start unemployed.
5. Review career rules and save slot.
6. Initialize independent world state.
7. Open dashboard.

## 2. Create organization

### Stage 1: Identity
- enter organization identity,
- select country/region,
- select eligible professional league,
- select existing slot/team to replace,
- validate ownership/affiliation eligibility.

### Stage 2: Roster and staff
- assemble first team (6–10),
- assemble academy (6–10; ages 13–19),
- assign academy staff,
- assign first-team staff,
- validate registrations and initial finances,
- confirm and create save.

## 3. Promote academy player

1. Open academy.
2. Select player age 16 or older.
3. Review readiness and role fit.
4. Check first-team roster limit.
5. Check competition registration rules.
6. Confirm promotion/registration.
7. Record history and notify staff/player.

## 4. Match preparation

1. Review opponent report.
2. Select starting five and substitutes.
3. Set team philosophy.
4. Review coach preparation and draft profile.
5. Confirm.
6. Head coach AI runs draft.
7. Simulate game/series.
8. Review timeline, map, stats, ratings, and morale effects.

## 5. Scrim

1. Select date, opponent, number of games, focus.
2. Send invitation.
3. Opponent accepts or rejects based on schedule, relationship, reputation, and performance.
4. If accepted, simulate scrim.
5. Produce stats and coach evaluation.
6. Update chemistry, fatigue, and preparation.

## 6. Export selected save

1. Open save manager.
2. Select one career.
3. Choose Export.
4. Package database snapshot, metadata, and required save-specific data.
5. Compute checksum.
6. Save ZIP through Android file picker.
7. Display success path and package compatibility.

## 7. End of career

1. Finish season 60.
2. Mark career archived/read-only.
3. Disable calendar advancement and all world mutations.
4. Keep history, records, statistics, news, and Hall of Fame available.


---

# Dokumen: GDD.md

# Game Design Document (GDD)

## 1. High concept

MLBB Manager adalah simulasi manajemen esports MLBB. Pemain menjalani karier sebagai General Manager dan mengelola organisasi, roster, staf, kontrak, finansial, fasilitas, hubungan internal, serta strategi jangka panjang. Dunia berjalan secara independen: tim AI berlatih, bertanding, merekrut pemain, membangun akademi, dan mengalami perubahan organisasi.

## 2. Pilar desain

1. **Authentic esports ecosystem:** liga, turnamen, kalender, dan aturan mengikuti data resmi yang dibundel.
2. **Manager agency:** pemain mengambil keputusan GM yang bermakna, tanpa mengambil alih peran owner atau coach.
3. **Living world:** pertandingan AI vs AI dan aktivitas organisasi terus disimulasikan.
4. **Long-term consequences:** keputusan keuangan, kontrak, motivasi, dan reputasi memberi konsekuensi.
5. **Offline ownership:** data dan save tersimpan lokal, tanpa akun/cloud.
6. **Readable complexity:** sistem mendalam ditampilkan lewat dashboard, inbox, laporan, dan indikator yang mudah dipahami.

## 3. Player fantasy

Pemain membangun reputasi dari GM yang belum dikenal hingga menjadi figur manajemen esports yang dihormati. Pemain dapat mengambil alih organisasi besar, menyelamatkan organisasi yang kesulitan, membangun tim baru, mengembangkan akademi, atau mengelola tim nasional.

## 4. Core loop

1. Buka dashboard dan inbox.
2. Tinjau performa, kondisi roster, keuangan, target board, berita, dan jadwal.
3. Tentukan prioritas: roster, kontrak, latihan, scouting, scrim, staf, fasilitas, sponsor.
4. Delegasikan atau tangani sendiri aktivitas.
5. Persiapkan pertandingan: starting five, filosofi, review lawan, dan coach-led draft.
6. Simulasikan pertandingan.
7. Tinjau laporan, statistik, morale, reputasi, dan dampak finansial.
8. Lanjutkan kalender sampai milestone/season berakhir.
9. Evaluasi board dan rencanakan season berikutnya.

## 5. Mode dan career start

- **Take a Job:** pilih organisasi aktif yang tersedia.
- **Create Organization:** dua tahap, identitas/slot lalu roster/staf; organisasi menggantikan slot yang dipilih.
- **Unemployed:** mulai tanpa pekerjaan dan melamar lowongan.
- Kesulitan: Noob, Medium, Proplayer, God.
- Background GM: pilihan latar belakang yang memengaruhi reputasi awal, pengetahuan, dan jaringan. Tidak boleh memberi keunggulan yang merusak keseimbangan.

## 6. Sistem utama

- Career/GM
- Organization/ownership
- First team dan academy
- Player development
- Staff and training
- Transfers and contracts
- Scouting
- Scrims
- Tactics and draft
- Match simulation
- Competition calendar
- Finance and sponsorship
- News and social/fan sentiment
- National teams
- History, Hall of Fame, records

## 7. Progression

Progress utama berlangsung melalui:
- reputasi GM dan akses pekerjaan,
- pencapaian kompetisi,
- nilai organisasi dan kesehatan finansial,
- kualitas roster/staf,
- fasilitas dan akademi,
- sejarah dan legacy.

Tidak ada level-up linear untuk GM yang menggantikan hasil karier. Perkembangan berasal dari pengalaman, performa, jaringan, dan hasil keputusan.

## 8. Career length

Maksimum 60 season / 30 tahun. Saat season ke-60 selesai, kalender tidak dapat dilanjutkan. Pengguna tetap dapat membuka save dalam mode arsip: membaca sejarah, statistik, berita, Hall of Fame, dan rekor.

## 9. Match presentation MVP

- Match timeline teks.
- Peta animasi sederhana dengan tiga lane, jungle, turret, base, Turtle, Lord.
- Kecepatan 1X, 2X, 5X, 10X, Instant Result.
- Tidak ada kontrol live GM.
- Statistik lengkap tersedia setelah pertandingan.
- Rendering map bersifat representasi strategi dan momentum, bukan replika client MLBB.

## 10. UX principles

- Landscape-first, satu model UI.
- Dashboard padat tetapi hierarkis.
- Informasi penting tidak disembunyikan di banyak modal.
- Inbox menjadi pusat keputusan dan notifikasi.
- Setiap angka penting memiliki tooltip/penjelasan.
- Peringatan roster/finansial menjelaskan konsekuensi, bukan sekadar warna.
- Tidak ada theme switcher; desain visual tunggal.
- Animasi tidak menyediakan opsi mematikan; implementasi tetap harus menjaga frame pacing dan mengurangi animasi non-esensial pada perangkat rendah.

## 11. MVP scope

MVP yang dapat dimainkan harus mencakup:
- create/load career,
- database terbaru yang disertakan,
- organisasi dan roster,
- kontrak dan transfer dasar,
- staf dan latihan dasar,
- jadwal dan kompetisi,
- draft oleh head coach,
- simulasi match dan statistik,
- finansial inti,
- inbox/news,
- save/load/autosave/recovery,
- Bahasa Indonesia dan English.

Sistem yang terlalu luas seperti ekonomi media kompleks, animasi pertandingan lebih realistis, dan ekspansi fasilitas tingkat lanjut dapat dirilis bertahap, tetapi arsitektur domain harus menghindari hard-coding yang menghalangi ekspansi.


---

# Dokumen: INTERNAL_API.md

# Internal API — Android / Rust

## 1. Contract principles

- Version all DTOs and commands.
- Use stable IDs, never display names as primary keys.
- Commands return typed success/error values.
- Long-running jobs return job IDs and progress events.
- UI does not mutate database rows directly.
- All domain mutations are validated in Rust.

## 2. Command groups

### Career
- `career.create`
- `career.load`
- `career.archive_status`
- `career.advance_calendar`
- `career.get_summary`

### Organization
- `organization.get`
- `organization.update_policy`
- `organization.get_finance`
- `organization.get_staff`

### Squad
- `squad.get`
- `squad.set_lineup`
- `squad.promote_academy_player`
- `squad.register_player`

### Transfers
- `transfer.search`
- `transfer.propose`
- `transfer.negotiate`
- `transfer.accept`
- `transfer.reject`
- `loan.create`
- `contract.renew`

### Match
- `match.prepare`
- `match.simulate`
- `match.get_timeline`
- `match.get_statistics`
- `match.get_replay_snapshot`

### World
- `world.advance`
- `world.get_news`
- `world.get_standings`
- `world.get_history`

### Database packages
- `database.list_packages`
- `database.validate_package`
- `database.activate_package`
- `database.export_package`

### Saves
- `save.list`
- `save.create_snapshot`
- `save.export_selected`
- `save.restore`
- `save.recover`

## 3. Error model

Errors should include:
- stable error code,
- localized message key,
- user-safe explanation,
- optional field errors,
- recoverability flag.

Examples: `ROSTER_LIMIT_EXCEEDED`, `AGE_REQUIREMENT_NOT_MET`, `REGISTRATION_CLOSED`, `DATABASE_VERSION_INCOMPATIBLE`, `SAVE_CHECKSUM_FAILED`, `CAREER_ARCHIVED`.

## 4. Event notifications

Rust emits domain events such as:
- `MatchCompleted`
- `TransferCompleted`
- `ContractExpired`
- `BoardTargetChanged`
- `JobOfferReceived`
- `BankruptcyWarning`
- `CareerArchived`

Android maps them to inbox items and UI refresh signals.


---

# Dokumen: MATCH_ENGINE.md

# Match Engine Specification

## 1. Tujuan

Mensimulasikan pertandingan MLBB sebagai sistem esports management. Engine tidak mengendalikan game client MLBB dan tidak menampilkan gameplay komersial asli. Engine menghasilkan state pertandingan, event timeline, statistik, dan hasil seri.

## 2. Input

- lineup dan role,
- player attributes dan condition,
- hero proficiency,
- hero selection/ban,
- draft synergy/counter,
- team philosophy,
- coach tactical profile,
- opponent scouting,
- team chemistry,
- meta version,
- match format,
- random seed.

## 3. Match phases

Early, mid, dan late game ditentukan oleh state permainan, bukan menit tetap. State mencakup gold, objective control, map pressure, structure status, level/item progress abstrak, dan team composition.

## 4. Simulasi

Siklus internal:
1. initialize match state;
2. apply draft and lineup;
3. calculate initial matchup tendencies;
4. advance simulation ticks;
5. evaluate lane/map pressure;
6. resolve skirmish/teamfight/objective contests;
7. update gold/economy and structures;
8. trigger event generation;
9. evaluate victory condition;
10. produce player/team statistics and ratings.

Semua model memakai probabilitas berbobot atribut/kondisi/taktik. Randomness harus bounded dan reproducible melalui seed.

## 5. Ketidakpastian

Hasil bukan deterministik sederhana dari rating tertinggi. Faktor day form, execution variance, mistakes, draft surprise, adaptation, fatigue, and pressure memengaruhi hasil. Namun randomness tidak boleh mendominasi sehingga atribut/taktik tidak bermakna.

## 6. Objective dan map abstraction

Map MVP terdiri dari:
- three lanes,
- jungle regions,
- turrets,
- base,
- Turtle,
- Lord.

Representasi peta menunjukkan pergerakan dan tekanan tim secara abstrak. Tidak mereplikasi aset, peta, atau UI proprietary MLBB tanpa izin.

## 7. Statistik

Team:
- result,
- duration,
- kills/deaths/assists,
- gold/net worth,
- gold difference,
- turret/structure status,
- Turtle/Lord control,
- damage,
- objective contribution.

Player:
- K/D/A,
- gold,
- damage,
- hero,
- objective contribution,
- participation,
- performance rating.

Statistik detail per hero dan game disimpan agar career stats dapat dihitung.

## 8. Best-of series

Match engine menjalankan game individual sesuai BO format. Draft dan strategi dapat berubah di antara game. Head coach mengambil keputusan draft. GM tidak memberi instruksi live.

## 9. Speed modes

1X, 2X, 5X, 10X, Instant Result. Percepatan hanya mengubah presentasi/waktu komputasi, bukan hasil. Instant Result menjalankan simulasi yang sama tanpa animasi.

## 10. Reproducibility

Simpan engine version, ruleset version, seed, input snapshot, dan event log. Hasil dapat direplay secara deterministik untuk QA dan audit.

## 11. Performance

AI-vs-AI dapat menggunakan abstraksi statistik yang tetap konsisten dengan engine penuh. Namun keputusan produk menyatakan semua pertandingan disimulasikan penuh. Optimasi harus mempertahankan model event dan statistik yang setara, bukan mengganti dengan hasil acak atau skor langsung.


---

# Dokumen: PLAYER_AND_STAFF_SYSTEM.md

# Player and Staff System

## 1. Pemain

Setiap pemain mempunyai identitas, negara, tanggal lahir, status kewarganegaraan, role, atribut, hero pool, kontrak, riwayat, kondisi, kepribadian, dan hubungan.

### Atribut

Kelompok atribut:
- Mechanical: micro, execution, reaction, precision.
- Tactical: map awareness, rotation, decision making, objective reading.
- Teamplay: communication, coordination, adaptability.
- Mental: composure, consistency, confidence, discipline.
- Specialized: atribut khusus role dan gaya bermain.

Semua atribut memakai skala 1–100. Nilai aktual dan potensi harus terpisah. UI boleh menampilkan estimasi/scouting uncertainty.

## 2. Role dan komposisi

Role utama dan sekunder tersedia. Role sekunder memiliki penalti efektivitas. Komposisi roster bebas, tetapi sistem memberi warning saat role coverage tidak ideal. Warning bukan larangan otomatis kecuali regulasi kompetisi memerintahkan.

## 3. First team dan academy

- First team roster: 6–10.
- Academy roster: 6–10.
- Academy player age: 13–19.
- Promotion to first team: minimum age 16.
- Academy wajib mempunyai staf sendiri.
- Pemain dapat tampil untuk dua tim hanya bila regulasi kompetisi dan registration eligibility mengizinkan.
- Promosi dapat dilakukan kapan saja jika syarat usia dan registrasi terpenuhi.

## 4. Regeneration

Pool regen harus menghindari duplikasi lintas kompetisi. Target distribusi:
- 90% negara lokal liga tempat regen dihasilkan,
- 7% negara yang sudah memiliki kompetisi profesional,
- 3% negara tanpa liga profesional.

Jika pool kandidat kecil, engine menggunakan weighted fallback dan mencatat deviasi distribusi. Distribusi tidak boleh menghasilkan identitas palsu yang meniru orang nyata.

## 5. Perkembangan dan penurunan

Perkembangan dipengaruhi usia, potential, coaching, training quality, match experience, motivation, morale, fatigue, health, personality, dan environment. Penurunan dapat dipicu usia, kurang latihan, kondisi, performa, motivasi, atau cedera. Hindari kurva usia tunggal yang berlaku untuk semua pemain.

## 6. Kondisi dan kesehatan

Modelkan fatigue, morale, motivation, confidence, burnout, dan health status sebagai state terpisah. Efeknya harus terukur, dapat dijelaskan, dan tidak menghasilkan penalti ekstrem dari satu event acak.

## 7. Hero database

Hero memiliki role, difficulty, karakteristik gameplay, kekuatan early/mid/late, teamfight, objective ability, counter, synergy, dan meta fit. Nama/ikon/visual resmi hanya digunakan jika hak penggunaan tersedia. Default legal-safe dapat menggunakan nama dan aset orisinal yang tidak membingungkan pengguna sebagai aset resmi.

## 8. Retirement

Pensiun permanen. Setelah pensiun, pemain tidak dapat kembali menjadi pemain aktif. Mereka dapat beralih ke coaching, analyst, scouting, management, content/media, atau peran lain sesuai atribut dan minat.

## 9. Dual citizenship dan naturalisasi

Simpan citizenship history, residency, nationality change date, eligibility status, dan rule evidence. Eligibility dihitung oleh competition rule package resmi. Tidak boleh mengasumsikan pemain otomatis bebas slot import hanya karena mempunyai dua paspor.

## 10. Staff

Jenis staf:
- head coach,
- assistant coach,
- analyst,
- scout,
- performance coach,
- team manager,
- GM (user/AI role).

Staff memiliki skill, specialization, personality, reputation, contract, salary, workload, relationship, and performance. Academy wajib memiliki staf sendiri. Staf first team dan academy tidak boleh dianggap shared tanpa keputusan/aturan eksplisit.

## 11. Chemistry

Chemistry dipengaruhi:
- durasi bermain/berlatih bersama,
- komunikasi,
- personality compatibility,
- hubungan individu,
- hasil pertandingan,
- konflik dan penyelesaian,
- perubahan roster.

Chemistry memengaruhi koordinasi dan konsistensi, bukan menggantikan atribut individu.


---

# Dokumen: README.md

# MLBB Manager — Dokumentasi Final v1.0

**Status:** Baseline spesifikasi produk dan teknis  
**Platform target:** Android native, landscape, offline-first/offline-only  
**Core simulation:** Rust  
**Database lokal:** SQLite  
**Bahasa MVP:** Bahasa Indonesia dan English  
**Distribusi awal:** APK langsung melalui Google Drive  
**Dokumen otoritatif:** [`point.md`](point.md)

## Tujuan paket

Paket ini menjadi acuan desain, arsitektur, implementasi, pengujian, dan pengembangan MLBB Manager. Semua keputusan produk yang diketahui dari diskusi 1–186 dikonsolidasikan di sini. Detail teknis yang belum dipilih pengguna ditetapkan sebagai rekomendasi implementasi dan diberi label **Keputusan teknis** agar tidak disalahartikan sebagai keputusan produk.

## Dokumen

| Dokumen | Isi |
|---|---|
| `point.md` | Sumber kebenaran keputusan produk |
| `GDD.md` | Visi, loop permainan, fitur, aturan produk |
| `CAREER_SYSTEM.md` | Karier General Manager |
| `WORLD_SIMULATION.md` | Dunia dinamis, organisasi, sejarah |
| `COMPETITION_SYSTEM.md` | Liga, turnamen, kalender, kualifikasi |
| `PLAYER_AND_STAFF_SYSTEM.md` | Pemain, akademi, staf, perkembangan |
| `MATCH_ENGINE.md` | Simulasi pertandingan |
| `TACTICS_AND_DRAFT.md` | Filosofi, taktik, draft, delegasi |
| `FINANCIAL_SYSTEM.md` | Keuangan, sponsor, hadiah, utang |
| `DATABASE_SPECIFICATION.md` | SQLite, skema domain, migrasi |
| `DATABASE_EDITOR_SPEC.md` | Editor database Android dan desktop |
| `ANDROID_ARCHITECTURE.md` | Arsitektur Android + Rust |
| `UI_UX_SPECIFICATION.md` | Navigasi, layar, desain landscape |
| `SAVE_AND_BACKUP_SYSTEM.md` | Save, autosave, ZIP, recovery |
| `AI_SIMULATION_SPECIFICATION.md` | Agen AI dan simulasi dunia |
| `DATA_SOURCES_AND_LICENSING.md` | Data, provenance, hak penggunaan |
| `TESTING_AND_QA.md` | Strategi kualitas dan acceptance criteria |
| `ROADMAP.md` | Tahapan pengembangan |
| `ERD.md` | Relasi entitas utama |
| `INTERNAL_API.md` | Kontrak Rust–Android dan layanan internal |
| `FLOWS.md` | Alur proses utama |

## Cara membaca

1. Mulai dari `point.md`; keputusan produk di sana mengalahkan asumsi teknis di dokumen lain.
2. Gunakan GDD dan dokumen sistem sebagai spesifikasi perilaku.
3. Gunakan dokumen teknis untuk memilih implementasi yang konsisten.
4. Jika implementasi memerlukan keputusan produk baru, hentikan perubahan yang berdampak besar dan ajukan keputusan sebelum mengubah baseline.
5. Jangan mengubah aturan kompetisi atau slot tim melalui community database. Perubahan aturan kompetisi ditangani melalui update resmi game.

## Batas kepastian data lama

Jawaban 1–155 dipulihkan dari konteks percakapan dan ringkasan keputusan yang tersedia, bukan salinan verbatim seluruh transkrip. Karena itu, dokumen ini hanya mengunci keputusan yang dapat dikonfirmasi. Hal yang belum diketahui diberi label `TBD` atau rekomendasi teknis, bukan diisi sebagai jawaban pengguna.

## Prinsip produk

- Simulasi manajemen, bukan game MOBA yang dimainkan langsung.
- Pemain selalu mengendalikan peran General Manager.
- Dunia berjalan mandiri, termasuk pertandingan AI vs AI.
- Offline setelah instalasi; tidak ada akun wajib atau cloud save.
- Simulasi harus konsisten, dapat diuji, dan dapat dipulihkan.
- Real-world data dan aset hanya digunakan jika hak penggunaan dan sumbernya jelas.


---

# Dokumen: ROADMAP.md

# Roadmap

## Phase 0 — Product and technical foundation
- Lock GDD and point.md.
- Define database schema and domain IDs.
- Build Rust core crate and Android shell.
- Implement localization and landscape navigation.
- Establish automated tests and CI.

## Phase 1 — Playable management foundation
- Career creation and GM profile.
- Organization, owner, first team, academy.
- Player/staff entities and contracts.
- SQLite persistence and save slots.
- Dashboard, inbox, squad, organization screens.

## Phase 2 — Competition and match simulation
- Competition package loader.
- Calendar, fixtures, standings, bracket.
- Draft AI and coach profile.
- Match engine and timeline/map presentation.
- Match stats and career history.

## Phase 3 — Management depth
- Transfer market, loans, buyouts.
- Training, scrims, scouting, delegation.
- Finance, sponsor, debt, prize split.
- Board confidence, GM job market.

## Phase 4 — Living world
- AI organization strategy.
- World transfers and staff changes.
- Regeneration and academy pipeline.
- News, rivalries, awards, Hall of Fame.
- National teams and international events.

## Phase 5 — Database Editor and community
- Android and desktop editor.
- Package import/export and validation.
- Asset handling and provenance.
- Compatibility/versioning.

## Phase 6 — Release readiness
- 60-season simulation tests.
- Device performance optimization.
- Save recovery and migration tests.
- Localization and legal review.
- Direct APK distribution.
- Optional later Google Play release.

## Prioritization

P0: data integrity, offline functionality, career loop, match engine, save safety.  
P1: AI depth, finances, staff delegation, scouting, news.  
P2: richer visual presentation, advanced media/fan systems, editor convenience, additional languages.


---

# Dokumen: SAVE_AND_BACKUP_SYSTEM.md

# Save and Backup System

## 1. Save slots

Support multiple career slots. Each slot stores:
- save_id,
- career name,
- selected database package/version,
- engine version,
- ruleset snapshot version,
- current date/season,
- playtime,
- last saved timestamp,
- checksum,
- archive status.

## 2. Autosave triggers

- daily interval when calendar advances,
- before and after each match,
- after major transaction,
- after transfer/contract completion,
- after season transition,
- on app exit/background where lifecycle permits,
- user-selectable weekly or every two weeks.

Autosave schedule should avoid redundant writes when no state changed.

## 3. Atomic save

Use SQLite transactions and checkpointing. For package-level snapshots:
1. create temporary snapshot;
2. flush and validate;
3. compute checksum;
4. atomically rename/commit;
5. preserve previous known-good snapshot until new snapshot is verified.

## 4. Backup and restore

User can export one selected save as ZIP. Archive includes save database, metadata, required version manifest, and any save-specific custom content permitted by license. Restore validates checksum, schema, and compatibility before import.

## 5. Recovery

On startup:
- detect incomplete transaction or corrupted snapshot,
- validate latest save,
- fall back to previous known-good autosave,
- show concise recovery report,
- never silently overwrite all recovery candidates.

## 6. End-of-career archive

At season 60, mark save read-only. User can browse all history, statistics, and records. No calendar progression or world mutation.

## 7. Privacy

Save data stays local unless user explicitly exports it. No cloud sync or automatic upload.


---

# Dokumen: TACTICS_AND_DRAFT.md

# Tactics and Draft

## 1. Pembagian kendali

- GM memilih starting five dan pemain cadangan.
- GM menetapkan filosofi permainan.
- Head coach mengambil keputusan pick/ban.
- GM tidak memberikan instruksi live selama pertandingan.
- Delegasi dan otomatisasi bersifat opsional.

## 2. Filosofi permainan

Archetype utama:
- early aggression,
- late scaling,
- pick-off,
- teamfight,
- split push,
- objective control.

Filosofi adalah arahan tingkat tinggi. Coach mengubahnya menjadi prioritas draft, tempo, objective, dan adaptasi.

## 3. Coach profile

Head coach memiliki:
- draft knowledge,
- meta knowledge,
- adaptation,
- tactical preparation,
- player management,
- communication,
- preferred archetypes.

Coach tidak harus selalu memilih strategi paling populer. Kualitas keputusan dipengaruhi pengetahuan, scouting, hero pool, chemistry, dan kondisi.

## 4. Draft

Draft dilakukan sebelum setiap game. Sistem mendukung pick/ban, role fit, proficiency, counter, synergy, meta, opponent scouting, dan series adaptation. Data draft harus menyimpan urutan pick/ban dan versi ruleset.

## 5. Delegasi

GM dapat memilih:
- GM mengatur lineup, coach draft;
- GM menetapkan filosofi, coach mengatur detail;
- delegasi transfer/scouting/training/scrim kepada staf;
- otomatisasi penuh pada tugas yang diizinkan.

Delegasi memiliki batas kewenangan dan log aktivitas. GM dapat mengubah delegasi kapan saja.

## 6. Rekomendasi dan warning

UI memberi rekomendasi:
- role coverage lemah,
- hero pool sempit,
- draft terlalu mudah dibaca,
- lineup tidak cocok dengan filosofi,
- pemain fatigue tinggi,
- chemistry rendah.

Rekomendasi tidak boleh menyamar sebagai keputusan otomatis jika delegasi tidak diaktifkan.


---

# Dokumen: TESTING_AND_QA.md

# Testing and QA

## 1. Quality goals

- No save corruption or silent data loss.
- Competition rules consistently enforced.
- AI and player obey same rules.
- Deterministic reproducibility for identical seeds/inputs.
- Stable performance on low/mid/high Android devices.
- Full offline operation after installation.
- Database import cannot damage active database or saves.

## 2. Test layers

### Unit tests
Attributes, contracts, eligibility, roster limits, financial calculations, retirement, promotion age, prize split effects, and rule evaluation.

### Integration tests
Transfer transaction, loan lifecycle, match completion, season transition, save/load, database import/export, acquisition, bankruptcy.

### Simulation tests
Multi-season career runs, AI transfer windows, world generation, fixture completion, debt/bankruptcy scenarios, player development/decline, rivalries, season 60 archive.

### UI tests
Landscape layouts, navigation, touch targets, text scaling, localization, accessibility, smaller screen adaptation.

### Performance tests
Cold start, save/load, calendar advance, full season simulation, AI-vs-AI match simulation, import validation, memory pressure.

## 3. Critical acceptance criteria

- Team main roster cannot register below 6 or above 10 where rule applies.
- Academy roster 6–10.
- Academy age range 13–19.
- Promotion before age 16 is blocked.
- Academy has separate staff.
- GM selects lineup; head coach controls draft.
- No live GM tactical instruction.
- All matches produce complete result/stat record.
- Community database cannot change competition rules or slots.
- One active database package at a time.
- Export/restore works for one selected save.
- Season 60 becomes read-only.
- App works without internet after install.
- Interrupted save recovers a valid snapshot.

## 4. Data validation

Importer validates schema, duplicate IDs, missing references, age/roster constraints, prohibited rule/slot changes, asset paths, checksums, and compatibility. Failure is non-destructive.

## 5. Balance QA

Run Monte Carlo simulations across team strengths, drafts, fatigue, and tactical archetypes. Check that:
- stronger teams win more often but can lose;
- draft matters but does not dominate;
- player attributes matter;
- random variance does not overwhelm skill;
- no strategy is universally optimal;
- financial decisions have understandable consequences.

## 6. Release gates

No release until:
- all P0 bugs closed,
- save migration tested,
- offline behavior verified,
- APK install/upgrade tested,
- localization reviewed,
- performance target met on representative devices,
- legal/data provenance review completed.


---

# Dokumen: UI_UX_SPECIFICATION.md

# UI/UX Specification

## 1. Design direction

Modern esports dashboard, landscape-only, dense information similar in depth to Football Manager. One fixed visual model; no light/dark selector. Use clear typography, high contrast, restrained accent colors, and consistent data hierarchy.

## 2. Primary navigation

- Dashboard
- Inbox
- Squad
- Academy
- Tactics
- Training
- Transfers
- Scouting
- Staff
- Competitions
- Finances
- Organization
- World
- History
- Settings

## 3. Dashboard

Show:
- next fixture,
- recent results,
- roster condition,
- board confidence,
- financial status,
- active objectives,
- transfer/contract alerts,
- news highlights,
- academy prospects,
- scrim schedule.

## 4. Inbox

All important decisions arrive as actionable messages:
- job offers,
- contract negotiations,
- player requests,
- owner requests,
- sponsor offers,
- scrim invitations,
- scouting reports,
- board reviews,
- match reports.

Each message has timestamp, priority, source, actions, and expiry if relevant.

## 5. Squad

First team and academy separated. Show role, age, nationality, contract, salary, condition, morale, attributes/estimated attributes, and registration status. Warn on roster count and role imbalance.

## 6. Match preparation

Lineup selection by GM, philosophy controls, opponent analysis, and coach draft profile. Draft outcome is controlled by head coach AI. No live tactical controls during match.

## 7. Finance

Global balance, projected cash flow, wage commitments, debt, interest, sponsor income, prize distribution policy, and risk alerts. Every projection shows assumptions and period.

## 8. Competition

Calendar, standings, bracket, fixtures, registration deadline, and qualification path. Show rules and eligibility as read-only for community database users.

## 9. Information density

Use compact tables, filters, sorting, comparison panels, and contextual tooltips. Avoid forcing users through nested modal dialogs for routine tasks. Important actions require confirmation and show consequences.

## 10. Accessibility and device scaling

Landscape responsive grids, minimum touch target sizes, scalable text, keyboard/controller navigation where supported, color-independent status indicators, and layouts that remain usable on smaller Android screens.


---

# Dokumen: WORLD_SIMULATION.md

# World Simulation

## 1. Tujuan

Menciptakan ekosistem esports yang hidup tanpa memerlukan pemain mengendalikan seluruh organisasi. Semua organisasi aktif dikelola AI, memiliki tujuan, anggaran, filosofi rekrutmen, dan tingkat toleransi risiko.

## 2. Entitas dunia

- organisasi dan pemilik,
- first team dan academy,
- pemain dan staf,
- liga dan kompetisi,
- sponsor,
- fasilitas,
- negara/region,
- federasi dan tim nasional,
- berita, rivalitas, penghargaan, dan sejarah.

## 3. Profil AI organisasi

Setiap organisasi mempunyai parameter:
- transfer aggressiveness,
- youth development preference,
- superstar preference,
- financial conservatism,
- coach stability,
- academy investment,
- risk tolerance,
- domestic/import preference,
- board patience.

Parameter ini memengaruhi keputusan tetapi tidak boleh menghasilkan perilaku deterministik yang mudah dieksploitasi.

## 4. Siklus simulasi

Simulasi berjalan dalam tick kalender:
1. proses kontrak, tenggat, dan status pemain;
2. proses latihan, kondisi, perkembangan, dan morale;
3. proses scouting dan transfer;
4. proses scrim;
5. proses kompetisi dan pertandingan;
6. proses keuangan dan sponsor;
7. proses board/owner;
8. proses berita dan reputasi;
9. simpan snapshot dan event sejarah.

Tick dapat dipadatkan ketika pemain melompati hari/minggu. Hasil harus sama dengan simulasi langkah demi langkah untuk seed dan input yang sama.

## 5. Organisasi baru, akuisisi, dan pembubaran

AI dapat membentuk organisasi baru jika ada ruang ekosistem dan parameter ekonomi mendukung. Organisasi dapat diakuisisi. Nama baru boleh menggabungkan identitas lama, misalnya pola `Nama Baru + Nama Lama`, sambil mempertahankan identitas historis. Riwayat pemilik, nama, prestasi, dan roster harus dipertahankan.

GM pemain tidak dapat melakukan transaksi jual/beli organisasi. Owner/AI dapat melakukannya.

## 6. Kebangkrutan dan slot

Organisasi yang bangkrut dapat dibubarkan atau direstrukturisasi sesuai aturan dunia. Pemain/staf menjadi free agent sesuai ketentuan kontrak dan hukum/aturan kompetisi yang dibundel. Slot profesional diberikan kepada organisasi pengganti yang memenuhi syarat. Aturan afiliasi mencegah satu kepemilikan menguasai slot yang dilarang.

## 7. News center

Berita dibentuk dari event yang benar-benar terjadi:
- hasil pertandingan,
- transfer dan rumor,
- pengumuman roster,
- cedera/ketidakhadiran,
- perubahan staf,
- konflik,
- sponsor,
- keuangan,
- pemilik/akuisisi,
- penghargaan dan rekor.

Rumor harus memiliki tingkat kepercayaan dan tidak ditampilkan sebagai fakta. Artikel berita tidak boleh mengubah fakta historis.

## 8. Rivalitas

Rivalitas dapat berupa:
- permanen: berasal dari sejarah nyata yang terdokumentasi dan dikurasi;
- dinamis: berkembang karena final, pertemuan, transfer, perebutan gelar, atau konflik.

Skor rivalitas mempertimbangkan frekuensi pertemuan, kepentingan pertandingan, hasil, final, perpindahan pemain, dan intensitas komunitas. Rivalitas permanen tidak hilang hanya karena beberapa season tanpa pertemuan.

## 9. Sejarah dan Hall of Fame

Simpan event penting secara append-only:
- hasil kompetisi,
- gelar,
- penghargaan,
- rekor,
- transfer,
- pergantian nama/owner,
- karier pemain/staf/GM,
- rivalitas.

Hall of Fame memiliki kriteria yang dapat dijelaskan dan tidak hanya berdasarkan satu statistik.

## 10. Kinerja dan determinisme

Setiap event simulasi menggunakan random seed yang disimpan. Dengan seed, versi engine, input, dan urutan event yang sama, hasil harus dapat direproduksi. Ketidakpastian berasal dari distribusi terkontrol, bukan random murni tanpa dasar.


---

# Dokumen: point.md

# point.md — Sumber Kebenaran MLBB Manager

**Versi baseline:** 1.0  
**Status:** Final untuk ruang lingkup keputusan yang telah dikonfirmasi  
**Urutan prioritas:** Keputusan produk di dokumen ini > dokumen sistem > rekomendasi implementasi.

## 1. Identitas produk

- Nama: **MLBB Manager**.
- Genre: realistic esports management simulation, menggabungkan kedalaman manajemen Football Manager dengan ekosistem Mobile Legends: Bang Bang.
- Peran pemain: selalu **General Manager (GM)**.
- Platform: aplikasi Android native.
- Orientasi: landscape wajib.
- UI: satu model UI, modern esports dashboard dengan informasi padat.
- Distribusi awal: APK instalasi langsung melalui Google Drive. Google Play dapat dipertimbangkan setelahnya.
- Harga: gratis; tidak ada monetisasi.
- Bahasa MVP: Bahasa Indonesia dan English. Arsitektur harus memungkinkan penambahan bahasa.
- Operasi: offline sepenuhnya setelah instalasi. Tidak memerlukan akun. Tidak ada cloud save.
- Penyimpanan: lokal pada perangkat.

## 2. Database dan lisensi

- New career menggunakan database season terbaru yang tersedia dalam rilis game.
- Hanya tim dan pemain aktif yang dapat dipilih sebagai entitas aktif pada awal career.
- Organisasi bubar dan pemain pensiun tetap tersedia dalam sejarah.
- Cakupan sejarah dimulai dari sejarah kompetitif MLBB paling awal yang datanya dapat diverifikasi.
- Database komunitas dapat diimpor.
- Satu database aktif pada satu waktu; pengguna boleh menyimpan beberapa file database dan menggantinya.
- Community database boleh mengubah nama, atribut, organisasi, pemain, staf, kompetisi non-rule content, hero, dan data terkait.
- Community database **tidak boleh mengubah aturan kompetisi atau slot tim**.
- Aturan kompetisi dan slot dikirim melalui update resmi game.
- Logo, foto, nama, dan aset pihak ketiga tunduk pada hak cipta, merek dagang, lisensi, dan ketentuan pemiliknya.

## 3. Organisasi dan tim

- Setiap organisasi memiliki tim utama dan akademi.
- Tim utama: roster 6–10 pemain.
- Akademi: roster 6–10 pemain.
- Usia akademi: 13–19 tahun.
- Promosi dari akademi ke tim utama hanya mulai usia 16 tahun.
- Akademi wajib memiliki staf sendiri.
- Komposisi role tim utama tetap dapat dipilih bebas, tetapi game memberi peringatan jika tidak ideal.
- Organisasi dapat memiliki owner, GM, staf, fasilitas, sponsor, keuangan, sejarah, rivalitas, dan reputasi.
- Organisasi dapat muncul secara dinamis, diakuisisi, dijual, mengalami krisis, atau bubar.
- GM pemain tidak dapat menjual atau mengakuisisi organisasi.
- Owner dan AI dapat menjual/mengakuisisi organisasi.
- Pembuatan organisasi pemain memiliki dua tahap: (1) identitas, liga, slot yang digantikan; (2) roster dan staf.
- Akuisisi dapat mempertahankan atau mengganti GM.

## 4. Karier GM

- Pemain selalu menjadi GM; tidak ada career path sebagai owner atau coach.
- Career start dapat berupa bergabung dengan organisasi, membuat organisasi, atau memulai tanpa pekerjaan.
- GM memiliki usia, kewarganegaraan, latar belakang, kontrak, gaji, bonus, dan reputasi.
- Reputasi GM berbeda menurut region dan level kompetisi.
- GM dapat melamar pekerjaan, menerima beberapa tawaran, memilih tawaran, pindah organisasi, mengundurkan diri, dan dipecat.
- GM dapat menerima tawaran melatih tim nasional.
- Empat tingkat kesulitan: Noob, Medium, Proplayer, God.
- GM menentukan keputusan transfer sendiri; delegasi ke staf untuk tugas operasional bersifat opsional.
- Board/owner menetapkan target dan dapat mengubah target di tengah season.
- Kinerja buruk, target gagal, masalah finansial, dan konflik dapat memicu pemecatan.

## 5. Roster, kontrak, transfer

- Transfer window mengikuti regulasi resmi kompetisi/season yang ada di database resmi.
- Kontrak umumnya 1–6 season.
- Buyout clause dapat dinegosiasikan.
- Loan mendukung fee, wage sharing, durasi, opsi pembelian, dan larangan bermain melawan parent club jika aturan kontrak/kompetisi menetapkannya.
- Free agent, transfer permanen, loan, negosiasi, perpanjangan, dan penolakan pihak terkait didukung.
- Pemain akademi dapat dipromosikan kapan saja setelah memenuhi usia minimum dan regulasi pendaftaran.
- Pemain akademi dapat tampil di dua tim hanya jika regulasi kompetisi mengizinkan.
- Dual citizenship/naturalisasi mengikuti aturan negara dan kompetisi yang berlaku.

## 6. Staf, latihan, scrim

- Staf memiliki spesialisasi, atribut, kepribadian, reputasi, kontrak, dan performa.
- Coach, assistant coach, analyst, scout, performance coach, team manager, dan fungsi terkait tersedia.
- GM boleh mengatur program latihan atau menyerahkannya kepada coach.
- Scrim dapat diatur berdasarkan lawan, jumlah game, fokus, dan waktu.
- Tim yang diundang dapat menolak scrim.
- Tim dengan performa buruk atau reputasi scrim rendah lebih sulit memperoleh lawan.
- Chemistry dipengaruhi waktu bersama, komunikasi, kepribadian, hasil, dan hubungan.

## 7. Kendali pertandingan

- GM memilih starting five dan pemain cadangan.
- Head coach mengambil keputusan draft pick/ban.
- GM menetapkan filosofi permainan tim; coach menerjemahkan filosofi menjadi strategi dan draft.
- Tidak ada instruksi live dari GM selama pertandingan.
- Kecepatan simulasi: 1X, 2X, 5X, 10X, Instant Result.
- Semua pertandingan disimulasikan, termasuk pertandingan AI vs AI.
- Hasil ditentukan oleh simulasi berbasis kemampuan dan keadaan, dengan unsur ketidakpastian yang terkontrol.
- MVP menampilkan timeline teks dan peta animasi sederhana dengan tiga lane, jungle, turret, base, Turtle, dan Lord.
- Presentasi visual pertandingan lebih lengkap dapat menjadi pengembangan lanjutan.

## 8. Pemain dan perkembangan

- Atribut pemain meliputi mekanik, taktik, teamplay, mental, dan spesialisasi, skala 1–100.
- Role sekunder diperbolehkan dengan efektivitas lebih rendah daripada role utama.
- Pemain mempunyai hero pool, proficiency, kepribadian, motivasi, morale, confidence, fatigue, burnout, dan kondisi kesehatan.
- Atribut dapat meningkat dan menurun karena usia, latihan, kondisi, performa, motivasi, dan faktor karier.
- Pensiun bersifat permanen.
- Pensiunan dapat beralih ke karier staf/media jika memenuhi syarat.
- Regen berasal dari akademi, komunitas, semi-pro, dan jalur pengembangan lain.
- Distribusi asal regen: 90% lokal, 7% negara yang sudah memiliki kompetisi profesional, 3% negara tanpa liga profesional. Distribusi harus diimplementasikan tanpa menggandakan pemain pada pool global.

## 9. Kompetisi dan kalender

- Cakupan kompetisi profesional lintas region dan internasional.
- Format kompetisi mengikuti konfigurasi resmi yang dibundel pada versi game.
- Perubahan format real-world tidak mengubah save otomatis; perubahan ditangani dalam update game berikutnya.
- Tidak ada promosi/degradasi.
- Slot kompetisi mengikuti jumlah yang ditetapkan database resmi.
- Pengganti slot organisasi bubar harus memenuhi eligibility dan aturan afiliasi organisasi.
- Kompetisi komunitas/semi-pro disimulasikan untuk pengembangan pemain muda, bukan jalur kualifikasi regional.
- Tim nasional dan kompetisi nasional tersedia.
- Kalender global mengikuti struktur kompetisi yang dibundel.

## 10. Dunia dan sejarah

- AI mengelola tim lain secara mandiri.
- AI dapat transfer pemain, mengubah staf, mengelola keuangan, membangun akademi, dan mengambil keputusan organisasi.
- Dunia memiliki news center dinamis.
- Rivalitas dapat bersifat dinamis atau permanen berdasarkan sejarah yang tervalidasi.
- Sistem Hall of Fame dan rekor global tersedia.
- Setiap save mempunyai sejarah independen.
- Maksimum career: 30 tahun / 60 season.
- Pada season 60 kalender berhenti. Save tetap dapat dibuka untuk melihat sejarah, tetapi karier tidak dapat dilanjutkan.

## 11. Keuangan

- Seluruh nilai menggunakan USD.
- Satu global budget organisasi; tidak ada budget terpisah sebagai sistem utama.
- Tidak ada salary cap generik.
- Keuangan meliputi gaji, transfer, sponsor, hadiah, merchandise, fasilitas, akademi, operasional, utang, pinjaman, dan bunga.
- Hadiah turnamen masuk ke organisasi terlebih dahulu.
- Organisasi menetapkan persentase pembagian hadiah kepada pemain dan staf pada awal season.
- Persentase rendah dapat menurunkan motivasi; persentase terlalu tinggi dapat memicu over-motivation dan efek negatif.
- Organisasi dapat bangkrut.
- Sponsor dapat diperpanjang, dinegosiasikan, atau dihentikan.

## 12. Teknologi dan penyimpanan

- Android native UI + Rust simulation core.
- SQLite sebagai database lokal utama.
- Android 10+.
- Target perangkat low/mid/high dengan profil performa.
- Offline after install.
- Database Editor terpisah, tersedia Android dan desktop.
- Database Editor dapat mengubah seluruh konten database kecuali aturan kompetisi dan slot tim.
- Save slots jamak; autosave harian, sebelum/sesudah pertandingan, transaksi penting, saat keluar, serta opsi mingguan/dua mingguan.
- Ekspor/restore satu save tertentu sebagai ZIP.
- Checksum, atomic save, journal, dan recovery wajib.
- Aset dan historical database dapat dipisah untuk mengoptimalkan ukuran instalasi.
- Detail implementasi teknis dapat ditetapkan developer selama tidak melanggar keputusan produk.

## 13. Prioritas konflik

Jika ada konflik:
1. Keselamatan, hukum, dan lisensi.
2. Keputusan produk dalam dokumen ini.
3. Spesifikasi sistem.
4. Detail implementasi.
5. Kenyamanan atau preferensi implementasi.

## 14. Perubahan spesifikasi

Setiap perubahan harus:
- mencatat ID keputusan,
- menyebut alasan dan dampak,
- memperbarui dokumen terkait,
- menjaga kompatibilitas save atau menyediakan migrasi,
- tidak mengubah slot/aturan kompetisi melalui mod komunitas.
