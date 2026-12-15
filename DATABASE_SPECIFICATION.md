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
