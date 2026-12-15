# Data Sources and Licensing

## 1. Data policy

Use only data that can be lawfully collected, stored, modified, and distributed. Public availability does not automatically grant redistribution rights.

## 2. Data categories

- factual results and match records,
- team/player/staff names,
- logos and trademarks,
- photographs and portraits,
- hero names and game assets,
- competition names and branding,
- community-created fictional content.

Each record/package should track source, retrieval date, license/permission, attribution requirements, and permitted use.

## 3. Real-world identity

If rights to use real names/likeness/logos are unavailable, use fictionalized identities and original assets. Merely changing a name does not necessarily remove trademark, copyright, publicity, or trade dress concerns. Avoid confusingly similar logos, portraits, and distinctive protected visual designs.

## 4. Community database

Community content is user-provided and must include provenance/license declaration. Importer should display a rights reminder. The game should not imply endorsement by Moonton, MPL, teams, players, or tournament organizers unless authorized.

## 5. Assets

Do not bundle third-party logos, photos, fonts, music, or artwork without appropriate rights. Prefer original artwork, commissioned assets, or properly licensed assets. Keep attribution manifest where required.

## 6. Accuracy

Record confidence and source quality. Historical records should distinguish confirmed, estimated, and unknown values. Never fabricate exact statistics to fill gaps; mark unknown or estimated.

## 7. Update process

Official database updates are versioned and reviewed. Competition rules and slot changes are distributed through official game updates, not community database edits.


## Stage 2 seed and package rules

The bundled seed is intentionally limited to original generic reference taxonomy (regions, selected country labels/codes, language tags and five generic MOBA positions). It contains no real esports team/player/staff identities, tournament marks, hero portraits, team logos or other third-party artwork. Country labels and geographic groupings were checked against the United Nations Statistics Division M49 reference: https://unstats.un.org/unsd/methodology/M49 . The M49 page describes its names as short forms for statistical use and its geographic groupings as statistical classifications. The seed manifest records provenance and the project's declared CC0-1.0 license for its original compiled reference subset. This seed is not claimed to be a complete or licensed historical MLBB/MPL database.

Community imports require explicit source and license declarations, record stable IDs and checksums. The importer rejects rule and team-slot data, even if supplied by a community package. Real-world competitive identity datasets must pass a separate source/redistribution-rights review before bundling.


## 8. Bundled 2026 MPL roster snapshots

The game bundles text-only roster reference data for the six active MPL regions identified for 2026: Indonesia, Philippines, Malaysia, Cambodia, Singapore and MENA. The Indonesia snapshot is stored separately from the five-region supplemental package. The global package records its source URLs, retrieval snapshot date, attribution and CC BY-SA 3.0 share-alike requirement in its manifest. No third-party team logos, player portraits, photos, game artwork or copied editorial prose are bundled.

Roster facts are limited to team/player names and roles supported by the cited season roster sources. Birth dates, nationality, attributes, salary, contracts and staff are not inferred to fill gaps. A reference snapshot can contain a five-player competitive lineup; this exception applies only to factual imported reference data. Career-managed rosters continue to enforce the product's 6–10 player requirement.

The package does not import competition formats, official rules or team slots. Those remain protected official-game data and are handled separately in Stage 5.


## 9. Bundled 2026 development-league roster snapshots

The bundled development-league package contains text-only roster facts for MDL Indonesia Season 13, MDL Philippines Season 8, and MLBB Academy League Malaysia Season 6. The package manifest records both Liquipedia season-page sources, the 2026-12-15 snapshot date, CC BY-SA 3.0 license and share-alike attribution. It includes 40 teams, 297 player registration records and 49 named staff assignments. The MAL MY package covers the 12 main-stage participants whose rosters are published in the season source, including all published main/substitute/DNP entries and excluding players marked Former or Left. MPL-affiliated development teams reuse their existing organization identity and are stored as academy teams; independent participants retain their own organizations.

Roster entries are limited to published player names and positions. DNP/substitute entries are retained where explicitly listed. Staff are added only where the source provides a name and role. Unpublished staff, birth dates, player attributes, salaries, contract values and unverified details remain unknown. The package contains no third-party logos, portraits, photos, or artwork.

MDL competition/season/stage rows are seeded as metadata-only snapshots. They do not assert an official simulation-ready ruleset or modify protected team slots. Stage 5 remains responsible for validating and bundling official competition formats and eligibility rules.


## 10. Global MPL staff snapshot

The additional global MPL staff package adds 94 named staff records and 94 team assignments across 43 of the 44 supplemental MPL teams. The consulted season roster source does not expose a named staff identity for EverGarden, so that assignment remains absent rather than using an invented placeholder.

The package uses the `FACTUAL_REFERENCE` provenance marker. This is not an open-license grant: it records that only factual names and team-role labels are retained, with no source prose or media copied. The package manifest lists source URLs and cross-checks. Legal review remains required before third-party redistribution.


Development staff coverage is 49 named assignments across 36 of 40 teams. Four teams (Kagendra, Cosmic Frogs, Pabz Esports and On Point Esports) intentionally have vacant staff positions where no verified names are available; these can be filled through career-time hiring. All 17 MPL-affiliated academy teams have separate named staff assignments. No real-world placeholder identities are created.


## 11. Original fictional talent pools

The bundled `community.fictional-free-agents-2026` package contains 40 original fictional unattached players and 24 original fictional unassigned staff. It is declared CC0-1.0 and contains no real esports identities, copied biographies, logos, photographs, portraits or third-party artwork. Every record is marked fictional. Players have explicit nationality and primary citizenship country codes; staff have explicit country codes. The dataset spans Indonesia, Philippines, Malaysia, Singapore, Cambodia, Thailand, Egypt and Saudi Arabia, with names selected to be plausible for the assigned nationality. These are creative fictional identities, not claims about real people or actual citizenship. Free agents have no team registration; staff have no team appointment. Vacant real-world staff slots remain vacant and can be filled by career-time hiring.

