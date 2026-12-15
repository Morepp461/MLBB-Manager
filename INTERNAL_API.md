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
## Stage 3 career and organization commands

- career.start — create a career in Take a Job, Create Organization, or Unemployed mode with a validated GM profile.
- career.get_summary — return current employment, organization, owner/board, target, reputation, and creation-plan summary.
- career.apply_for_job — submit an application while unemployed/resigned/dismissed.
- career.issue_job_offer — record an expiring offer from an organization decision.
- career.accept_job_offer — accept one offer, close competing offers, and create a manager contract.
- career.resign — end the active appointment and return the GM to the job market.
- organization.get_available_slots — list official active slots for a selected competition.
- organization.create_career_organization — validate official slot replacement and create organization, owner, first team, academy team, board, and target in one transaction.
- organization.update_board_target — supersede the previous target and append a new active target.

All creation and employment transitions are transactional. Slot replacement records are career-scoped and do not mutate the bundled competition rules.
- career.dismiss — record a board dismissal, close the active GM contract, and return the GM to the job market.

## Stage 3 contract and ownership details

- `career.start` requires a GM name, valid birth date, nationality, background, and difficulty. Employed starts additionally require a positive annual salary and a 1–6 season GM contract.
- Initial/accepted GM contracts persist salary, season duration, signing bonus, performance bonus, and dismissal compensation.
- `career.apply_for_job` rejects duplicate active applications to the same organization and only accepts active first-team organizations.
- `career.issue_job_offer` requires a positive salary, future expiry, valid season duration, and nonnegative bonus/compensation terms. Multiple pending offers are allowed.
- `career.accept_job_offer` validates that the organization remains active, creates the active contract, and closes competing offers.
- `career.dismiss` records dismissal compensation as a contract settlement. `career.resign` closes the contract without that settlement.
- `career.set_regional_reputation` and `career.set_tier_reputation` update independent manager reputation records.
- `organization.create_career_organization` persists organization country/logo, owner personality, starting capital, first-team/academy shells, separate roster/staff plans, board target, GM contract, and career-scoped official slot replacement atomically.
- `organization.update_board_target` includes the season number and retains target history.

The initial capital and bonus terms are persisted as setup/contract data. The later finance/world-simulation stage is responsible for applying capital to the live finance ledger and evaluating bonus payouts. Actual player/staff registrations are Stage 4.


## Stage 4 player and squad commands

The Android local store currently exposes the following domain operations; each mutating operation validates ownership/eligibility before committing:

- squad.get_teams / squad.get_roster — list the career organization's first team and academy, active memberships, chemistry and role warnings.
- squad.create_player / squad.sign_player — create original players and register them with active contract terms.
- squad.promote_academy_player / squad.release_player — validate age/team ownership and close/open membership history atomically.
- staff.hire / staff.reassign / staff.release — create staff attributes and contract, move assignments between the organization's first team and academy, and record contract termination without deleting history.
- scouting.create_report — persist a potential range and confidence, not exact scouting certainty.
- training.execute / training.recover(career, team, player) — apply bounded development/condition deltas only to a player on the active career team's roster and append session history.
- scrim.schedule / scrim.complete(career, scrimId) / scrim.cancel — persist the career-owned scrim lifecycle and chemistry event; completion rejects scrims outside the active career.
- contract.propose / contract.pending_offers / contract.accept(career, offer, team) / contract.reject(career, offer) / contract.renew — validate terms, expiry, active career ownership and roster membership; offer decisions cannot be applied across careers.
- transfer.complete — atomically update contract, membership and transfer history.
- loan.create / loan.return — retain parent contract and restore the parent-team membership on return; `returned_at` preserves actual return history without overwriting scheduled expiry.

These operations are local/offline SQLite services with Rust domain validation where available. A future unified typed command boundary remains part of later integration work; UI must not bypass the store with direct table mutation.

- squad.set_secondary_role — validate roster membership and assign a secondary role with a bounded effectiveness penalty.
- squad.save_lineup / squad.get_lineup — persist five starters and optional substitutes with unique players and primary/secondary role eligibility.


Stage 4 schema v6 adds loan return timestamps and staff contract termination timestamps. Store methods are career/team-scoped for recovery, scrim completion, staff reassignment and release.