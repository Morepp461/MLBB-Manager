package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.security.MessageDigest

data class PackageImportResult(
    val packageId: String,
    val version: String,
    val importedCounts: Map<String, Int>,
    val checksumSha256: String
)

/** Atomic community-content importer; competition rules and team-slot configuration are forbidden. */
class DatabasePackageImporter(private val db: SQLiteDatabase) {
    fun importJson(json: String, replaceExisting: Boolean = false): PackageImportResult {
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_PACKAGE_BYTES) {
            "Package exceeds 20 MiB"
        }
        val root = JSONObject(json)
        val manifest = root.getJSONObject("manifest")
        val packageId = manifest.getString("package_id").trim()
        val version = manifest.getString("version").trim()
        val schema = manifest.getInt("content_schema_version")
        val license = manifest.getString("license_id").trim()
        val sourceName = manifest.getString("source_name").trim()
        val minimumVersion = manifest.getString("min_game_version").trim()
        val maximumVersion = optionalString(manifest, "max_game_version").orEmpty()
        val rosterValidationMode = manifest.optString("roster_validation_mode", "CAREER").trim()

        require(ID.matches(packageId)) { "Invalid package id" }
        require(SEMVER.matches(version) && SEMVER.matches(minimumVersion)) {
            "Invalid semantic version"
        }
        require(schema == SUPPORTED_SCHEMA) { "Unsupported content schema" }
        require(rosterValidationMode == "CAREER" || rosterValidationMode == "REFERENCE_SNAPSHOT") {
            "Invalid roster validation mode"
        }
        require(compareVersions(minimumVersion, CURRENT_GAME_VERSION) <= 0) {
            "Package requires a newer game version"
        }
        require(maximumVersion.isBlank() || (SEMVER.matches(maximumVersion) && compareVersions(maximumVersion, CURRENT_GAME_VERSION) >= 0)) {
            "Package is not compatible with this game version"
        }
        require(license.isNotBlank() && sourceName.isNotBlank()) {
            "License and source provenance are required"
        }
        require(
            !root.has("competition_rules") &&
                !root.has("team_slots") &&
                !root.has("slot_configuration")
        ) {
            "Community packages cannot modify competition rules or team slots"
        }

