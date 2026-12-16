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


## Stage 7 implementation

- save_slots tracks the active career save, game date, season, engine/ruleset versions and archive state. save_catalog retains the user's separate career entries.
- save_snapshots stores career-isolated snapshots with SHA-256 verification and deduplication. A world baseline is retained so starting a new career can reset the simulated world without deleting existing career archives.
- Autosave is invoked after supported match, finance, transfer, retirement, world-tick and major career operations. The configurable weekly/biweekly schedule uses the in-game calendar; unchanged state does not create redundant snapshots.
- The app performs a recovery check at startup and on background/stop lifecycle. Recovery verifies snapshots and falls back to a previous known-good snapshot instead of silently replacing every candidate.
- A selected career can be exported as a ZIP containing manifest.json and save.json. Restore validates format, schema compatibility (v13–v17), career/save-slot identity and SHA-256 before a transaction replaces the target save state.
- Season 60 marks the career archived/read-only. History, records and statistics remain browsable, while world ticks and calendar progression are rejected.

The archive remains local by default. Export is an explicit user action; no cloud upload or sync is performed.
