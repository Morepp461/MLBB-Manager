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

- Career start supports Take a Job, Create Organization, and Unemployed with required GM name, birth date, nationality, primary language, background, and difficulty validation.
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