        val checksum = MessageDigest.getInstance("SHA-256")
            .digest(json.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val sourceId = "package:$packageId"
        val counts = linkedMapOf<String, Int>()

        db.beginTransaction()
        var existingActive = false
        try {
            if (replaceExisting) {
                existingActive = db.rawQuery("SELECT is_active FROM database_packages WHERE package_id=?", arrayOf(packageId)).use {
                    if (it.moveToFirst()) it.getInt(0) == 1 else false
                }
                requirePackageCanBeReplaced(packageId)
                deleteExistingPackageRows(packageId)
                // Competition and hero catalogs are protected global data and are not part of world reset.
                root.remove("competitions")
                root.remove("heroes")
            }
            val sourceValues = ContentValues().apply {
                put("source_id", sourceId)
                put("source_name", sourceName)
                put("source_url", optionalString(manifest, "source_url"))
                put("license_id", license)
                put("retrieved_at", System.currentTimeMillis())
                put("notes", optionalString(manifest, "attribution").orEmpty())
            }
            val sourceExists = db.rawQuery("SELECT 1 FROM data_sources WHERE source_id=?", arrayOf(sourceId)).use { it.moveToFirst() }
            if (sourceExists) db.update("data_sources", sourceValues, "source_id=?", arrayOf(sourceId))
            else db.insertOrThrow("data_sources", null, sourceValues)
            db.insertOrThrow("database_packages", null, ContentValues().apply {
                put("package_id", packageId)
                put("version", version)
                put("content_schema_version", schema)
                put("min_game_version", minimumVersion)
                put("max_game_version", maximumVersion.takeIf { it.isNotBlank() })
                put("source_id", sourceId)
                put("license_id", license)
                put("checksum_sha256", checksum)
                put("author", optionalString(manifest, "author"))
                put("created_at", System.currentTimeMillis())
                put("is_active", if (existingActive) 1 else 0)
            })

            counts["organizations"] = rows(root, "organizations") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("name", required(row, "name", 100))
                    put("short_name", optionalString(row, "short_name"))
                    put("country_id", optionalString(row, "country_id"))
                    put("founded_year", if (row.has("founded_year") && !row.isNull("founded_year")) row.getInt("founded_year") else null)
                    put("is_fictional", if (row.optBoolean("is_fictional", false)) 1 else 0)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["owners"] = rows(root, "owners") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("display_name", required(row, "display_name", 100))
                    put("country_id", optionalString(row, "country_id"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["ownership_history"] = rows(root, "ownership_history") { row ->
                val share = row.getDouble("share_percent")
                require(share > 0.0 && share <= 100.0) { "Invalid ownership share" }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("organization_id", required(row, "organization_id", 80))
                    put("owner_id", required(row, "owner_id", 80))
                    put("starts_at", row.getLong("starts_at"))
                    put("ends_at", if (row.has("ends_at")) row.getLong("ends_at") else null)
                    put("share_percent", share)
                }
            }
            counts["teams"] = rows(root, "teams") { row ->
                val type = required(row, "team_type", 10)
                require(type == "FIRST" || type == "ACADEMY") { "Invalid team type" }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("organization_id", required(row, "organization_id", 80))
                    put("name", required(row, "name", 100))
                    put("team_type", type)
                    put("country_id", optionalString(row, "country_id"))
                    put("is_active", if (row.optBoolean("is_active", true)) 1 else 0)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["players"] = rows(root, "players") { row ->
                val birthDate = optionalString(row, "birth_date")
                if (!birthDate.isNullOrBlank()) {
                    val parsedDate = runCatching { java.time.LocalDate.parse(birthDate) }.getOrNull()
                    require(parsedDate != null && !parsedDate.isAfter(java.time.LocalDate.now())) {
                        "Player birth_date must be a valid non-future ISO date"
                    }
                }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("display_name", required(row, "display_name", 80))
                    put("birth_date", birthDate)
                    put("nationality_country_id", optionalString(row, "nationality_country_id"))
                    put("primary_role_id", optionalString(row, "primary_role_id"))
                    put("is_active", if (row.optBoolean("is_active", true)) 1 else 0)
                    put("is_fictional", if (row.optBoolean("is_fictional", false)) 1 else 0)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["player_citizenships"] = rows(root, "player_citizenships") { row ->
                ContentValues().apply {
                    put("player_id", required(row, "player_id", 80))
                    put("country_id", required(row, "country_id", 2))
                    put("is_primary", if (row.optBoolean("is_primary", false)) 1 else 0)
                }
            }
            counts["player_attributes"] = rows(root, "player_attributes") { row ->
                val value = row.getInt("value")
                require(value in 1..100) { "Player attribute must be between 1 and 100" }
                ContentValues().apply {
                    put("player_id", required(row, "player_id", 80))
                    put("attribute_key", required(row, "attribute_key", 60))
                    put("value", value)
                }
            }
            counts["heroes"] = rows(root, "heroes") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("display_name", required(row, "display_name", 80))
                    put("is_active", if (row.optBoolean("is_active", true)) 1 else 0)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["player_hero_proficiency"] = rows(root, "player_hero_proficiency") { row ->
                val value = row.getInt("proficiency")
                require(value in 1..100) { "Hero proficiency must be between 1 and 100" }
                ContentValues().apply {
                    put("player_id", required(row, "player_id", 80))
                    put("hero_id", required(row, "hero_id", 80))
                    put("proficiency", value)
                }
            }
            counts["staff"] = rows(root, "staff") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("display_name", required(row, "display_name", 80))
                    put("specialization", required(row, "specialization", 60))
                    put("country_id", optionalString(row, "country_id"))
                    put("is_fictional", if (row.optBoolean("is_fictional", false)) 1 else 0)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["staff_attributes"] = rows(root, "staff_attributes") { row ->
                val value = row.getInt("value")
                require(value in 1..100) { "Staff attribute must be between 1 and 100" }
                ContentValues().apply {
                    put("staff_id", required(row, "staff_id", 80))
                    put("attribute_key", required(row, "attribute_key", 60))
                    put("value", value)
                }
            }
            counts["team_staff"] = rows(root, "team_staff") { row ->
                ContentValues().apply {
                    put("team_id", required(row, "team_id", 80))
                    put("staff_id", required(row, "staff_id", 80))
                    put("role", required(row, "role", 60))
                    put("starts_at", row.getLong("starts_at"))
                    put("ends_at", if (row.has("ends_at")) row.getLong("ends_at") else null)
                }
            }
            counts["roster_registrations"] = rows(root, "roster_registrations") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("team_id", required(row, "team_id", 80))
                    put("player_id", required(row, "player_id", 80))
                    put("competition_season_id", required(row, "competition_season_id", 80))
                    put("registered_at", row.getLong("registered_at"))
                    put("released_at", if (row.has("released_at")) row.getLong("released_at") else null)
                }
            }
            counts["sponsors"] = rows(root, "sponsors") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("name", required(row, "name", 100))
                    put("industry", optionalString(row, "industry"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["competitions"] = rows(root, "competitions") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("name", required(row, "name", 120))
                    put("region_id", optionalString(row, "region_id"))
                    put("country_id", optionalString(row, "country_id"))
                    put("tier", row.optString("tier", "PRO"))
                    put("is_active", if (row.optBoolean("is_active", true)) 1 else 0)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }

            counts["facilities"] = rows(root, "facilities") { row ->
                val level = row.getInt("level")
                val condition = row.getInt("condition_percent")
                require(level >= 0 && condition in 0..100) { "Invalid facility level or condition" }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("organization_id", required(row, "organization_id", 80))
                    put("facility_type", required(row, "facility_type", 60))
                    put("level", level)
                    put("condition_percent", condition)
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["news_items"] = rows(root, "news_items") { row ->
                ContentValues().apply {
                    put("id", recordId(row))
                    put("headline", required(row, "headline", 200))
                    put("body", optionalString(row, "body"))
                    put("category", required(row, "category", 40))
                    put("published_at", row.getLong("published_at"))
                    put("organization_id", optionalString(row, "organization_id"))
                    put("team_id", optionalString(row, "team_id"))
                    put("player_id", optionalString(row, "player_id"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["rivalries"] = rows(root, "rivalries") { row ->
                val left = required(row, "organization_a_id", 80)
                val right = required(row, "organization_b_id", 80)
                val intensity = row.getInt("intensity")
                require(left != right && intensity in 1..100) { "Invalid rivalry participants or intensity" }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("organization_a_id", left)
                    put("organization_b_id", right)
                    put("intensity", intensity)
                    put("is_permanent", if (row.optBoolean("is_permanent", false)) 1 else 0)
                    put("created_at", row.getLong("created_at"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["awards"] = rows(root, "awards") { row ->
                val recipientType = required(row, "recipient_type", 20)
                ContentValues().apply {
                    put("id", recordId(row))
                    put("name", required(row, "name", 120))
                    put("season_id", optionalString(row, "season_id"))
                    put("recipient_type", recipientType)
                    put("recipient_id", required(row, "recipient_id", 80))
                    put("awarded_at", row.getLong("awarded_at"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["hall_of_fame_entries"] = rows(root, "hall_of_fame_entries") { row ->
                val score = row.getDouble("score")
                require(score >= 0.0 && score.isFinite()) { "Invalid Hall of Fame score" }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("subject_type", required(row, "subject_type", 20))
                    put("subject_id", required(row, "subject_id", 80))
                    put("category", required(row, "category", 60))
                    put("score", score)
                    put("recorded_at", row.getLong("recorded_at"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }
            counts["records"] = rows(root, "records") { row ->
                val value = row.getDouble("value")
                require(value.isFinite()) { "Invalid record value" }
                ContentValues().apply {
                    put("id", recordId(row))
                    put("record_key", required(row, "record_key", 80))
                    put("subject_type", required(row, "subject_type", 20))
                    put("subject_id", required(row, "subject_id", 80))
                    put("value", value)
                    put("achieved_at", row.getLong("achieved_at"))
                    put("season_id", optionalString(row, "season_id"))
                    put("source_id", sourceId)
                    put("package_id", packageId)
                }
            }

            db.execSQL(
                "INSERT INTO import_history(package_id,package_version,checksum_sha256,imported_at,result) VALUES(?,?,?,?,?)",
                arrayOf(packageId, version, checksum, System.currentTimeMillis(), "SUCCESS")
            )
            validateActiveRosterSizes(rosterValidationMode, packageId)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return PackageImportResult(packageId, version, counts, checksum)
    }

    private fun validateActiveRosterSizes(mode: String, packageId: String) {
        // Career-created teams must contain 6–10 players. Historical/professional reference
        // snapshots may legitimately publish five-player lineups; this exception is limited
        // to imported reference packages and does not weaken career roster validation.
        val minimumSize = if (mode == "REFERENCE_SNAPSHOT") 5 else 6
        db.rawQuery(
            """
            SELECT rr.team_id, rr.competition_season_id, COUNT(DISTINCT rr.player_id)
            FROM roster_registrations rr
            INNER JOIN teams t ON t.id=rr.team_id
            WHERE rr.released_at IS NULL AND t.package_id=?
            GROUP BY rr.team_id, rr.competition_season_id
            HAVING COUNT(DISTINCT rr.player_id) < $minimumSize OR COUNT(DISTINCT rr.player_id) > 10
            LIMIT 1
            """.trimIndent(),
            arrayOf(packageId)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                throw IllegalArgumentException(
                    "Active roster for team ${cursor.getString(0)} in season ${cursor.getString(1)} " +
                        "must contain ${minimumSize}–10 players for $mode; found ${cursor.getInt(2)}"
                )
            }
        }
    }

    private fun requirePackageCanBeReplaced(packageId: String) {
        val referenceQueries = listOf(
            """SELECT 1 FROM career_context cc JOIN organizations o ON o.id=cc.current_organization_id WHERE o.package_id=? LIMIT 1""",
            """SELECT 1 FROM team_roster_memberships rm JOIN teams t ON t.id=rm.team_id JOIN players p ON p.id=rm.player_id
               WHERE t.package_id=? OR p.package_id=? LIMIT 1""",
            """SELECT 1 FROM contracts c JOIN organizations o ON o.id=c.organization_id JOIN players p ON p.id=c.player_id
               WHERE o.package_id=? OR p.package_id=? LIMIT 1""",
            """SELECT 1 FROM team_staff ts JOIN teams t ON t.id=ts.team_id JOIN staff s ON s.id=ts.staff_id
               WHERE t.package_id=? OR s.package_id=? LIMIT 1""",
            """SELECT 1 FROM staff_contract_terms sc JOIN staff s ON s.id=sc.staff_id JOIN organizations o ON o.id=sc.organization_id
               WHERE s.package_id=? OR o.package_id=? LIMIT 1""",
            """SELECT 1 FROM competition_entries ce JOIN teams t ON t.id=ce.team_id WHERE t.package_id=? LIMIT 1""",
            """SELECT 1 FROM career_slot_replacements csr JOIN organizations o
               ON o.id=csr.new_organization_id OR o.id=csr.replaced_organization_id
               WHERE o.package_id=? LIMIT 1""",
            """SELECT 1 FROM team_lineup_members lm JOIN teams t ON t.id=lm.team_id JOIN players p ON p.id=lm.player_id
               WHERE t.package_id=? OR p.package_id=? LIMIT 1""",
            """SELECT 1 FROM match_player_stats ms JOIN players p ON p.id=ms.player_id WHERE p.package_id=? LIMIT 1"""
        )
        val referenced = referenceQueries.any { query ->
            val args = Array(query.count { it == '?' }) { packageId }
            db.rawQuery(query, args).use { it.moveToFirst() }
        }
        require(!referenced) {
            "This package is referenced by career roster, contract, staff, lineup or match data. It cannot be replaced in place; use a new package ID to preserve existing careers."
        }
    }

    private fun deleteExistingPackageRows(packageId: String) {
        val packageArgs = arrayOf(packageId)
        db.delete("ownership_history",
            "organization_id IN (SELECT id FROM organizations WHERE package_id=?) OR owner_id IN (SELECT id FROM owners WHERE package_id=?)",
            arrayOf(packageId, packageId))
        db.delete("player_citizenships", "player_id IN (SELECT id FROM players WHERE package_id=?)", packageArgs)
        db.delete("player_attributes", "player_id IN (SELECT id FROM players WHERE package_id=?)", packageArgs)
        db.delete("player_hero_proficiency",
            "player_id IN (SELECT id FROM players WHERE package_id=?) OR hero_id IN (SELECT id FROM heroes WHERE package_id=?)",
            arrayOf(packageId, packageId))
        db.delete("staff_attributes", "staff_id IN (SELECT id FROM staff WHERE package_id=?)", packageArgs)
        db.delete("team_staff",
            "team_id IN (SELECT id FROM teams WHERE package_id=?) OR staff_id IN (SELECT id FROM staff WHERE package_id=?)",
            arrayOf(packageId, packageId))
        db.delete("roster_registrations",
            "team_id IN (SELECT id FROM teams WHERE package_id=?) OR player_id IN (SELECT id FROM players WHERE package_id=?)",
            arrayOf(packageId, packageId))
        listOf("news_items", "rivalries", "awards", "hall_of_fame_entries", "records", "facilities",
            "sponsors", "staff", "players", "teams", "owners", "organizations").forEach { table ->
            db.delete(table, "package_id=?", packageArgs)
        }
        db.delete("import_history", "package_id=?", packageArgs)
        db.delete("database_packages", "package_id=?", packageArgs)
    }

    private fun rows(
        root: JSONObject,
        table: String,
        map: (JSONObject) -> ContentValues
    ): Int {
        val array = root.optJSONArray(table) ?: return 0
        require(array.length() <= MAX_ROWS) { "Too many $table records" }
        for (index in 0 until array.length()) {
            val row = try {
                array.getJSONObject(index)
            } catch (exception: org.json.JSONException) {
                throw IllegalArgumentException("Invalid $table[$index] record", exception)
            }
            try {
                db.insertOrThrow(table, null, map(row))
            } catch (exception: org.json.JSONException) {
                throw IllegalArgumentException("Invalid $table[$index] record: ${exception.message}", exception)
            } catch (exception: android.database.sqlite.SQLiteConstraintException) {
                val identity = row.optString("id").takeIf { it.isNotBlank() }
                    ?: listOf("team_id", "player_id", "staff_id")
                        .mapNotNull { key -> row.optString(key).takeIf { it.isNotBlank() }?.let { "$key=$it" } }
                        .joinToString(",")
                throw IllegalStateException(
                    "SQLite constraint importing $table[$index] $identity in package ${row.optString("package_id")}: ${exception.message}; row=$row",
                    exception
                )
            }
        }
        return array.length()
    }

    private fun optionalString(row: JSONObject, key: String): String? {
        if (!row.has(key) || row.isNull(key)) return null
        return row.optString(key).trim().takeIf { it.isNotEmpty() }
    }

    private fun recordId(row: JSONObject): String =
        required(row, "id", 80).also { require(ID.matches(it)) { "Invalid record id" } }

    private fun required(row: JSONObject, key: String, max: Int): String =
        row.getString(key).trim().also {
            require(it.isNotBlank() && it.length <= max) { "Invalid $key" }
        }

    private fun compareVersions(left: String, right: String): Int {
        val a = left.substringBefore('-').substringBefore('+').split('.').map(String::toInt)
        val b = right.substringBefore('-').substringBefore('+').split('.').map(String::toInt)
        for (index in 0..2) {
            val result = a[index].compareTo(b[index])
            if (result != 0) return result
        }
        return 0
    }

    companion object {
        const val SUPPORTED_SCHEMA = 1
        private const val CURRENT_GAME_VERSION = "0.1.0"
        private const val MAX_PACKAGE_BYTES = 20 * 1024 * 1024
        private const val MAX_ROWS = 50_000
        private val ID = Regex("^[A-Za-z0-9][A-Za-z0-9._:-]{0,79}$")
        private val SEMVER = Regex("^\\d+\\.\\d+\\.\\d+(?:[-+][A-Za-z0-9.-]+)?$")
    }
}
