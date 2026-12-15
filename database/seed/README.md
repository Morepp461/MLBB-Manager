# 2026 MLBB professional roster snapshots

## Bundled packages

### MPL Indonesia Season 18

File: `app/src/main/assets/database/seed/mpl-id-s18-2026.json`

- Source: Liquipedia Mobile Legends Wiki, MPL Indonesia Season 18.
- Cross-reference: SKOR.id roster article published 18 September 2026.
- License: CC BY-SA 3.0.
- Coverage: 9 first-team organizations, 64 registered players and 21 staff.
- Snapshot: 2026-09-18.

### Global MPL roster snapshot

File: `app/src/main/assets/database/seed/mpl-global-2026.json`

- Source: Liquipedia Mobile Legends Wiki season roster pages; MPL PH cross-checked against Dot Esports and Joytify.
- License: CC BY-SA 3.0. Redistribution must preserve attribution and use CC BY-SA 3.0 or a compatible license.
- Snapshot: 2026-12-15.
- Coverage: 44 first-team organizations, 295 player records and 295 season registrations across five additional active MPL regions:
  - MPL Philippines Season 18: 8 teams.
  - MPL Malaysia Season 18: 8 teams.
  - MPL Cambodia Season 11: 10 teams.
  - MPL Singapore Season 12: 10 teams.
  - MPL MENA Season 10: 8 teams.
- Combined with the Indonesia package, the bundled world database contains all six active MPL regions identified for 2026: Indonesia, Philippines, Malaysia, Cambodia, Singapore and MENA.
- The package includes the player entries shown in the team roster lists, including listed substitutes and DNP entries when included in the source snapshot. A reference snapshot may contain a five-player lineup; this does not weaken the 6–10 player rule for teams created or managed in a career.
- Player birth dates, nationalities, attributes, salaries, contracts, and staff identities are omitted when they cannot be supported by the roster source. No player data is invented to pad a team.
- No team logos, player portraits, game artwork, or other media are included.

### Development league roster snapshot

File: `app/src/main/assets/database/seed/mdl-development-2026.json`

- Source: Liquipedia Mobile Legends Wiki, MDL Indonesia Season 13 and MDL Philippines Season 8.
- License: CC BY-SA 3.0; redistribution must preserve attribution and use CC BY-SA 3.0 or a compatible license.
- Snapshot: 2026-12-15.
- Coverage: 28 teams, 192 player roster records/season registrations, 21 staff and 21 team-staff assignments across:
  - MDL Indonesia Season 13 (2026): 16 teams, 116 player records.
  - MDL Philippines Season 8 (2026): 12 teams, 76 player records.
- Nine teams are linked as academy/development teams to their existing MPL organizations; independent organizations remain separate.
- Listed DNP/substitute entries are retained when the season page identifies them. Names and roles are included only when supported by the source; no birth dates, attributes, salaries or contract terms are invented.
- No third-party logos, player portraits, photos or game artwork are included.
- Competition rule snapshots remain metadata-only until Stage 5 validates official formats.

## Attribution and data handling

See each JSON package manifest and the database `data_sources` row for source URLs and attribution. Both packages contain text-only roster facts. Competition rules and team slots are not imported from these community data packages; official rule snapshots remain a separate Stage 5 responsibility.
