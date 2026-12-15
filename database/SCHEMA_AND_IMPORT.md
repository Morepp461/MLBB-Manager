# Database schema and package import — Stage 2

## Runtime and versioning
- SQLite database: `mlbb_manager.db`, schema version **2**.
- Foreign keys are enabled on every connection; WAL is enabled for normal local operation.
- All schema changes are idempotent and run through `SQLiteOpenHelper.onUpgrade` inside Android's upgrade transaction.
- Stage 1 `careers` rows are retained during the version 1 → 2 migration.
- Downgrades are rejected. A future destructive migration must first add a verified backup/recovery path.

## Layers
The current local file contains distinct table groups for reference/world content, database package provenance, competition definitions, and career metadata/events. Large artwork is intentionally not stored as SQLite BLOBs.

## Entity coverage
Reference data: regions, countries, languages, game roles, data sources, packages.
World entities: organizations, owners, ownership history, teams, players, citizenships, attributes, hero proficiency/catalogue, staff, staff attributes and team assignments.
Competition data: competitions, immutable rules snapshots, competition seasons, stages and fixtures.
Career-ready relational data: roster registrations, contracts, transfers, loans, careers and career event log.
Operational: import history and query indexes.

All stable game entities use caller-supplied text IDs (UUID/ULID-compatible). Attributes and proficiency are constrained to 1–100. Roster size remains a domain rule of 6–10 and is validated in Rust; age and promotion rules remain in the domain layer and later career/roster services.

## Community package format (content schema 1)
A UTF-8 JSON document has a `manifest` object containing `package_id`, semantic `version`, `content_schema_version`, `min_game_version`, `license_id`, `source_name`, and optional `source_url`, `attribution`, `author`, `max_game_version`.

Supported record arrays: `organizations`, `owners`, `ownership_history`, `teams`, `players`, `player_citizenships`, `player_attributes`, `heroes`, `player_hero_proficiency`, `staff`, `staff_attributes`, `sponsors`, and `competitions`. Each record has a stable `id`; required fields are checked before insertion. Foreign keys and SQL CHECK constraints provide a second validation layer. A package is limited to 20 MiB and 50,000 rows per entity. The importer validates game-version compatibility, records SHA-256 in import history, and leaves imported packages inactive until the user explicitly activates one. Only one package can be active at a time.

Import is atomic: malformed, incompatible, duplicate, or relationally invalid content rolls back the package metadata and every inserted record. Importer never updates existing records silently. It explicitly rejects `competition_rules`, `team_slots`, and `slot_configuration`. The official game update path alone owns competition rules and team-slot counts. Activating a successfully imported package is transactional and switches the active package only after the target package is found.

## Initial legal seed
The bundled seed is a deliberately limited reference taxonomy: six broad regions, 22 country references, seven language tags, and five generic MOBA role labels. It includes no real esports organization/player/staff roster, tournament marks, hero artwork, portrait, logo, or third-party branding. The seed is original generic reference content and is declared CC0-1.0 by this project. It is not represented as a licensed MPL/MLBB historical database. Real-world competition and identity packs require a source and redistribution-rights review before bundling.

Country naming and geographic grouping were cross-checked against the United Nations Statistics Division M49 standard: https://unstats.un.org/unsd/methodology/M49 . M49 explains that country/area names are short forms for statistical use and geographic groupings are statistical classifications, not political-affiliation assertions. ISO alpha-2 identifiers are used as internal keys for the selected seed entries.

## Query indexes
Indexes cover active player/role, player country, organization country, team organization/activity, contract expiry, fixture schedule/status, roster competition/team, transfer completion and career-event chronology. Future high-volume match-stat tables belong to the match-engine stage, not this foundational schema.
