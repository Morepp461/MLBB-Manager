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

## Stage 3 acceptance coverage

- Career start supports Take a Job, Create Organization, and Unemployed with required GM name, birth date, nationality, background, and difficulty validation.
- Global, home-region, and competition-tier reputation plus specialist strengths persist; regional and tier values can be updated independently.
- Direct employment and accepted offers create active GM contracts with salary, 1–6 season duration, signing/performance bonuses, and dismissal compensation.
- Multiple pending offers can coexist; accepting one closes competing offers. Duplicate active applications to the same organization are rejected.
- Resignation closes an active contract without dismissal compensation; dismissal closes it and records the contractual settlement.
- Organization setup stores a custom local logo reference, independent organization country, owner/personality, starting capital, board target, and first-team/academy shells.
- First-team and academy roster capacity targets both enforce 6–10; separate staff plans are required. Actual registrations/appointments are deferred to Stage 4.
- Official slot replacement requires an active competition, matching official rule snapshot/version, valid SHA-256 source hash, and satisfied country/region eligibility. Slot replacement is career-scoped and does not mutate base rules.
- Board target revisions retain history and accept the actual season number.
- Version 3 → 4 migration preserves Stage 2 world/seed rows and creates the Stage 3 career schema.
- UI and database validation agree on required identity, contract, organization, and official-slot fields.


## Stage 4 acceptance coverage

- Schema v6 creates Stage 4 tables/indexes and loan/staff lifecycle timestamps; migration from v4/v5 preserves career, roster and contract rows.
- Player creation validates name, date of birth, nationality, role, and potential; player attributes and development profile are initialized atomically.
- First-team and academy memberships are team-scoped; roster signing is capped at 10 and warns below six.
- Academy registration enforces age 13–19; academy-to-first-team promotion enforces minimum age 16 and moves the membership atomically.
- Separate staff hires create their own staff profile, attributes, contract term, and team assignment; reassignment closes the previous assignment and release terminates the active staff contract while preserving history.
- Scouting writes an uncertainty range rather than exposing exact potential as a report.
- Training validates team membership, focus and intensity, applies bounded attribute gain/fatigue, and records a session; recovery updates player condition.
- Scrim planning/completion records result and chemistry events.
- Contract offers validate expiry/ownership/terms; the UI exposes pending offer accept/reject; decisions are career-scoped and acceptance creates a contract and roster membership atomically; renewal requires an active roster membership and active contract.
- Permanent transfer terminates the parent contract, closes the previous membership, writes transfer history, and creates the destination contract/membership in one transaction.
- Loan creates a loan record, moves active membership without terminating the parent contract, cannot exceed the parent contract's remaining term, and return restores membership to the parent club while preserving scheduled expiry and recording actual return time.
- Training plans are deactivated atomically when a player leaves a team through release, promotion, transfer, or loan.
- Recovery rejects players outside the active career team's roster; scrim completion rejects records outside the active career.
- Transfer and loan source membership must belong to the organization holding the active player contract.
- Foreign-key and database integrity checks remain clean after representative Stage 4 operations.
- Android/Rust build, JVM/Robolectric tests, instrumentation source compilation, native packaging and JNI checks must pass on the final Stage 4 head.

Hosted CI does not prove runtime touch/layout behavior on physical Android devices. Landscape interaction and real-device performance remain release-stage QA.

- Starting five must contain five unique active-roster players covering EXP, Jungle, Mid, Gold and Roam. Optional substitutes are unique and role-eligible; secondary-role assignments are allowed. Releasing/transferring/loaning a player clears stale lineup references atomically.

- Secondary-role assignment validates active team membership, prevents duplication of the primary role, and stores a bounded effectiveness penalty. Role coverage and lineup eligibility include secondary roles.


## Stage 7 acceptance coverage

- Schema v13–v17 is additive and idempotent; the v16 → v17 upgrade preserves existing career/world data and finalizes SQLite user_version at 17.
- World ticks are deterministic by career/date, reject calendar rewinds, and are idempotent for repeated requests. AI organization operations respect cash reserves and persist transfer, staff, finance, news and history outcomes.
- First-team and academy staff lifecycle remains separate. AI player buyouts are budget-gated and preserve transfer/contract history.
- Finance ledger entries, debt interest, repayments, restructuring, sponsor settlement/renewal/breach penalties, locked prize splits and insolvency are career-scoped and transactionally persisted. Ninety-day insolvency triggers bankruptcy and validates replacement eligibility.
- Season evaluation writes awards, rivalries, records, Hall of Fame entries and timeline events from persisted match/world data.
- Player retirement removes active roster/lineup/training/contract links and supports RETIRED, STAFF and MEDIA outcomes. The roster UI derives retirement age from the in-game date and rejects players outside the active career team.
- Youth regeneration creates active fictional players with nationality-matched primary citizenships, idempotent season logging and an exact 90/7/3 origin distribution at a 100-player intake.
- Save snapshots are deduplicated, career-isolated and checksummed. Weekly/biweekly autosave cadence follows the in-game calendar; ZIP export/restore validates archive identity, schema and checksum; recovery falls back to a previous verified snapshot; season 60 archives the career and stops world progression.
- Android and desktop Database Editor workflows cover package draft/edit, validation preview, transactional import, rollback on failure, provenance, image assets, duplicate/remapped IDs, record comparison and ZIP export/checksum. Competition rules and official slot counts remain protected.
- Final hosted CI on the Stage 7 implementation head passed Rust formatting/tests/Clippy, Android debug build and all JVM/Robolectric tests, Android instrumentation source compilation, desktop editor tests/build, three Android native ABIs, JNI entry-point checks and APK artifact upload.

Hosted CI does not prove runtime interaction on a physical Android device. Device installation, touch/layout QA, performance and release APK validation remain explicit Stage 8 work.


## Stage 8 release-candidate verification

The Stage 8 workflow is defined in `.github/workflows/stage8-release-qa.yml`. It supplements the existing Stage 7 debug CI with a release-variant build, Android emulator instrumentation smoke test, packaged manifest/ABI checks, APK signature verification, and an offline install/launch attempt.

The instrumentation smoke test asserts that the Rust native library loads on the installed ABI and that the main activity remains landscape-only. The release workflow rejects a packaged APK that declares `android.permission.INTERNET`.

For the project’s direct Google Drive distribution, no manually managed or Play Store keystore is required. Android still requires every installable APK to carry an install signature, so CI generates a temporary signing key during the release workflow and verifies the resulting APK with `apksigner`. This is sufficient for a fresh direct installation. Because the CI key is temporary, a later APK signed with a different key cannot update that installation in place; users would need to uninstall/reinstall, which can remove local app data. If seamless in-place updates become a requirement, signing-certificate continuity must be introduced as a separate product decision. Google Play App Signing is out of scope.

These checks do not replace:
- real-device install, upgrade, touch/layout, low-memory and offline playthrough QA;
- complete Indonesian/English UI localization review;
- representative-device performance measurements;
- long-horizon season 1–60 simulation and save/recovery review;
- legal review of third-party data and assets.

See `STAGE8_RELEASE_QA.md` for the evidence matrix. Stage 8 must remain open until each release gate has actual test evidence.
