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
