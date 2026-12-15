package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.security.MessageDigest

/**
 * Verified competition metadata and text-only roster/staff snapshots with explicit source provenance.
 * Competition rules remain metadata-only until the official rule set is loaded in Stage 5.
 */
internal object DatabaseSeed2026 {
    private const val PACKAGE_ID = "community.mpl-id-s18-2026"
    private const val DEVELOPMENT_PACKAGE_ID = "community.development-leagues-2026"
    private const val MPL_STAFF_PACKAGE_ID = "community.mpl-global-staff-2026"
    private const val CALENDAR_SOURCE = "source:mlbb-competitive-calendar-2026"

    private data class CompetitionSeed(
        val id: String,
        val name: String,
        val regionId: String?,
        val countryId: String?,
        val seasonLabel: String,
        val startsAt: String,
        val endsAt: String,
        val stages: List<String>
    )

    fun apply(db: SQLiteDatabase, context: Context) {
        seedCompetitionCatalog(db)
        seedDevelopmentLeagueCatalog(db)
        seedHistoricalMsc(db)
        val imported = db.rawQuery(
            "SELECT 1 FROM database_packages WHERE package_id=? LIMIT 1",
            arrayOf(PACKAGE_ID)
        ).use { it.moveToFirst() }

        if (!imported) {
            val json = context.assets.open("database/seed/mpl-id-s18-2026.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val result = DatabasePackageImporter(db).importJson(json)
            check(result.packageId == PACKAGE_ID) { "Unexpected bundled data package" }
        }

        val globalPackageId = "community.mpl-global-2026"
        val globalImported = db.rawQuery(
            "SELECT 1 FROM database_packages WHERE package_id=? LIMIT 1",
            arrayOf(globalPackageId)
        ).use { it.moveToFirst() }
        if (!globalImported) {
            val json = context.assets.open("database/seed/mpl-global-2026.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val result = DatabasePackageImporter(db).importJson(json)
            check(result.packageId == globalPackageId) { "Unexpected global MPL data package" }
        }

        val developmentImported = db.rawQuery(
            "SELECT 1 FROM database_packages WHERE package_id=? LIMIT 1",
            arrayOf(DEVELOPMENT_PACKAGE_ID)
        ).use { it.moveToFirst() }
        if (!developmentImported) {
            val json = context.assets.open("database/seed/development-leagues-2026.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val result = DatabasePackageImporter(db).importJson(json)
            check(result.packageId == DEVELOPMENT_PACKAGE_ID) { "Unexpected development league data package" }
        }

        val mplStaffImported = db.rawQuery(
            "SELECT 1 FROM database_packages WHERE package_id=? LIMIT 1",
            arrayOf(MPL_STAFF_PACKAGE_ID)
        ).use { it.moveToFirst() }
        if (!mplStaffImported) {
            val json = context.assets.open("database/seed/mpl-global-staff-2026.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val result = DatabasePackageImporter(db).importJson(json)
            check(result.packageId == MPL_STAFF_PACKAGE_ID) { "Unexpected MPL staff data package" }
        }

        val fictionalPoolPackageId = "community.fictional-free-agents-2026"
        val fictionalPoolImported = db.rawQuery(
            "SELECT 1 FROM database_packages WHERE package_id=? LIMIT 1",
            arrayOf(fictionalPoolPackageId)
        ).use { it.moveToFirst() }
        if (!fictionalPoolImported) {
            val json = context.assets.open("database/seed/fictional-free-agents-2026.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val result = DatabasePackageImporter(db).importJson(json)
            check(result.packageId == fictionalPoolPackageId) { "Unexpected fictional free-agent package" }
        }

        db.execSQL(
            "UPDATE database_packages SET is_active=0 WHERE is_active=1 AND package_id<>?",
            arrayOf(PACKAGE_ID)
        )
        db.execSQL(
            "UPDATE database_packages SET is_active=1 WHERE package_id=?",
            arrayOf(PACKAGE_ID)
        )
        // Content imports can run on an existing v7/v8 database, so rebuild
        // Stage 4's derived career roster/development rows after the seed changes.
        Stage4Schema.ensure(db)
    }

    private fun seedDevelopmentLeagueCatalog(db: SQLiteDatabase) {
        val sourceId = "source:mdl-development-calendar-2026"
        db.insertWithOnConflict("data_sources", null, ContentValues().apply {
            put("source_id", sourceId)
            put("source_name", "Liquipedia Mobile Legends Wiki — MDL 2026 season metadata")
            put("source_url", "https://liquipedia.net/mobilelegends/MDL/Indonesia/Season_13")
            put("license_id", "CC-BY-SA-3.0")
            put("retrieved_at", System.currentTimeMillis())
            put("notes", "Textual competition names, season labels and dates adapted from MDL Indonesia Season 13, MDL Philippines Season 8 and MLBB Academy League Malaysia Season 6 pages under CC BY-SA 3.0. Competition rules remain metadata-only until Stage 5.")
        }, SQLiteDatabase.CONFLICT_IGNORE)

        val mdlPhSourceId = "source:mdl-ph-s8-2026"
        db.insertWithOnConflict("data_sources", null, ContentValues().apply {
            put("source_id", mdlPhSourceId)
            put("source_name", "Liquipedia Mobile Legends Wiki — MDL Philippines Season 8")
            put("source_url", "https://liquipedia.net/mobilelegends/MDL/Philippines/Season_8")
            put("license_id", "CC-BY-SA-3.0")
            put("retrieved_at", System.currentTimeMillis())
            put("notes", "Textual MDL Philippines Season 8 participant, roster and staff facts under CC BY-SA 3.0. Competition rules remain metadata-only until Stage 5.")
        }, SQLiteDatabase.CONFLICT_IGNORE)

        val malSourceId = "source:mal-my-s6-2026"
        db.insertWithOnConflict("data_sources", null, ContentValues().apply {
            put("source_id", malSourceId)
            put("source_name", "Liquipedia Mobile Legends Wiki — MLBB Academy League Malaysia Season 6")
            put("source_url", "https://liquipedia.net/mobilelegends/MLBB_Academy_League/Season_6")
            put("license_id", "CC-BY-SA-3.0")
            put("retrieved_at", System.currentTimeMillis())
            put("notes", "Textual MAL MY Season 6 participant, roster and staff facts under CC BY-SA 3.0. The roster package covers the 12 main-stage teams with published main/substitute/DNP entries; the wider 16-team tournament/qualifier field is not represented as complete team rosters.")
        }, SQLiteDatabase.CONFLICT_IGNORE)

        val seasons = listOf(
            CompetitionSeed(
                "mdl-id", "MDL Indonesia", "sea", "ID", "Season 13 (2026)",
                "2026-03-30", "2026-05-31", listOf("Regular Season", "Playoffs")
            ),
            CompetitionSeed(
                "mdl-ph", "MDL Philippines", "sea", "PH", "Season 8 (2026)",
                "2026-08-25", "2026-10-30",
                listOf("Group Stage", "Last Chance", "Play-Ins", "Playoffs")
            ),
            CompetitionSeed(
                "mal-my", "MLBB Academy League Malaysia", "sea", "MY", "Season 6 (2026)",
                "2026-08-24", "2026-10-25", listOf("Regular Season", "Playoffs")
            )
        )

        seasons.forEach { item ->
            db.insertWithOnConflict("competitions", null, ContentValues().apply {
                put("id", item.id)
                put("name", item.name)
                put("region_id", item.regionId)
                put("country_id", item.countryId)
                put("tier", "DEVELOPMENT")
                put("is_active", 1)
                put("source_id", when (item.id) { "mdl-id" -> sourceId; "mdl-ph" -> mdlPhSourceId; else -> malSourceId })
            }, SQLiteDatabase.CONFLICT_IGNORE)

            val rulesId = "${item.id}-metadata-v1"
            val rulesSourceUrl = when (item.id) {
                "mdl-id" -> "https://liquipedia.net/mobilelegends/MDL/Indonesia/Season_13"
                "mdl-ph" -> "https://liquipedia.net/mobilelegends/MDL/Philippines/Season_8"
                else -> "https://liquipedia.net/mobilelegends/MLBB_Academy_League/Season_6"
            }
            val rulesJson = """{"metadata_only":true,"simulation_ready":false,"note":"Verified development league season metadata; official competition format is deferred to Stage 5.","source":"$rulesSourceUrl"}"""
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(rulesJson.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            db.insertWithOnConflict("competition_rules", null, ContentValues().apply {
                put("id", rulesId)
                put("competition_id", item.id)
                put("rules_version", "metadata-v1")
                put("rules_json", rulesJson)
                put("content_hash", hash)
                put("is_official", 0)
            }, SQLiteDatabase.CONFLICT_IGNORE)

            val seasonId = when (item.id) {
                "mdl-id" -> "mdl-id-s13-2026"
                "mdl-ph" -> "mdl-ph-s8-2026"
                else -> "mal-my-s6-2026"
            }
            db.insertWithOnConflict("competition_seasons", null, ContentValues().apply {
                put("id", seasonId)
                put("competition_id", item.id)
                put("season_label", item.seasonLabel)
                put("starts_at", item.startsAt)
                put("ends_at", item.endsAt)
                put("rule_snapshot_id", rulesId)
            }, SQLiteDatabase.CONFLICT_IGNORE)

            item.stages.forEachIndexed { index, stage ->
                db.insertWithOnConflict("stages", null, ContentValues().apply {
                    put("id", "${seasonId}-stage-${index + 1}")
                    put("season_id", seasonId)
                    put("name", stage)
                    put("stage_order", index + 1)
                    put("format_key", "METADATA_ONLY")
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
    }

    private data class MscEdition(
        val year: Int,
        val startsAt: String,
        val endsAt: String,
        val champion: String?,
        val championCountry: String?,
        val runnerUp: String?,
        val runnerUpCountry: String?,
        val cancelled: Boolean = false
    )

    private fun seedHistoricalMsc(db: SQLiteDatabase) {
        val historySource = "source:msc-history-liquipedia"
        db.insertWithOnConflict("data_sources", null, ContentValues().apply {
            put("source_id", historySource)
            put("source_name", "Liquipedia Mobile Legends Wiki — MSC historical results")
            put("source_url", "https://liquipedia.net/mobilelegends/MSC")
            put("license_id", "CC-BY-SA-3.0")
            put("retrieved_at", System.currentTimeMillis())
            put("notes", "Textual historical tournament facts reused under CC BY-SA 3.0 with attribution. No images or media included. 2025 and 2026 winners cross-checked against official Moonton and Esports World Cup publications.")
        }, SQLiteDatabase.CONFLICT_IGNORE)

        val editions = listOf(
            MscEdition(2017, "2017-09-01", "2017-09-03", "IDONOTSLEEP Esports", "TH", "Salty Salad", "PH"),
            MscEdition(2018, "2018-07-27", "2018-07-29", "Aether Main", "PH", "Digital Devils Pro Gaming", "PH"),
            MscEdition(2019, "2019-06-19", "2019-06-23", "ONIC Esports", "ID", "Louvre Esports", "ID"),
            MscEdition(2020, "2020-06-10", "2020-06-14", null, null, null, null, true),
            MscEdition(2021, "2021-06-07", "2021-06-13", "Execration", "PH", "Blacklist International", "PH"),
            MscEdition(2022, "2022-06-11", "2022-06-19", "RSG Philippines", "PH", "RRQ Hoshi", "ID"),
            MscEdition(2023, "2023-06-10", "2023-06-18", "ONIC Esports", "ID", "Blacklist International", "PH"),
            MscEdition(2024, "2024-06-28", "2024-07-14", "Selangor Red Giants", "MY", "Falcons AP.Bren", "PH"),
            MscEdition(2025, "2025-07-10", "2025-08-02", "Team Liquid PH", "PH", "Selangor Red Giants OG Esports", "MY"),
            MscEdition(2026, "2026-07-01", "2026-08-01", "Team Spirit", "RU", "Yangon Galacticos", "MM")
        )

        db.insertWithOnConflict("competitions", null, ContentValues().apply {
            put("id", "msc-sea-cup")
            put("name", "MLBB Southeast Asia Cup")
            put("region_id", "sea")
            put("tier", "PRO")
            put("is_active", 1)
            put("source_id", historySource)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        db.insertWithOnConflict("competitions", null, ContentValues().apply {
            put("id", "mlbb-mid-season-cup")
            put("name", "MLBB Mid Season Cup")
            put("region_id", "international")
            put("tier", "PRO")
            put("is_active", 1)
            put("source_id", historySource)
        }, SQLiteDatabase.CONFLICT_IGNORE)

        editions.forEach { edition ->
            val competitionId = if (edition.year <= 2023) "msc-sea-cup" else "mlbb-mid-season-cup"
            val seasonId = competitionId + "-" + edition.year
            val rulesId = seasonId + "-metadata-v1"
            val rulesJson = """{"metadata_only":true,"simulation_ready":false,"historical_result_snapshot":true,"note":"Historical competition record; full format and match-level archive are not loaded in Stage 2."}"""
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(rulesJson.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            db.insertWithOnConflict("competition_rules", null, ContentValues().apply {
                put("id", rulesId)
                put("competition_id", competitionId)
                put("rules_version", "metadata-v1-" + edition.year)
                put("rules_json", rulesJson)
                put("content_hash", hash)
                put("is_official", 0)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            db.insertWithOnConflict("competition_seasons", null, ContentValues().apply {
                put("id", seasonId)
                put("competition_id", competitionId)
                put("season_label", edition.year.toString())
                put("starts_at", edition.startsAt)
                put("ends_at", edition.endsAt)
                put("rule_snapshot_id", rulesId)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            db.insertWithOnConflict("stages", null, ContentValues().apply {
                put("id", seasonId + "-stage-1")
                put("season_id", seasonId)
                put("name", if (edition.cancelled) "Cancelled" else "Tournament")
                put("stage_order", 1)
                put("format_key", if (edition.cancelled) "CANCELLED" else "METADATA_ONLY")
            }, SQLiteDatabase.CONFLICT_IGNORE)

            if (!edition.cancelled) {
                val endTimestamp = java.time.Instant.parse(edition.endsAt + "T23:59:59Z").toEpochMilli()
                edition.champion?.let { name ->
                    val teamId = seedHistoricalTeam(db, name, requireNotNull(edition.championCountry), historySource)
                    db.insertWithOnConflict("awards", null, ContentValues().apply {
                        put("id", "msc-" + edition.year + "-champion")
                        put("name", "MSC Champion")
                        put("season_id", seasonId)
                        put("recipient_type", "TEAM")
                        put("recipient_id", teamId)
                        put("awarded_at", endTimestamp)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                }
                edition.runnerUp?.let { name ->
                    val teamId = seedHistoricalTeam(db, name, requireNotNull(edition.runnerUpCountry), historySource)
                    db.insertWithOnConflict("awards", null, ContentValues().apply {
                        put("id", "msc-" + edition.year + "-runner-up")
                        put("name", "MSC Runner-up")
                        put("season_id", seasonId)
                        put("recipient_type", "TEAM")
                        put("recipient_id", teamId)
                        put("awarded_at", endTimestamp)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
        }
    }

    private fun seedHistoricalTeam(
        db: SQLiteDatabase,
        name: String,
        countryId: String,
        sourceId: String
    ): String {
        val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val currentTeamId = when (name) {
            "ONIC Esports" -> "mplid-s18-team-onic"
            "RRQ Hoshi" -> "mplid-s18-team-rrq-hoshi"
            else -> null
        }
        if (currentTeamId != null) return currentTeamId

        val organizationId = "history-org-" + slug
        val teamId = "history-team-" + slug
        db.insertWithOnConflict("organizations", null, ContentValues().apply {
            put("id", organizationId)
            put("name", name)
            put("country_id", countryId)
            put("is_fictional", 0)
            put("source_id", sourceId)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        db.insertWithOnConflict("teams", null, ContentValues().apply {
            put("id", teamId)
            put("organization_id", organizationId)
            put("name", name)
            put("team_type", "FIRST")
            put("country_id", countryId)
            put("is_active", 0)
            put("source_id", sourceId)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        return teamId
    }

    private fun seedCompetitionCatalog(db: SQLiteDatabase) {
        db.insertWithOnConflict("data_sources", null, ContentValues().apply {
            put("source_id", CALENDAR_SOURCE)
            put("source_name", "MLBB competitive calendar 2026 factual reference")
            put("source_url", "https://mldb.gg/id/events")
            put("license_id", "FACTUAL_REFERENCE")
            put("retrieved_at", System.currentTimeMillis())
            put("notes", "Competition names and date metadata cross-checked against public event listings and official league pages. No third-party artwork or copied editorial text.")
        }, SQLiteDatabase.CONFLICT_IGNORE)

        db.insertWithOnConflict("regions", null, ContentValues().apply {
            put("id", "international")
            put("name", "International")
            put("macro_region", "Global")
            put("source_id", CALENDAR_SOURCE)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        db.insertWithOnConflict("countries", null, ContentValues().apply {
            put("id", "RU")
            put("name", "Russia")
            put("region_id", "europe")
            put("source_id", CALENDAR_SOURCE)
        }, SQLiteDatabase.CONFLICT_IGNORE)

        val catalog = listOf(
            CompetitionSeed("mpl-id", "MPL Indonesia", "sea", "ID", "Season 18 (2026)", "2026-08-14", "2026-11-08", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("mpl-ph", "MPL Philippines", "sea", "PH", "Season 18 (2026)", "2026-08-21", "2026-10-25", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("mpl-my", "MPL Malaysia", "sea", "MY", "Season 18 (2026)", "2026-08-14", "2026-11-01", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("mpl-kh", "MPL Cambodia", "sea", "KH", "Season 11 (2026)", "2026-09-18", "2026-11-15", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("mpl-sg", "MPL Singapore", "sea", "SG", "Season 12 (2026)", "2026-10-17", "2026-10-25", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("mpl-mena", "MPL MENA", "mena", null, "Season 10 (2026)", "2026-09-11", "2026-10-23", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("mct-sea", "MLBB Championship Tour Southeast Asia", "sea", "TH", "2026", "2026-12-09", "2026-12-13", listOf("Group Stage", "Last Chance Qualifier", "Knockout Stage")),
            CompetitionSeed("mct-amer", "MLBB Championship Tour Americas", "americas", "BR", "Split 2 (2026)", "2026-09-11", "2026-11-14", listOf("Regional Stage", "Playoffs")),
            CompetitionSeed("mtc-tr", "MTC Türkiye Championship", "europe", "TR", "Season 8 (2026)", "2026-09-12", "2026-11-07", listOf("Regular Season", "Playoffs")),
            CompetitionSeed("m8-world", "M8 World Championship", "international", "TR", "2026", "2026-12-17", "2027-01-23", listOf("Wildcard", "Main Stage"))
        )

        catalog.forEach { item ->
            db.insertWithOnConflict("competitions", null, ContentValues().apply {
                put("id", item.id)
                put("name", item.name)
                put("region_id", item.regionId)
                put("country_id", item.countryId)
                put("tier", "PRO")
                put("is_active", 1)
                put("source_id", CALENDAR_SOURCE)
            }, SQLiteDatabase.CONFLICT_IGNORE)

            val rulesId = "${item.id}-metadata-v1"
            val rulesJson = """{"metadata_only":true,"simulation_ready":false,"note":"Competition dates and stage labels are seeded; verified format/rules are intentionally deferred to Stage 5.","source":"https://mldb.gg/id/events"}"""
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(rulesJson.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            db.insertWithOnConflict("competition_rules", null, ContentValues().apply {
                put("id", rulesId)
                put("competition_id", item.id)
                put("rules_version", "metadata-v1")
                put("rules_json", rulesJson)
                put("content_hash", hash)
                put("is_official", 0)
            }, SQLiteDatabase.CONFLICT_IGNORE)

            val seasonId = if (item.id == "mpl-id") "mpl-id-s18-2026" else "${item.id}-${item.seasonLabel.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}"
            db.insertWithOnConflict("competition_seasons", null, ContentValues().apply {
                put("id", seasonId)
                put("competition_id", item.id)
                put("season_label", item.seasonLabel)
                put("starts_at", item.startsAt)
                put("ends_at", item.endsAt)
                put("rule_snapshot_id", rulesId)
            }, SQLiteDatabase.CONFLICT_IGNORE)

            item.stages.forEachIndexed { index, stage ->
                val stageId = "${seasonId}-stage-${index + 1}"
                db.insertWithOnConflict("stages", null, ContentValues().apply {
                    put("id", stageId)
                    put("season_id", seasonId)
                    put("name", stage)
                    put("stage_order", index + 1)
                    put("format_key", "METADATA_ONLY")
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
    }
}
