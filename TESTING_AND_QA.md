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

- Career start supports Take a Job, Create Organization, and Unemployed without treating legacy Stage 1 metadata as a playable career.
- GM name, birth date, country, background, and difficulty are validated and persisted.
- Background modifiers create bounded global/regional/tier reputation and specialist strengths.
- Career-specific owner/board state and board target history persist; a changed directive supersedes rather than overwrites the prior target.
- Organization creation is atomic across identity, owner, ownership history, first-team/academy shells, target, and career-scoped slot replacement.
- Slot replacement requires an active slot tied to an official rule snapshot for the selected competition; mismatched and non-official slots are rejected.
- First-team and academy roster plans both enforce 6–10; their staff plans remain separate and are explicitly handed to Stage 4 for actual player/staff assignments.
- Job applications, expiring offers, explicit offer acceptance, competing-offer closure, GM contract creation, resignation, and dismissal preserve employment history.
- Version 2 → 3 migration preserves existing career metadata and all Stage 2 world data.
