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
## Stage 3 implementation baseline (schema v4)

Schema version 4 layers GM career and organization management onto the completed Stage 2 version 3 world database. The migration is idempotent, preserves v3 world/seed rows, records migration history version 4, and upgrades PRAGMA user_version to 4.

Stage 3 adds career-specific employment/context and board state; structured GM global, per-region, and per-competition-tier reputation; specialist ratings; official competition-slot definitions and career-scoped slot replacement history; owner personality and organization branding/startup-capital profiles; organization creation plans; job applications/offers; GM contract terms and dismissal settlements.

GM contract terms store duration in seasons, annual salary, signing bonus, performance bonus, and dismissal compensation. Active contracts remain open until a season/board event ends them. Dismissal writes a settlement record; resignation does not. Organization creation persists first-team and academy shells, 6–10 roster capacity targets, separate staff plans, owner, board, optional local logo URI, and initial capital. Actual roster registrations and staff appointments remain Stage 4.

Official slot selection requires an active competition and an active slot joined to an official (is_official=1) rule snapshot with matching competition and rules version. The source hash must be a 64-character SHA-256 hex string and slot country/region eligibility must pass. Community package import cannot create or alter official rule snapshots or slots. The Stage 2 seed intentionally contains no active official slot data, so the creation flow presents an empty state until verified official data is loaded.


## Stage 4 implementation baseline (schema v5)

Schema version 5 adds the player/roster/staff/development layer without changing competition rule snapshots or Stage 3 career state. The additive, idempotent migration creates active team roster memberships (including a one-time projection from existing active database registrations), player development profiles, contract term status, staff contract terms, scouting reports, training plans/sessions, scrim sessions, team chemistry/events, contract negotiations, transfer negotiations, and secondary-role effectiveness. It adds indexes for active roster lookup, scouting, training, and scrim history.

The Android PlayerManagementStore provides career-scoped team/roster queries, player creation and signing, academy age validation (13–19), promotion from age 16, release, role-coverage warnings, staff hiring and separate team assignments, scouting estimates, training/recovery, scrim lifecycle, contract offers/acceptance/rejection/renewal, permanent transfers, incoming loans, and loan return. Multi-row state transitions use SQLite transactions. Rust domain functions provide bounded validation and deterministic training/fatigue/scouting/chemistry deltas, with validated Kotlin fallback behavior when JNI is unavailable.

Roster target is 6–10 for both teams. Signing is capped at 10; the UI reports when the roster is below six and warns for missing role coverage while it is being assembled. Academy registrations reject ages outside 13–19; promotion rejects ages below 16. First-team and academy staff assignments are separate team-scoped records. This layer does not yet execute the competition lineup/draft loop; those dependencies belong to Stage 5/6.


Lineup management is persisted in team_lineup_members. Each active first team can store exactly five unique starters mapped to EXP/Jungle/Mid/Gold/Roam slots, plus up to five optional substitutes. A player must belong to that team's active roster and have the selected primary or secondary role. Releasing, transferring, or loaning a player removes the stale lineup assignment in the same transaction. The GM selects the lineup; coach draft decisions remain in Stage 6.

Secondary roles are explicitly assigned per player with an effectiveness penalty (1–40). Role coverage warnings and lineup validation recognize both primary and secondary roles. The first-team lineup stores five unique starters for the five game roles and up to five optional role-specific substitutes; stale entries are removed when a player is released, transferred, or loaned out.


## Stage 4 schema v6 — lifecycle integrity

Schema v6 is an additive migration on top of Stage 4 schema v5. It adds `loans.returned_at` so a returned loan retains its original scheduled `ends_at` and gains a separate actual return timestamp. It also adds `staff_contract_terms.terminated_at` to preserve the original contract end date while recording early termination. Supporting indexes cover active loan and staff-contract lookups. The migration is idempotent and records migration history version 6.


## Stage 4 data migration — schema v7

Schema v7 retains the Stage 4 v6 domain schema and adds the bundled global MPL roster content through an idempotent seed migration. Existing v6 databases receive the same competition metadata and supplemental roster package as fresh installations; existing career data, roster memberships, contracts, loans and staff lifecycle records are preserved.

The 2026 bundled world dataset now contains 67 organizations/teams, 359 player records, 359 season roster registrations, 21 staff records, 12 competition records and 20 competition-season records. The six active MPL regions are represented by:
- Indonesia: 9 teams, MPL ID Season 18.
- Philippines: 8 teams, MPL PH Season 18.
- Malaysia: 8 teams, MPL MY Season 18.
- Cambodia: 10 teams, MPL KH Season 11.
- Singapore: 10 teams, MPL SG Season 12.
- MENA: 8 teams, MPL MENA Season 10.

The supplemental package is a text-only CC BY-SA 3.0 derivative with attribution in its manifest. A dedicated `REFERENCE_SNAPSHOT` validation mode accepts five-player professional roster snapshots while retaining the 10-player upper bound. This is restricted to bundled factual reference packages. Career-created and career-managed rosters continue to require 6–10 players through the career domain validation.


