# Entity Relationship Overview

```mermaid
erDiagram
  COUNTRY ||--o{ PLAYER_CITIZENSHIP : has
  ORGANIZATION ||--o{ TEAM : owns
  ORGANIZATION ||--o{ OWNERSHIP_HISTORY : records
  TEAM ||--o{ ROSTER_REGISTRATION : registers
  PLAYER ||--o{ ROSTER_REGISTRATION : joins
  TEAM ||--o{ TEAM_STAFF : employs
  STAFF ||--o{ TEAM_STAFF : assigned
  PLAYER ||--o{ PLAYER_ATTRIBUTE : has
  PLAYER ||--o{ PLAYER_HERO_PROFICIENCY : practices
  ORGANIZATION ||--o{ SPONSORSHIP_CONTRACT : signs
  SPONSOR ||--o{ SPONSORSHIP_CONTRACT : provides
  ORGANIZATION ||--o{ FINANCE_TRANSACTION : posts
  ORGANIZATION ||--o{ LOAN_AGREEMENT : borrows
  COMPETITION ||--o{ COMPETITION_SEASON : runs
  COMPETITION_SEASON ||--o{ STAGE : contains
  STAGE ||--o{ FIXTURE : schedules
  FIXTURE ||--o| MATCH : resolves
  MATCH ||--o{ GAME : contains
  GAME ||--o{ DRAFT_ACTION : records
  GAME ||--o{ MATCH_EVENT : emits
  GAME ||--o{ PLAYER_MATCH_STAT : measures
  GM_PROFILE ||--o{ GM_CONTRACT : signs
  ORGANIZATION ||--o{ GM_CONTRACT : employs
  CAREER_SAVE ||--o{ EVENT_LOG : records
```

## Relationship notes

- `Organization` owns one or more `Team` entities; every organization in the baseline has a first team and academy team.
- `RosterRegistration` is season/competition scoped; a player may have multiple registrations only where rules permit.
- `CompetitionSeason` references immutable competition rule snapshots.
- `Match` is the fixture result container; each BO game is a `Game`.
- `CareerSave` owns all dynamic state and event history for an independent world.
- `DatabasePackage` is separate from career state and is versioned.
