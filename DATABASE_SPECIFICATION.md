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


## Stage 2 implementation baseline (schema v2)

The implemented Android SQLite schema is defined by `GameDatabase` and is version 2. It preserves Stage 1 career rows when upgrading v1 to v2. Foreign keys and WAL are enabled; DDL is idempotent and upgrades are transactional through SQLiteOpenHelper. The schema includes provenance/package metadata; region/country/language/role references; organizations, owners, ownership history, teams, players, citizenships, attributes, hero proficiency/catalogue, staff and staff assignments; competitions and immutable rule snapshots; seasons, stages, fixtures; roster registrations, contracts, transfers and player loans; sponsor contracts, finance accounts/transactions/loan agreements, facilities, training plans/sessions, scrims, GM profiles/contracts/job offers/applications, news, rivalries, awards, Hall of Fame, records, save metadata, event log, migration history and import history.

Community package content schema 1 is JSON with a required provenance manifest and stable record IDs. The importer is size-limited, validates identifiers/versions/license metadata, writes in one transaction, records SHA-256, and rejects competition-rule or team-slot payloads. Supported arrays are organizations, teams, players, heroes, staff and competitions. No community package can alter competition rule snapshots or slot counts.
## Stage 3 implementation baseline (schema v3)

Schema version 3 adds career-specific context and employment status, structured GM reputation/specialist ratings, career organization board state, official competition slot definitions, immutable-rule-linked slot replacement records, board target history, and two-step organization creation planning. The migration is idempotent, preserves all v2 rows, records migration history version 3, and upgrades PRAGMA user_version to 3. Official slot selection must resolve to an active slot joined to an official (is_official=1) competition rule snapshot with matching competition and rules version. Community package import remains unable to create or alter official slot/rule data.

