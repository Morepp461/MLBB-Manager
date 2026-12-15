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