## Stage 4 data migration — schema v8

Schema v8 is an additive, idempotent content migration layered on the v7 database. It preserves existing career, organization, player, roster, staff, contract, loan and history rows. The bundled `community.development-leagues-2026` package adds three verified development competitions and their latest 2026 season snapshots:

- MDL Indonesia Season 13: 16 teams, 116 player roster records.
- MDL Philippines Season 8: 12 teams, 83 player roster records.
- MDL + MAL combined: 40 teams, 297 player records/season registrations, 49 staff records and 49 team-staff assignments.
- Seventeen MPL-affiliated academy teams reuse their parent MPL organization identity; 23 independent organizations are added.
- Competition, season and stage metadata is seeded separately from the community roster package. Rule snapshots remain non-official and metadata-only until Stage 5 verifies the official format.

The package uses CC BY-SA 3.0 with source URLs and attribution in its manifest. Only published names, roles and named staff assignments are included. Unknown attributes, ages, salaries, contracts and staff identities are omitted. The `REFERENCE_SNAPSHOT` mode is restricted to factual roster imports and does not weaken the career roster requirement of 6–10 players.


## Stage 4 data migration — schema v9

Schema v9 is an additive, idempotent migration that imports the supplemental global MPL staff package without rebuilding or replacing existing roster, career or contract data. It adds 94 named staff records and 94 team-staff assignments across 43 of the 44 supplemental MPL teams. Together with the existing MPL Indonesia and development-league staff data, the factual roster snapshot contains 164 named staff records and 164 team-staff assignments. Schema v10 adds 24 separate fictional unassigned staff, bringing the total staff entity count to 188 while retaining 164 factual team-staff assignments.

EverGarden has no verifiable named staff in the consulted season source and therefore has no staff assignment. The staff package is marked `FACTUAL_REFERENCE`; this is a factual-data provenance marker, not an open redistribution license. Third-party redistribution remains subject to legal review. The database migration itself is independent of that external redistribution review.

Schema v9 preserves the one-active-package invariant. The MPL staff and development-league packages are imported as data content; the active package remains the original base package unless the user explicitly activates another package.


The development data also includes MLBB Academy League Malaysia Season 6. Its roster snapshot contains the 12 published main-stage participants, including published main/substitute/DNP entries, not the full 16-team tournament and qualifier field. The competition catalog uses a separate `mal-my-s6-2026` season ID.


Development staff coverage is 49 named assignments across 36 of 40 teams. Four independent development teams (Kagendra, Cosmic Frogs, Pabz Esports and On Point Esports) have intentional vacant staff positions because no names are verified in the consulted sources. These vacancies are accepted and can be filled during a career from the fictional staff candidate pool. All 17 MPL-affiliated academy teams have separate staff assignments.


## Stage 4 data migration — schema v10

Schema v10 is an additive content migration for the fictional free-agent and staff candidate pools. It adds 40 original fictional players and 24 original fictional staff, all marked `is_fictional=1`. The players are unattached free agents with no roster registration or active team membership. The staff are unassigned candidates with no team appointment. Country codes and player primary citizenship records are explicit for Indonesia, Philippines, Malaysia, Singapore, Cambodia, Thailand, Egypt and Saudi Arabia. The package is original CC0-1.0 content and does not claim to represent real people.

The migration is idempotent, runs for fresh installs and upgrades from schema v9, preserves existing career/save rows, and rebuilds Stage 4 derived player profiles through the idempotent schema ensure path. Missing factual staff names are treated as vacant positions, not as data corruption or fabricated appointments. Career-time hiring can fill vacancies using the fictional staff pool. The world database now contains 695 player entities (655 factual season registrations plus 40 fictional free agents), 188 staff entities (164 factual staff plus 24 fictional candidates), and 164 factual team-staff assignments.


## Stage 7 data migration — schema v13–v17

The Stage 7 branch advances the database from the Stage 6 v12 baseline to schema v17 through additive, idempotent migrations. Existing career, organization, player, roster, staff, competition and match rows are preserved.

- **v13 — World simulation and economy:** organization AI profiles, world ticks, finance ledger, organization debt and payment history, sponsor deals/settlements, financial status, world news, rivalries, history events, awards, Hall of Fame, records, player retirement, media profiles, regeneration logs and initial save/editor metadata.
- **v14 — Career lifecycle refinements:** save-slot lifecycle, retirement and world lifecycle refinements.
- **v15 — Isolated career saves:** persistent save catalog, per-career snapshots and world-baseline metadata so multiple careers can restore independently without deleting other save archives.
- **v16 — Editor provenance:** package provenance and package ownership for facilities and historical content.
- **v17 — Season prize splits:** configurable player/staff prize shares, immutable season-locked splits and prize distribution events.

GameDatabase.DATABASE_VERSION is 17. Fresh installs and upgrades use the same Stage 7 schema ensure path. Migration regression tests cover legacy v16 facility metadata and preservation of the seeded 2026 world data. The bundled MDL Indonesia fixture remains 16 teams, matching the source dataset and its documented Stage 4 snapshot.
