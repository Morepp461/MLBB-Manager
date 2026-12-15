# Database schema and package import — Stages 2–3

## Runtime and migration history

- SQLite database: `mlbb_manager.db`, schema/data migration version **4**.
- Foreign keys are enabled on every connection; WAL is enabled for normal local operation.
- Version 1 → 2 creates the world schema and preserves Stage 1 `careers` rows.
- Version 2 → 3 adds the bundled 2026 competition catalog, MSC historical records, and the MPL Indonesia Season 18 roster package.
- Version 3 → 4 adds GM career/organization state, owner profiles, organization branding/startup capital, reputation by region/tier, and manager contract terms/settlements.
- Downgrades are rejected. Future destructive migrations must add a verified backup/recovery path first.
- Migration history records versions 2, 3 and 4. Seed inserts are idempotent and use stable IDs.

## Layers and entity coverage

Reference data: regions, countries, languages, game roles, data sources and packages.

World entities: organizations, owners, ownership history, first-team/academy teams, players, citizenships, attributes, hero proficiency/catalogue, staff, staff attributes and team assignments.

Competition data: competition definitions, immutable rule snapshots, competition seasons, stages, fixtures, roster registrations and historical awards.

Career-ready relational data: careers, career events, contracts, transfers, loans, manager profiles/contracts, job offers and applications, career context, reputation, boards, official slot replacement history, owner profiles, branding, startup capital, and GM contract settlements.

Operational data: sponsorship, finance, facilities, training, scrims, news, rivalries, Hall of Fame, records, save metadata, event log, import history and migration history.

Stable game entities use caller-supplied text IDs (UUID/ULID-compatible). Player/staff attributes and hero proficiency are constrained to 1–100. Team roster size remains a domain rule of 6–10; academy ages and promotion age are validated in Rust. Aggregate roster validation is not delegated to a SQLite row CHECK because it spans multiple registration rows.

## Community package format (content schema 1)

A UTF-8 JSON document has a `manifest` object containing `package_id`, semantic `version`, `content_schema_version`, `min_game_version`, `license_id`, `source_name`, and optional `source_url`, `attribution`, `author`, `max_game_version`.

Supported record arrays: `organizations`, `owners`, `ownership_history`, `teams`, `players`, `player_citizenships`, `player_attributes`, `heroes`, `player_hero_proficiency`, `staff`, `staff_attributes`, `team_staff`, `roster_registrations`, `sponsors`, and `competitions`.

Required fields and stable IDs are validated before insertion. Foreign keys and SQL CHECK constraints provide a second validation layer. A package is limited to 20 MiB and 50,000 rows per entity. The importer validates game-version compatibility, enforces 6–10 active player registrations per team and season whenever a roster is supplied, records SHA-256 in import history, and leaves user-imported packages inactive until explicit activation. Only one package can be active at a time.

Import is atomic: malformed, incompatible, duplicate, or relationally invalid content rolls back package metadata and every inserted record. Importer never updates existing records silently. It explicitly rejects `competition_rules`, `team_slots`, and `slot_configuration`. Official game updates alone own competition rules and team-slot counts. Package activation is transactional.

## Bundled legal reference seed

The original reference taxonomy contains six broad geographic regions plus International, 23 country references, seven language tags and five generic MLBB role labels. Country naming/grouping is checked against the United Nations Statistics Division M49 standard: https://unstats.un.org/unsd/methodology/M49 . ISO alpha-2 identifiers are used as internal keys. The generic taxonomy is original project data and declared CC0-1.0.

No third-party logo, portrait, hero artwork, tournament mark or other media is bundled.

## Bundled competitive data snapshot

### MPL Indonesia Season 18 (2026)

The text-only roster snapshot includes:
- 9 organization records and 9 first-team records;
- 64 player profiles and 21 staff profiles;
- 64 season roster registrations and 21 staff assignments;
- team/organization IDs, role labels and source provenance.

