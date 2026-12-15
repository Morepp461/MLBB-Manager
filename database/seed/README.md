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
- Coverage: 44 first-team organizations, 294 player records and 294 season registrations across five additional active MPL regions:
  - MPL Philippines Season 18: 8 teams.
  - MPL Malaysia Season 18: 8 teams.
  - MPL Cambodia Season 11: 10 teams.
  - MPL Singapore Season 12: 10 teams.
  - MPL MENA Season 10: 8 teams.
- Combined with the Indonesia package, the bundled world database contains all six active MPL regions identified for 2026: Indonesia, Philippines, Malaysia, Cambodia, Singapore and MENA.
- The package includes the player entries shown in the team roster lists, including listed substitutes and DNP entries when included in the source snapshot. A reference snapshot may contain a five-player lineup; this does not weaken the 6–10 player rule for teams created or managed in a career.
- Player birth dates, nationalities, attributes, salaries, contracts, and staff identities are omitted when they cannot be supported by the roster source. No player data is invented to pad a team.
- No team logos, player portraits, game artwork, or other media are included.

- Cambodia naming note: the official MPL Cambodia Season 11 source labels the women's roster Queen Phoenix, while Liquipedia uses Galaxy Phoenix for the same roster. The seed uses Queen Phoenix as the event name and retains Galaxy Phoenix as the organization alias.

### Development league roster snapshot

File: `app/src/main/assets/database/seed/development-leagues-2026.json`

- Source: Liquipedia Mobile Legends Wiki, MDL Indonesia Season 13, MDL Philippines Season 8 and MLBB Academy League Malaysia Season 6.
- License: CC BY-SA 3.0; redistribution must preserve attribution and use CC BY-SA 3.0 or a compatible license.
- Snapshot: 2026-12-15.
- Coverage: 40 teams, 297 player roster records/season registrations, 49 named staff and 49 team-staff assignments across:
  - MDL Indonesia Season 13 (2026): 16 teams, 116 player records and 17 staff assignments.
  - MDL Philippines Season 8 (2026): 12 teams, 83 player records and 17 staff assignments.
  - MLBB Academy League Malaysia Season 6 (2026): 12 main-stage teams, 98 player records and 15 staff assignments.
- Seventeen MPL-affiliated academy teams reuse their existing parent organization identity; independent participants retain their own organizations.
- Listed substitute/DNP entries are retained where explicitly identified. Unknown ages, attributes, salaries and contracts are omitted rather than invented.
- No third-party logos, player portraits, photos or game artwork are included.
- Competition rule snapshots remain metadata-only until Stage 5 validates official formats.

- Four development teams have no verifiable named staff in the consulted sources: Kagendra, Cosmic Frogs, Pabz Esports and On Point Esports. These are intentional vacancies and can be filled by hiring during a career; no false real-world appointments are created.
- All 17 MPL-affiliated academy teams have their own staff assignment.

### Global MPL staff snapshot

File: `app/src/main/assets/database/seed/mpl-global-staff-2026.json`

- Coverage: 94 named staff and 94 team-staff assignments across 43 of the 44 supplemental MPL teams.
- EverGarden has no named staff identity in the consulted season source. Its staff positions remain vacant and can be filled through career-time hiring.
- Sources include the 2026 MPL PH, MY, KH, SG and MENA season roster pages and cross-checks listed in the package manifest.
- License marker: `FACTUAL_REFERENCE`. This identifies the package as factual names/roles only and does not claim that every source grants an open redistribution license. Legal review is required before third-party redistribution.
- No source prose, logos, portraits, photos or artwork are copied.


### Original fictional free-agent and staff pool

File: `app/src/main/assets/database/seed/fictional-free-agents-2026.json`

- License: CC0-1.0. All identities are original fictional content created for MLBB Manager.
- Coverage: 40 unattached fictional players and 24 unassigned fictional staff.
- Nationality distribution: Indonesia (5 players/3 staff), Philippines (5/3), Malaysia (5/3), Singapore (5/3), Cambodia (5/3), Thailand (5/3), Egypt (5/3), and Saudi Arabia (5/3).
- Every player has an explicit primary nationality and matching primary citizenship record; every staff member has an explicit country code. Names follow plausible naming conventions for the assigned country and are not intended to represent real esports personalities.
- All records carry `is_fictional=true`. Free agents have no team, roster registration or active team membership. Staff have no team appointment. They are available as candidate pools for career-time signing and hiring.
- No fabricated staff appointments are created to fill missing factual team staff information. Teams with unknown staff start with those positions vacant and may recruit during a career.
- No third-party logos, portraits, photos, biographies or artwork are included.

## Attribution and data handling

See each JSON package manifest and the database `data_sources` row for source URLs and attribution. Both packages contain text-only roster facts. Competition rules and team slots are not imported from these community data packages; official rule snapshots remain a separate Stage 5 responsibility.