The snapshot uses the roster information published for MPL Indonesia Season 18. Player nationality, birth dates, individual attribute ratings, contract values and owner identities are left unset where the source does not verify them. Inactive, transferred and loaned-out players are not falsely registered as active first-team participants. The seed contains no player images or team logos. Academy teams are not pre-seeded from a one-player transfer record; Stage 4 creates an academy roster only when a verified 6–10 player roster is available.

Source attribution and reuse terms are recorded in the package manifest and data-source row:
- Liquipedia Mobile Legends Wiki, MPL Indonesia Season 18, textual content under CC BY-SA 3.0: https://liquipedia.net/mobilelegends/MPL/Indonesia/Season_18
- Cross-reference: Thoriq Az Zuhri Yunus, SKOR.id, “Daftar Roster Lengkap Semua Tim MPL Indonesia Season 18”, 18 September 2026: https://skor.id/posts/774673/daftar-roster-lengkap-semua-tim-mpl-indonesia-season-18

The derivative roster dataset is CC BY-SA 3.0 and must retain attribution and compatible share-alike terms.

### 2026 competition catalog

Metadata records cover MPL Indonesia S18, MPL Philippines S18, MPL Malaysia S18, MPL Cambodia S11, MCT Southeast Asia 2026, MCT Americas 2026 Split 2, MTC Türkiye Season 8, and M8 World Championship 2026. Dates and stage labels are catalog metadata only.

### Historical international record

The bundled MSC series archive begins at the first official MLBB major, MSC 2017, and records annual editions through MSC 2026. It includes 2017–2019 Southeast Asia Cup, 2020 cancellation, and 2021–2026 editions, with verified champion and runner-up award records for completed years. Historical teams are marked inactive; these records are for career history and not selectable active teams.

Historical textual facts are reused from Liquipedia Mobile Legends Wiki under CC BY-SA 3.0: https://liquipedia.net/mobilelegends/MSC . The 2025 champion is cross-checked against Moonton’s official announcement: https://en.moonton.com/news/227.html . The 2026 champion is cross-checked against the Esports World Cup official event page: https://ewc-web.prod.esf-systems.com/en/competitions/2026/mlbb . No images or media are included.

### Competition-rule boundary

Competition seasons and stages can be present as historical/catalog metadata before their full rule configuration is available. Their rule snapshots are explicitly marked `is_official=0`, with `metadata_only=true` and `simulation_ready=false`. They must not be used to simulate competition formats. Stage 5 must load and validate the official format/rules before competition simulation is enabled. Community packages cannot modify these rule snapshots or team slots.

## Query indexes

Indexes cover active player/role, player country, organization country, team organization/activity, contract expiry, fixture schedule/status, roster competition/team, transfer completion, career-event chronology, staff specialization, sponsorship status, finance chronology, news chronology, job offers, scrim schedule and record values.

Future high-volume match-stat tables belong to the match-engine stage, not this foundational schema.

## Stage 3 migration details — version 4

Version 4 is additive and idempotent. It preserves the Stage 2 world catalog and adds:
- Career context, employment state, GM primary-language profiles, owner/board state, and board target history.
- GM reputation keyed by region and competition tier, plus specialist attributes.
- Official competition slot records and career-scoped replacement history. The community importer continues to reject these records.
- Owner personality, custom organization logo URI, and initial-capital setup profiles.
- First-team/academy creation plans, including independent roster capacity targets and staff plans.
- Job-offer contract terms and active GM contract terms (season duration, annual salary, signing/performance bonuses, dismissal compensation).
- Dismissal-compensation settlement history.

Active GM contracts use a null end timestamp until a season or board event ends the appointment. Contract duration is stored in seasons so the calendar engine can apply expiry at the correct boundary. Stage 3 records initial capital and bonus terms; the later finance/world-simulation stage applies capital to the live ledger and evaluates bonus payouts.

Actual player registrations and staff assignments remain Stage 4. Official slot definitions are not fabricated or accepted from community packages; until a verified official rules/slot dataset is loaded, the organization wizard displays an explicit empty state.
