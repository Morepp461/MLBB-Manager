package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import java.util.UUID
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max

data class Stage7FinanceSummary(val balanceUsd: Long, val incomeUsd: Long, val expenseUsd: Long, val debtUsd: Long, val status: String)
data class Stage7PrizeSplitProfile(val playerPercent: Int, val staffPercent: Int, val seasonNumber: Int, val seasonLocked: Boolean, val lockedPlayerPercent: Int? = null, val lockedStaffPercent: Int? = null)
data class Stage7PrizeDistribution(val eventId: String, val prizeUsd: Long, val playerPayoutUsd: Long, val staffPayoutUsd: Long, val retainedUsd: Long, val playerPercent: Int, val staffPercent: Int)
data class Stage7DebtSummary(val id: String, val lender: String, val outstandingUsd: Long, val interestUsd: Long, val paymentUsd: Long, val status: String, val maturityAt: Long)
data class Stage7SponsorSummary(val id: String, val sponsorName: String, val annualValueUsd: Long, val targetType: String, val targetValue: Int, val startsAt: Long, val endsAt: Long, val status: String)
data class Stage7LedgerItem(val type: String, val category: String, val amountUsd: Long, val direction: String, val description: String, val occurredAt: Long)
data class Stage7TickResult(val tickId: String, val processedOrganizations: Int, val eventsCreated: Int, val seed: Long)
data class Stage7NewsItem(val headline: String, val body: String, val category: String, val occurredAt: Long)
data class Stage7HistoryItem(val title: String, val eventType: String, val entityType: String, val entityId: String, val occurredAt: Long)
data class Stage7AwardItem(val awardKey: String, val recipientType: String, val recipientId: String, val season: Int, val score: Double, val rationale: String)
data class Stage7RecordItem(val recordKey: String, val entityType: String, val entityId: String, val value: Double, val season: Int?, val achievedAt: Long)
data class Stage7HallOfFameItem(val entityType: String, val entityId: String, val score: Double, val inductedAt: Long, val rationale: String)
data class Stage7RivalryItem(val teamAId: String, val teamBId: String, val intensity: Int, val meetings: Int, val finals: Int, val teamAWins: Int, val teamBWins: Int)
data class Stage7ValidationIssue(val path: String, val message: String)
data class Stage7RegenResult(val total: Int, val local: Int, val professionalCountry: Int, val noProfessionalLeague: Int, val seasonNumber: Int, val seed: Long)
data class SaveSnapshotResult(val saveId: String, val snapshotId: String, val checksumSha256: String, val createdAt: Long)
data class Stage7PackageSummary(val packageId: String, val version: String, val author: String, val isActive: Boolean, val recordCount: Int)

/**
 * Career-scoped Stage 7 domain operations. All state transitions are transactional and
 * every generated world event records its seed and engine version for deterministic replay.
 */
class Stage7SystemsStore(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val helper = GameDatabase(context.applicationContext)
    private val engineVersion = "world-1"

    fun duplicateCommunityPackageJson(json: String, newPackageId: String): String {
        require(Regex("^[A-Za-z0-9][A-Za-z0-9._:-]{0,79}$").matches(newPackageId)) { "Invalid duplicate package ID" }
        val root = org.json.JSONObject(json)
        val manifest = root.getJSONObject("manifest")
        manifest.put("package_id", newPackageId)
        val collections = listOf(
            "organizations", "owners", "ownership_history", "teams", "players", "player_citizenships",
            "player_attributes", "heroes", "player_hero_proficiency", "staff", "staff_attributes",
            "team_staff", "roster_registrations", "sponsors", "competitions", "facilities",
            "news_items", "rivalries", "awards", "hall_of_fame_entries", "records"
        )
        val idMaps = mutableMapOf<String, Map<String, String>>()
        collections.forEach { collection ->
            val rows = root.optJSONArray(collection) ?: return@forEach
            val mapping = mutableMapOf<String, String>()
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val oldId = row.optString("id")
                if (oldId.isNotBlank()) {
                    val digest = sha256("$newPackageId|$collection|$oldId".toByteArray(Charsets.UTF_8)).take(16)
                    mapping[oldId] = "${newPackageId.take(16)}:${collection.take(8)}:$digest"
                }
            }
            idMaps[collection] = mapping
        }
        fun remap(collection: String, value: String?): String? =
            if (value == null) null else idMaps[collection]?.get(value) ?: value
        fun remapField(array: org.json.JSONArray?, field: String, target: String) {
            if (array == null) return
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                if (!row.isNull(field)) row.put(field, remap(target, row.optString(field)))
            }
        }
        collections.forEach { collection ->
            val rows = root.optJSONArray(collection) ?: return@forEach
            val mapping = idMaps[collection].orEmpty()
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val oldId = row.optString("id")
                if (oldId.isNotBlank()) mapping[oldId]?.let { row.put("id", it) }
            }
        }
        remapField(root.optJSONArray("ownership_history"), "organization_id", "organizations")
        remapField(root.optJSONArray("ownership_history"), "owner_id", "owners")
        remapField(root.optJSONArray("teams"), "organization_id", "organizations")
        remapField(root.optJSONArray("player_citizenships"), "player_id", "players")
        remapField(root.optJSONArray("player_attributes"), "player_id", "players")
        remapField(root.optJSONArray("player_hero_proficiency"), "player_id", "players")
        remapField(root.optJSONArray("player_hero_proficiency"), "hero_id", "heroes")
        remapField(root.optJSONArray("staff_attributes"), "staff_id", "staff")
        remapField(root.optJSONArray("team_staff"), "team_id", "teams")
        remapField(root.optJSONArray("team_staff"), "staff_id", "staff")
        remapField(root.optJSONArray("roster_registrations"), "team_id", "teams")
        remapField(root.optJSONArray("roster_registrations"), "player_id", "players")
        remapField(root.optJSONArray("facilities"), "organization_id", "organizations")
        remapField(root.optJSONArray("news_items"), "organization_id", "organizations")
        remapField(root.optJSONArray("news_items"), "team_id", "teams")
        remapField(root.optJSONArray("news_items"), "player_id", "players")
        remapField(root.optJSONArray("rivalries"), "organization_a_id", "organizations")
        remapField(root.optJSONArray("rivalries"), "organization_b_id", "organizations")
        root.optJSONArray("awards")?.let { rows ->
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val target = when (row.optString("recipient_type")) {
                    "PLAYER" -> "players"; "TEAM" -> "teams"; "ORGANIZATION" -> "organizations"
                    "OWNER" -> "owners"; "STAFF" -> "staff"; else -> null
                }
                if (target != null) row.put("recipient_id", remap(target, row.optString("recipient_id")))
            }
        }
        listOf("hall_of_fame_entries", "records").forEach { collection ->
            root.optJSONArray(collection)?.let { rows ->
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val target = when (row.optString("subject_type", row.optString("entity_type"))) {
                        "PLAYER" -> "players"; "TEAM" -> "teams"; "ORGANIZATION" -> "organizations"
                        "OWNER" -> "owners"; "STAFF" -> "staff"; "HERO" -> "heroes"; else -> null
                    }
                    val field = if (collection == "records") "subject_id" else "subject_id"
                    if (target != null) row.put(field, remap(target, row.optString(field)))
                }
            }
        }
        return root.toString()
    }

    fun validateCommunityPackage(input: java.io.InputStream, replaceExisting: Boolean = false): PackageImportResult {
        val archive = CommunityPackageArchiveReader.read(input)
        val db = helper.writableDatabase
        // The importer performs the same schema, reference, roster and protected-field checks.
        // Deliberately leave the outer transaction unsuccessful so preview never mutates the database.
        db.beginTransaction()
        return try {
            DatabasePackageImporter(db).importJson(archive.json, replaceExisting)
        } finally {
            db.endTransaction()
        }
    }

    fun importCommunityPackage(input: java.io.InputStream, replaceExisting: Boolean = false): PackageImportResult {
        val archive = CommunityPackageArchiveReader.read(input)
        val db = helper.writableDatabase
        val packageRoot = java.io.File(appContext.filesDir, "community-packages")
        require(packageRoot.mkdirs() || packageRoot.isDirectory) { "Cannot create package storage" }
        val packageId = runCatching { org.json.JSONObject(archive.json).getJSONObject("manifest").getString("package_id").trim() }
            .getOrElse { throw IllegalArgumentException("Package manifest identity is invalid", it) }
        require(Regex("^[A-Za-z0-9][A-Za-z0-9._:-]{0,79}$").matches(packageId)) { "Package id is not a safe filesystem identifier" }
        val installed = db.rawQuery("SELECT 1 FROM database_packages WHERE package_id=?", arrayOf(packageId)).use { it.moveToFirst() }
        require(!installed || replaceExisting) { "Package ID is already installed. Enable replace-existing to update this package." }
        val destination = java.io.File(packageRoot, packageId)
        require(!destination.exists() || (installed && replaceExisting)) { "An orphaned package asset directory already exists; resolve it before importing." }
        val staging = java.io.File(packageRoot, ".$packageId-staging-${UUID.randomUUID()}")
        val backup = java.io.File(packageRoot, ".$packageId-backup-${UUID.randomUUID()}")
        require(staging.mkdirs()) { "Cannot create package staging directory" }
        var movedPackageFiles = false
        var movedOldPackageFiles = false
        var result: PackageImportResult? = null
        try {
            db.beginTransaction()
            try {
                java.io.File(staging, "package.json").writeText(archive.json, Charsets.UTF_8)
                if (archive.assets.isNotEmpty()) {
                    archive.assets.forEach { (assetPath, bytes) ->
                        val relative = assetPath.removePrefix("assets/")
                        val assetDirectory = java.io.File(staging, "assets")
                        val target = java.io.File(assetDirectory, relative)
                        require(target.canonicalPath.startsWith(assetDirectory.canonicalPath + java.io.File.separator)) { "Unsafe asset destination" }
                        require(target.parentFile?.mkdirs() != false) { "Cannot create asset directory" }
                        target.writeBytes(bytes)
                    }
                }
                result = DatabasePackageImporter(db).importJson(archive.json, replaceExisting)
                if (destination.exists()) {
                    require(destination.renameTo(backup)) { "Cannot stage the previous package assets for replacement" }
                    movedOldPackageFiles = true
                }
                require(staging.renameTo(destination)) { "Cannot atomically commit package files" }
                movedPackageFiles = true
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (failure: Throwable) {
            if (movedPackageFiles) destination.deleteRecursively()
            if (movedOldPackageFiles && backup.exists()) {
                require(backup.renameTo(destination)) { "Import failed and the previous package assets could not be restored: ${failure.message}" }
            }
            throw failure
        } finally {
            if (staging.exists()) staging.deleteRecursively()
            if (backup.exists() && movedPackageFiles) backup.deleteRecursively()
        }
        return requireNotNull(result)
    }

    fun availableCommunityPackages(): List<Stage7PackageSummary> {
        val db = helper.readableDatabase
        val result = mutableListOf<Stage7PackageSummary>()
        db.rawQuery("SELECT package_id,version,COALESCE(author,''),is_active FROM database_packages ORDER BY created_at DESC", null).use { cur ->
            while (cur.moveToNext()) {
                val packageId = cur.getString(0)
                var count = 0
                listOf("organizations","owners","teams","players","heroes","staff","sponsors","competitions","facilities","news_items","rivalries","awards","hall_of_fame_entries","records").forEach { table ->
                    count += db.rawQuery("SELECT COUNT(*) FROM \"$table\" WHERE package_id=?", arrayOf(packageId)).use { it.moveToFirst(); it.getInt(0) }
                }
                result += Stage7PackageSummary(packageId, cur.getString(1), cur.getString(2), cur.getInt(3) == 1, count)
            }
        }
        return result
    }

    fun activateCommunityPackage(packageId: String) {
        helper.activatePackage(packageId)
    }

    fun deleteCommunityPackage(packageId: String) {
        val db = helper.writableDatabase
        require(packageId.isNotBlank())
        db.beginTransaction()
        try {
            val active = db.rawQuery("SELECT is_active FROM database_packages WHERE package_id=?", arrayOf(packageId)).use {
                require(it.moveToFirst()) { "Package not found" }; it.getInt(0) == 1
            }
            require(!active) { "Deactivate a package before deleting it" }
            val used = listOf("organizations","owners","teams","players","heroes","staff","sponsors","competitions","facilities","news_items","rivalries","awards","hall_of_fame_entries","records").sumOf { table ->
                db.rawQuery("SELECT COUNT(*) FROM \"$table\" WHERE package_id=?", arrayOf(packageId)).use { it.moveToFirst(); it.getInt(0) }
            }
            require(used == 0) { "Package still owns $used database records; deleting it would break references" }
            val sourceId = "package:$packageId"
            db.delete("database_packages", "package_id=?", arrayOf(packageId))
            db.delete("data_sources", "source_id=?", arrayOf(sourceId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        File(appContext.filesDir, "community-packages/$packageId").deleteRecursively()
    }

    fun exportCommunityPackage(packageId: String, output: OutputStream) {
        val db = helper.readableDatabase
        val manifest = db.rawQuery(
            """SELECT p.version,p.content_schema_version,p.min_game_version,p.max_game_version,p.license_id,
                      p.author,d.source_name,d.source_url,d.notes
               FROM database_packages p JOIN data_sources d ON d.source_id=p.source_id WHERE p.package_id=?""",
            arrayOf(packageId)
        ).use {
            require(it.moveToFirst()) { "Package not found" }
            org.json.JSONObject().put("package_id", packageId).put("version", it.getString(0))
                .put("content_schema_version", it.getInt(1)).put("min_game_version", it.getString(2))
                .put("max_game_version", if (it.isNull(3)) org.json.JSONObject.NULL else it.getString(3))
                .put("license_id", it.getString(4)).put("author", it.getString(5))
                .put("source_name", it.getString(6)).put("source_url", if (it.isNull(7)) org.json.JSONObject.NULL else it.getString(7))
                .put("attribution", if (it.isNull(8)) "" else it.getString(8))
                .put("roster_validation_mode", "CAREER")
        }
        val root = org.json.JSONObject().put("manifest", manifest)
        fun ids(table: String): List<String> {
            val values = mutableListOf<String>()
            db.rawQuery("SELECT id FROM \"$table\" WHERE package_id=?", arrayOf(packageId)).use { cur -> while (cur.moveToNext()) values += cur.getString(0) }
            return values
        }
        fun addRows(key: String, table: String, where: String, args: Array<String>) {
            val array = org.json.JSONArray()
            db.rawQuery("SELECT * FROM \"$table\" WHERE $where", args).use { cur ->
                while (cur.moveToNext()) {
                    val row = org.json.JSONObject()
                    for (index in 0 until cur.columnCount) {
                        val name = cur.getColumnName(index)
                        when (cur.getType(index)) {
                            Cursor.FIELD_TYPE_NULL -> row.put(name, org.json.JSONObject.NULL)
                            Cursor.FIELD_TYPE_INTEGER -> row.put(name, cur.getLong(index))
                            Cursor.FIELD_TYPE_FLOAT -> row.put(name, cur.getDouble(index))
                            Cursor.FIELD_TYPE_BLOB -> row.put(name, org.json.JSONObject().put("__blob_base64", Base64.encodeToString(cur.getBlob(index), Base64.NO_WRAP)))
                            else -> row.put(name, cur.getString(index))
                        }
                    }
                    array.put(row)
                }
            }
            root.put(key, array)
        }
        fun inClause(values: List<String>): Pair<String, Array<String>> =
            if (values.isEmpty()) "IN (NULL)" to emptyArray() else "IN (${values.joinToString(",") { "?" }})" to values.toTypedArray()
        addRows("organizations", "organizations", "package_id=?", arrayOf(packageId))
        addRows("owners", "owners", "package_id=?", arrayOf(packageId))
        val organizationIds = ids("organizations")
        val (orgClause, orgArgs) = inClause(organizationIds)
        addRows("ownership_history", "ownership_history", "organization_id $orgClause", orgArgs)
        addRows("teams", "teams", "package_id=?", arrayOf(packageId))
        addRows("players", "players", "package_id=?", arrayOf(packageId))
        val playerIds = ids("players")
        val (playerClause, playerArgs) = inClause(playerIds)
        addRows("player_citizenships", "player_citizenships", "player_id $playerClause", playerArgs)
        addRows("player_attributes", "player_attributes", "player_id $playerClause", playerArgs)
        addRows("player_hero_proficiency", "player_hero_proficiency", "player_id $playerClause", playerArgs)
        addRows("heroes", "heroes", "package_id=?", arrayOf(packageId))
        addRows("staff", "staff", "package_id=?", arrayOf(packageId))
        val staffIds = ids("staff")
        val (staffClause, staffArgs) = inClause(staffIds)
        addRows("staff_attributes", "staff_attributes", "staff_id $staffClause", staffArgs)
        val teamIds = ids("teams")
        val (teamClause, teamArgs) = inClause(teamIds)
        addRows("team_staff", "team_staff", "team_id $teamClause", teamArgs)
        addRows("roster_registrations", "roster_registrations", "team_id $teamClause", teamArgs)
        addRows("sponsors", "sponsors", "package_id=?", arrayOf(packageId))
        addRows("competitions", "competitions", "package_id=?", arrayOf(packageId))
        addRows("facilities", "facilities", "package_id=?", arrayOf(packageId))
        addRows("news_items", "news_items", "package_id=?", arrayOf(packageId))
        addRows("rivalries", "rivalries", "package_id=?", arrayOf(packageId))
        addRows("awards", "awards", "package_id=?", arrayOf(packageId))
        addRows("hall_of_fame_entries", "hall_of_fame_entries", "package_id=?", arrayOf(packageId))
        addRows("records", "records", "package_id=?", arrayOf(packageId))
        val json = root.toString()
        val jsonBytes = json.toByteArray(Charsets.UTF_8)
        val assetRoot = File(appContext.filesDir, "community-packages/$packageId/assets")
        val assets = linkedMapOf<String, ByteArray>()
        if (assetRoot.isDirectory) assetRoot.walkTopDown().filter { it.isFile }.forEach { file ->
            val relative = file.relativeTo(File(appContext.filesDir, "community-packages/$packageId")).invariantSeparatorsPath
            require(relative.startsWith("assets/") && !relative.contains("..")) { "Unsafe package asset path" }
            require(file.length() <= 10L * 1024L * 1024L) { "Package asset exceeds 10 MiB" }
            assets[relative] = file.readBytes()
        }
        val archiveManifest = org.json.JSONObject()
            .put("format", "MLBBM-PACKAGE-1")
            .put("package_id", packageId)
            .put("version", manifest.getString("version"))
            .put("checksum_sha256", packageArchiveChecksum(jsonBytes, assets))
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(archiveManifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(jsonBytes); zip.closeEntry()
            assets.toSortedMap().forEach { (path, bytes) ->
                zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry()
            }
        }
    }

    fun currentGameDate(careerId: Long): String =
        helper.readableDatabase.rawQuery("SELECT \"current_date\" FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) runCatching { java.time.LocalDate.parse(it.getString(0)).toString() }.getOrElse { java.time.LocalDate.now().toString() }
            else java.time.LocalDate.now().toString()
        }

    fun careerOrganizationId(careerId: Long): String? =
        helper.readableDatabase.rawQuery("SELECT current_organization_id FROM career_context WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
        }

    fun latestNews(careerId: Long, limit: Int = 20): List<Stage7NewsItem> {
        require(limit in 1..100)
        val items = mutableListOf<Stage7NewsItem>()
        helper.readableDatabase.rawQuery(
            "SELECT headline,body,category,occurred_at FROM world_news WHERE career_id=? ORDER BY occurred_at DESC LIMIT ?",
            arrayOf(careerId.toString(), limit.toString())
        ).use { c -> while (c.moveToNext()) items += Stage7NewsItem(c.getString(0),c.getString(1),c.getString(2),c.getLong(3)) }
        return items
    }

    fun recentHistory(careerId: Long, limit: Int = 20): List<Stage7HistoryItem> {
        require(limit in 1..100)
        val result = mutableListOf<Stage7HistoryItem>()
        helper.readableDatabase.rawQuery(
            "SELECT title,event_type,entity_type,entity_id,occurred_at FROM world_history_events WHERE career_id=? ORDER BY occurred_at DESC,created_at DESC LIMIT ?",
            arrayOf(careerId.toString(), limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += Stage7HistoryItem(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getLong(4))
        }
        return result
    }

    fun seasonAwards(careerId: Long, limit: Int = 30): List<Stage7AwardItem> {
        require(limit in 1..100)
        val result = mutableListOf<Stage7AwardItem>()
        helper.readableDatabase.rawQuery(
            "SELECT award_key,recipient_type,recipient_id,season_number,score,rationale FROM world_awards WHERE career_id=? ORDER BY season_number DESC,created_at DESC LIMIT ?",
            arrayOf(careerId.toString(), limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += Stage7AwardItem(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getInt(3), cursor.getDouble(4), cursor.getString(5))
        }
        return result
    }

    fun careerRecords(careerId: Long, limit: Int = 30): List<Stage7RecordItem> {
        require(limit in 1..100)
        val result = mutableListOf<Stage7RecordItem>()
        helper.readableDatabase.rawQuery(
            "SELECT record_key,entity_type,entity_id,value,season_number,achieved_at FROM world_records WHERE career_id=? ORDER BY value DESC,achieved_at DESC LIMIT ?",
            arrayOf(careerId.toString(), limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += Stage7RecordItem(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getDouble(3), if (cursor.isNull(4)) null else cursor.getInt(4), cursor.getLong(5))
        }
        return result
    }

    fun hallOfFame(careerId: Long, limit: Int = 30): List<Stage7HallOfFameItem> {
        require(limit in 1..100)
        val result = mutableListOf<Stage7HallOfFameItem>()
        helper.readableDatabase.rawQuery(
            "SELECT entity_type,entity_id,score,inducted_at,rationale FROM world_hall_of_fame WHERE career_id=? ORDER BY score DESC,inducted_at DESC LIMIT ?",
            arrayOf(careerId.toString(), limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += Stage7HallOfFameItem(cursor.getString(0), cursor.getString(1), cursor.getDouble(2), cursor.getLong(3), cursor.getString(4))
        }
        return result
    }

    fun careerRivalries(careerId: Long, limit: Int = 30): List<Stage7RivalryItem> {
        require(limit in 1..100)
        val result = mutableListOf<Stage7RivalryItem>()
        helper.readableDatabase.rawQuery(
            "SELECT team_a_id,team_b_id,intensity,meetings,finals,team_a_wins,team_b_wins FROM world_rivalries WHERE career_id=? ORDER BY intensity DESC,meetings DESC LIMIT ?",
            arrayOf(careerId.toString(), limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += Stage7RivalryItem(cursor.getString(0), cursor.getString(1), cursor.getInt(2), cursor.getInt(3), cursor.getInt(4), cursor.getInt(5), cursor.getInt(6))
        }
        return result
    }

    fun financeSummary(careerId: Long, organizationId: String): Stage7FinanceSummary {
        val db = helper.readableDatabase
        val openingBalance = db.rawQuery("SELECT COALESCE(SUM(balance_usd),0) FROM finance_accounts WHERE organization_id=?", arrayOf(organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val balance = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), organizationId)).use {
            if (it.moveToFirst()) it.getLong(0) else openingBalance + db.rawQuery("SELECT COALESCE(SUM(CASE WHEN direction='INCOME' THEN amount_usd ELSE -amount_usd END),0) FROM finance_ledger WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), organizationId)).use { ledger -> ledger.moveToFirst(); ledger.getLong(0) }
        }
        val income = db.rawQuery("SELECT COALESCE(SUM(amount_usd),0) FROM finance_ledger WHERE career_id=? AND organization_id=? AND direction='INCOME'", arrayOf(careerId.toString(), organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val expense = db.rawQuery("SELECT COALESCE(SUM(amount_usd),0) FROM finance_ledger WHERE career_id=? AND organization_id=? AND direction='EXPENSE'", arrayOf(careerId.toString(), organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val debt = db.rawQuery("SELECT COALESCE(SUM(outstanding_usd+accrued_interest_usd),0) FROM organization_debts WHERE career_id=? AND organization_id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','DEFAULTED')", arrayOf(careerId.toString(), organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val status = db.rawQuery("SELECT status FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), organizationId)).use { if (it.moveToFirst()) it.getString(0) else "ACTIVE" }
        return Stage7FinanceSummary(balance, income, expense, debt, status)
    }

    fun debtSummaries(careerId: Long, organizationId: String): List<Stage7DebtSummary> {
        val result = mutableListOf<Stage7DebtSummary>()
        helper.readableDatabase.rawQuery(
            "SELECT id,lender_name,outstanding_usd,accrued_interest_usd,payment_usd,status,maturity_at FROM organization_debts WHERE career_id=? AND organization_id=? AND status<>'PAID' ORDER BY maturity_at,id",
            arrayOf(careerId.toString(), organizationId)
        ).use { cur -> while (cur.moveToNext()) result += Stage7DebtSummary(cur.getString(0),cur.getString(1),cur.getLong(2),cur.getLong(3),cur.getLong(4),cur.getString(5),cur.getLong(6)) }
        return result
    }

    fun sponsorSummaries(careerId: Long, organizationId: String): List<Stage7SponsorSummary> {
        val result = mutableListOf<Stage7SponsorSummary>()
        helper.readableDatabase.rawQuery(
            "SELECT id,sponsor_name,annual_value_usd,target_type,target_value,starts_at,ends_at,status FROM sponsor_deals WHERE career_id=? AND organization_id=? ORDER BY starts_at DESC,id",
            arrayOf(careerId.toString(), organizationId)
        ).use { cur -> while (cur.moveToNext()) result += Stage7SponsorSummary(cur.getString(0),cur.getString(1),cur.getLong(2),cur.getString(3),cur.getInt(4),cur.getLong(5),cur.getLong(6),cur.getString(7)) }
        return result
    }

    fun recentLedger(careerId: Long, organizationId: String, limit: Int = 12): List<Stage7LedgerItem> {
        val result = mutableListOf<Stage7LedgerItem>()
        helper.readableDatabase.rawQuery(
            "SELECT transaction_type,category,amount_usd,direction,description,occurred_at FROM finance_ledger WHERE career_id=? AND organization_id=? ORDER BY occurred_at DESC,id DESC LIMIT ?",
            arrayOf(careerId.toString(), organizationId, limit.coerceIn(1, 50).toString())
        ).use { cur -> while (cur.moveToNext()) result += Stage7LedgerItem(cur.getString(0),cur.getString(1),cur.getLong(2),cur.getString(3),cur.getString(4),cur.getLong(5)) }
        return result
    }

    fun currentSeasonNumber(careerId: Long): Int =
        helper.readableDatabase.rawQuery(
            "SELECT season_number FROM save_slots WHERE career_id=? ORDER BY last_saved_at DESC LIMIT 1",
            arrayOf(careerId.toString())
        ).use { if (it.moveToFirst()) it.getInt(0).coerceIn(1, 60) else 1 }

    fun prizeSplitProfile(careerId: Long, organizationId: String): Stage7PrizeSplitProfile {
        val db = helper.readableDatabase
        val season = currentSeasonNumber(careerId)
        val profile = db.rawQuery(
            "SELECT player_percent,staff_percent FROM organization_prize_splits WHERE career_id=? AND organization_id=?",
            arrayOf(careerId.toString(), organizationId)
        ).use { if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else 50 to 10 }
        val lockedSplit = db.rawQuery(
            "SELECT player_percent,staff_percent FROM season_prize_splits WHERE career_id=? AND organization_id=? AND season_number=?",
            arrayOf(careerId.toString(), organizationId, season.toString())
        ).use { if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else null }
        return Stage7PrizeSplitProfile(profile.first, profile.second, season, lockedSplit != null, lockedSplit?.first, lockedSplit?.second)
    }

    fun setPrizeSplitProfile(careerId: Long, organizationId: String, playerPercent: Int, staffPercent: Int): Stage7PrizeSplitProfile {
        require(playerPercent in 0..100 && staffPercent in 0..100 && playerPercent + staffPercent <= 100) {
            "Player and staff prize shares must total no more than 100%"
        }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareerOrganization(db, careerId, organizationId)
            db.insertWithOnConflict("organization_prize_splits", null, ContentValues().apply {
                put("career_id", careerId); put("organization_id", organizationId)
                put("player_percent", playerPercent); put("staff_percent", staffPercent)
                put("updated_at", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return prizeSplitProfile(careerId, organizationId)
    }

    fun lockSeasonPrizeSplit(careerId: Long, organizationId: String, seasonNumber: Int = currentSeasonNumber(careerId)): Stage7PrizeSplitProfile {
        require(seasonNumber in 1..60) { "Season number must be between 1 and 60" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareerOrganization(db, careerId, organizationId)
            val profile = db.rawQuery(
                "SELECT player_percent,staff_percent FROM organization_prize_splits WHERE career_id=? AND organization_id=?",
                arrayOf(careerId.toString(), organizationId)
            ).use { if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else 50 to 10 }
            db.insertWithOnConflict("season_prize_splits", null, ContentValues().apply {
                put("career_id", careerId); put("organization_id", organizationId); put("season_number", seasonNumber)
                put("player_percent", profile.first); put("staff_percent", profile.second); put("locked_at", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_IGNORE)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        val locked = db.rawQuery(
            "SELECT player_percent,staff_percent FROM season_prize_splits WHERE career_id=? AND organization_id=? AND season_number=?",
            arrayOf(careerId.toString(), organizationId, seasonNumber.toString())
        ).use { require(it.moveToFirst()); it.getInt(0) to it.getInt(1) }
        val profileAfterLock = prizeSplitProfile(careerId, organizationId)
        return profileAfterLock.copy(seasonNumber = seasonNumber, seasonLocked = true,
            lockedPlayerPercent = locked.first, lockedStaffPercent = locked.second)
    }

    private fun ensureSeasonPrizeSplits(db: SQLiteDatabase, careerId: Long, seasonNumber: Int, lockedAt: Long) {
        val organizationIds = mutableListOf<String>()
        db.rawQuery("SELECT organization_id FROM career_organization_boards WHERE career_id=? ORDER BY organization_id",
            arrayOf(careerId.toString())).use { cursor -> while (cursor.moveToNext()) organizationIds += cursor.getString(0) }
        organizationIds.forEach { organizationId ->
            val profile = db.rawQuery(
                "SELECT player_percent,staff_percent FROM organization_prize_splits WHERE career_id=? AND organization_id=?",
                arrayOf(careerId.toString(), organizationId)
            ).use { if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else 50 to 10 }
            db.insertWithOnConflict("season_prize_splits", null, ContentValues().apply {
                put("career_id", careerId); put("organization_id", organizationId); put("season_number", seasonNumber)
                put("player_percent", profile.first); put("staff_percent", profile.second); put("locked_at", lockedAt)
            }, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun settleTournamentPrize(
        careerId: Long, organizationId: String, seasonNumber: Int, sourceId: String, prizeUsd: Long,
        occurredAt: Long = System.currentTimeMillis()
    ): Stage7PrizeDistribution {
        require(seasonNumber in 1..60 && sourceId.isNotBlank() && prizeUsd > 0) { "Invalid tournament prize details" }
        val db = helper.writableDatabase
        val eventId = UUID.randomUUID().toString()
        lateinit var distribution: Stage7PrizeDistribution
        db.beginTransaction()
        try {
            requireCareerOrganization(db, careerId, organizationId)
            val alreadyRecorded = db.rawQuery(
                "SELECT 1 FROM prize_distribution_events WHERE career_id=? AND source_id=?",
                arrayOf(careerId.toString(), sourceId)
            ).use { it.moveToFirst() }
            require(!alreadyRecorded) { "This tournament prize has already been distributed" }
            val currentProfile = db.rawQuery(
                "SELECT player_percent,staff_percent FROM organization_prize_splits WHERE career_id=? AND organization_id=?",
                arrayOf(careerId.toString(), organizationId)
            ).use { if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else 50 to 10 }
            db.insertWithOnConflict("season_prize_splits", null, ContentValues().apply {
                put("career_id", careerId); put("organization_id", organizationId); put("season_number", seasonNumber)
                put("player_percent", currentProfile.first); put("staff_percent", currentProfile.second); put("locked_at", occurredAt)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            val split = db.rawQuery(
                "SELECT player_percent,staff_percent FROM season_prize_splits WHERE career_id=? AND organization_id=? AND season_number=?",
                arrayOf(careerId.toString(), organizationId, seasonNumber.toString())
            ).use { require(it.moveToFirst()); it.getInt(0) to it.getInt(1) }
            val playerPayout = (prizeUsd / 100L) * split.first + (prizeUsd % 100L) * split.first / 100L
            val staffPayout = (prizeUsd / 100L) * split.second + (prizeUsd % 100L) * split.second / 100L
            val retained = prizeUsd - playerPayout - staffPayout
            insertLedger(db, careerId, organizationId, sourceId, "TOURNAMENT_PRIZE", "PRIZE", prizeUsd, "INCOME",
                "Tournament prize received: $sourceId", occurredAt)
            if (playerPayout > 0) insertLedger(db, careerId, organizationId, sourceId, "PLAYER_PRIZE_DISTRIBUTION", "PRIZE_DISTRIBUTION",
                playerPayout, "EXPENSE", "Player prize distribution: $sourceId", occurredAt)
            if (staffPayout > 0) insertLedger(db, careerId, organizationId, sourceId, "STAFF_PRIZE_DISTRIBUTION", "PRIZE_DISTRIBUTION",
                staffPayout, "EXPENSE", "Staff prize distribution: $sourceId", occurredAt)
            db.insertOrThrow("prize_distribution_events", null, ContentValues().apply {
                put("id", eventId); put("career_id", careerId); put("organization_id", organizationId)
                put("season_number", seasonNumber); put("source_id", sourceId); put("prize_usd", prizeUsd)
                put("player_payout_usd", playerPayout); put("staff_payout_usd", staffPayout)
                put("organization_retained_usd", retained); put("occurred_at", occurredAt)
            })
            val moraleDelta = when {
                split.first < 15 -> -5
                split.first > 70 -> 3
                else -> 1
            }
            val motivationDelta = when {
                split.first < 15 -> -4
                split.first > 70 -> 5
                else -> 2
            }
            val fatigueDelta = if (split.first > 70) 2 else 0
            val burnoutDelta = if (split.first > 70) 1 else 0
            db.execSQL(
                """UPDATE player_development_profiles
                   SET morale=MAX(0,MIN(100,morale+?)), motivation=MAX(0,MIN(100,motivation+?)),
                       fatigue=MAX(0,MIN(100,fatigue+?)), burnout=MAX(0,MIN(100,burnout+?)), updated_at=?
                   WHERE player_id IN (
                       SELECT DISTINCT m.player_id FROM team_roster_memberships m
                       JOIN teams t ON t.id=m.team_id
                       WHERE t.organization_id=? AND m.left_at IS NULL
                   )""",
                arrayOf(moraleDelta, motivationDelta, fatigueDelta, burnoutDelta, occurredAt, organizationId)
            )
            val staffPerformanceDelta = when {
                split.second < 5 -> -2
                split.second > 40 -> 2
                else -> 1
            }
            val staffWorkloadDelta = if (split.second > 40) 3 else 0
            db.execSQL(
                """UPDATE staff_contract_terms
                   SET performance=MAX(1,MIN(100,performance+?)), workload=MAX(0,MIN(100,workload+?))
                   WHERE organization_id=? AND starts_at<=? AND ends_at>=?""",
                arrayOf(staffPerformanceDelta, staffWorkloadDelta, organizationId, occurredAt, occurredAt)
            )
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId)
                put("event_type", "PRIZE_DISTRIBUTION"); put("entity_type", "ORGANIZATION"); put("entity_id", organizationId)
                put("occurred_at", occurredAt); put("season_number", seasonNumber)
                put("title", "Tournament prize distributed")
                put("payload_json", org.json.JSONObject().put("source_id", sourceId).put("prize_usd", prizeUsd)
                    .put("player_percent", split.first).put("staff_percent", split.second)
                    .put("player_payout_usd", playerPayout).put("staff_payout_usd", staffPayout)
                    .put("organization_retained_usd", retained).toString())
                put("engine_version", "stage7-prize-split-v1"); put("created_at", System.currentTimeMillis())
            })
            distribution = Stage7PrizeDistribution(eventId, prizeUsd, playerPayout, staffPayout, retained, split.first, split.second)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return distribution
    }

    fun postFinanceTransaction(
        careerId: Long, organizationId: String, type: String, category: String,
        amountUsd: Long, direction: String, description: String, occurredAt: Long = System.currentTimeMillis(),
        referenceType: String? = null, referenceId: String? = null
    ): String {
        require(amountUsd > 0) { "Transaction amount must be positive" }
        require(direction == "INCOME" || direction == "EXPENSE") { "Invalid transaction direction" }
        require(type.isNotBlank() && category.isNotBlank() && description.isNotBlank())
        val db = helper.writableDatabase
        val id = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireCareerOrganization(db, careerId, organizationId)
            db.insertOrThrow("finance_ledger", null, ContentValues().apply {
                put("id", id); put("career_id", careerId); put("organization_id", organizationId)
                put("transaction_type", type); put("category", category); put("amount_usd", amountUsd)
                put("direction", direction); put("occurred_at", occurredAt); put("description", description)
                put("reference_type", referenceType); put("reference_id", referenceId)
            })
            updateCashBalance(db, careerId, organizationId, amountUsd, direction, occurredAt)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return id
    }

    fun createDebt(
        careerId: Long, organizationId: String, lenderName: String, principalUsd: Long, annualInterestBps: Int,
        paymentUsd: Long, startsAt: Long, maturityAt: Long
    ): String {
        require(lenderName.isNotBlank() && principalUsd > 0 && paymentUsd >= 0)
        require(annualInterestBps in 0..100000 && maturityAt >= startsAt)
        val db = helper.writableDatabase
        val id = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            requireOrganization(db, organizationId)
            db.insertOrThrow("organization_debts", null, ContentValues().apply {
                put("id", id); put("career_id", careerId); put("organization_id", organizationId); put("lender_name", lenderName)
                put("principal_usd", principalUsd); put("outstanding_usd", principalUsd)
                put("annual_interest_bps", annualInterestBps); put("payment_usd", paymentUsd)
                put("starts_at", startsAt); put("maturity_at", maturityAt); put("status", "ACTIVE")
                put("last_interest_at", startsAt); put("created_at", System.currentTimeMillis())
            })
            insertLedger(db, careerId, organizationId, id, "LOAN_PROCEEDS", "LOAN", principalUsd, "INCOME", "Loan principal received", startsAt)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return id
    }

    fun payDebt(careerId: Long, debtId: String, amountUsd: Long, paidAt: Long = System.currentTimeMillis()): Long {
        require(amountUsd > 0)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val debt = db.rawQuery("SELECT outstanding_usd,accrued_interest_usd,organization_id,maturity_at,status FROM organization_debts WHERE career_id=? AND id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','DEFAULTED')", arrayOf(careerId.toString(), debtId)).use {
                require(it.moveToFirst()) { "Debt is not active" }
                arrayOf(it.getLong(0).toString(),it.getLong(1).toString(),it.getString(2),it.getLong(3).toString(),it.getString(4))
            }
            require(amountUsd <= debt[0].toLong() + debt[1].toLong()) { "Payment exceeds outstanding principal and accrued interest" }
            val interestPaid = minOf(amountUsd, debt[1].toLong())
            val principalPaid = amountUsd - interestPaid
            val remainingPrincipal = debt[0].toLong() - principalPaid
            val remainingInterest = debt[1].toLong() - interestPaid
            db.insertOrThrow("debt_payments", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("debt_id", debtId); put("amount_usd", amountUsd)
                put("principal_usd", principalPaid); put("interest_usd", interestPaid); put("paid_at", paidAt)
            })
            db.update("organization_debts", ContentValues().apply {
                put("outstanding_usd", remainingPrincipal); put("accrued_interest_usd", remainingInterest)
                put("status", when { remainingPrincipal == 0L && remainingInterest == 0L -> "PAID"; debt[4] == "DEFAULTED" -> "DEFAULTED"; debt[4] == "RESTRUCTURED" -> "RESTRUCTURED"; paidAt > debt[3].toLong() -> "DELINQUENT"; else -> "ACTIVE" })
            }, "career_id=? AND id=?", arrayOf(careerId.toString(), debtId))
            if (principalPaid > 0) insertLedger(db, careerId, debt[2], debtId, "DEBT_PRINCIPAL_PAYMENT", "DEBT", principalPaid, "EXPENSE", "Loan principal repayment", paidAt, affectsCash = false)
            updateCashBalance(db, careerId, debt[2], amountUsd, "EXPENSE", paidAt)
            db.setTransactionSuccessful()
            return remainingPrincipal + remainingInterest
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    fun addSponsorDeal(
        careerId: Long, organizationId: String, sponsorName: String, annualValueUsd: Long, signingBonusUsd: Long,
        targetType: String, targetValue: Int, startsAt: Long, endsAt: Long, penaltyUsd: Long = 0
    ): String {
        require(sponsorName.isNotBlank() && targetType.isNotBlank())
        require(annualValueUsd >= 0 && signingBonusUsd >= 0 && penaltyUsd >= 0 && endsAt >= startsAt)
        val db = helper.writableDatabase
        val id = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            requireOrganization(db, organizationId)
            db.insertOrThrow("sponsor_deals", null, ContentValues().apply {
                put("id", id); put("career_id", careerId); put("organization_id", organizationId); put("sponsor_name", sponsorName)
                put("annual_value_usd", annualValueUsd); put("signing_bonus_usd", signingBonusUsd)
                put("target_type", targetType); put("target_value", targetValue); put("penalty_usd", penaltyUsd)
                put("starts_at", startsAt); put("ends_at", endsAt); put("status", "ACTIVE")
                put("created_at", System.currentTimeMillis())
            })
            if (signingBonusUsd > 0) {
                insertLedger(db, careerId, organizationId, id, "SPONSOR_SIGNING", "SPONSOR", signingBonusUsd, "INCOME", "Sponsor signing bonus", startsAt)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return id
    }

    fun renewSponsorDeal(careerId: Long, dealId: String, requestedStartAt: Long, durationDays: Long = 365L): String {
        require(durationDays in 1L..36_500L) { "Sponsor renewal duration is invalid" }
        val db = helper.readableDatabase
        val previous = db.rawQuery(
            "SELECT organization_id,sponsor_name,annual_value_usd,signing_bonus_usd,target_type,target_value,penalty_usd,ends_at,status FROM sponsor_deals WHERE career_id=? AND id=?",
            arrayOf(careerId.toString(), dealId)
        ).use { cursor ->
            require(cursor.moveToFirst()) { "Sponsor deal not found" }
            listOf(cursor.getString(0), cursor.getString(1), cursor.getLong(2).toString(),
                cursor.getLong(3).toString(), cursor.getString(4), cursor.getInt(5).toString(),
                cursor.getLong(6).toString(), cursor.getLong(7).toString(), cursor.getString(8))
        }
        require(previous[8] == "COMPLETED") { "Only completed sponsor deals can be renewed" }
        val startsAt = maxOf(requestedStartAt, previous[7].toLong() + 1L)
        val endsAt = startsAt + durationDays * 86_400_000L
        require(endsAt >= startsAt) { "Sponsor renewal date overflow" }
        return addSponsorDeal(
            careerId, previous[0], previous[1], previous[2].toLong(), previous[3].toLong(),
            previous[4], previous[5].toInt(), startsAt, endsAt, previous[6].toLong()
        )
    }

    /**
     * Processes one world date. AI choices use a career/date/seed-derived stream and only
     * legal, existing organizations are considered. It never mutates official rules or slots.
     */
    fun advanceWorldTick(careerId: Long, tickDate: String, seed: Long): Stage7TickResult {
        val parsedDate = runCatching { java.time.LocalDate.parse(tickDate) }.getOrNull()
            ?: throw IllegalArgumentException("Date must be a valid ISO calendar date")
        // Simulation decisions are evaluated at the in-game date, not the device wall clock.
        val simulatedAt = parsedDate.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val simulationDate = parsedDate.toString()
        val db = helper.writableDatabase
        val careerSave = db.rawQuery("SELECT season_number,archive_status,\"current_date\" FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst()) Triple(it.getInt(0), it.getString(1), if (it.isNull(2)) "" else it.getString(2)) else null
        }
        require(careerSave == null || (careerSave.first <= 60 && careerSave.second != "ARCHIVED")) { "This career has reached its final season and is archived." }
        val existing = db.rawQuery("SELECT id,seed,event_count FROM world_ticks WHERE career_id=? AND tick_date=? AND status='COMPLETED' LIMIT 1", arrayOf(careerId.toString(), parsedDate.toString())).use {
            if (it.moveToFirst()) Triple(it.getString(0), it.getLong(1), it.getInt(2)) else null
        }
        if (existing != null) {
            val count = db.rawQuery("SELECT COUNT(DISTINCT o.id) FROM organizations o JOIN teams t ON t.organization_id=o.id WHERE t.is_active=1", null).use { it.moveToFirst(); it.getInt(0) }
            return Stage7TickResult(existing.first, count, existing.third, existing.second)
        }
        if (careerSave != null && careerSave.third.isNotBlank()) {
            val nextDate = runCatching { java.time.LocalDate.parse(careerSave.third) }.getOrNull()
            require(nextDate == null || !parsedDate.isBefore(nextDate)) { "World calendar cannot move backwards from the save date." }
        }
        val tickId = UUID.randomUUID().toString()
        var organizations = 0
        var events = 0
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            ensureSeasonPrizeSplits(db, careerId, careerSave?.first?.coerceIn(1, 60) ?: 1, simulatedAt)
            db.insertOrThrow("world_ticks", null, ContentValues().apply {
                put("id", tickId); put("career_id", careerId); put("tick_date", tickDate); put("seed", seed)
                put("engine_version", engineVersion); put("status", "STARTED"); put("created_at", simulatedAt)
            })
            val orgIds = mutableListOf<String>()
            db.rawQuery("SELECT DISTINCT o.id FROM organizations o JOIN teams t ON t.organization_id=o.id WHERE t.is_active=1 ORDER BY o.id", null).use { c -> while (c.moveToNext()) orgIds += c.getString(0) }
            var state = mixSeed(seed, careerId, tickDate)
            orgIds.forEach { orgId ->
                organizations++
                state = nextRandom(state)
                val cash = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use { if (it.moveToFirst()) it.getLong(0) else db.rawQuery("SELECT COALESCE(SUM(balance_usd),0) FROM finance_accounts WHERE organization_id=?", arrayOf(orgId)).use { accounts -> accounts.moveToFirst(); accounts.getLong(0) } }
                db.insertWithOnConflict("organization_ai_profiles", null, ContentValues().apply { put("career_id", careerId); put("organization_id", orgId); put("updated_at", simulatedAt) }, SQLiteDatabase.CONFLICT_IGNORE)
                val profile = db.rawQuery("SELECT transfer_aggressiveness,academy_investment,youth_preference,board_patience,coach_stability,superstar_preference,financial_conservatism,domestic_preference,risk_tolerance FROM organization_ai_profiles WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use {
                    if (it.moveToFirst()) intArrayOf(it.getInt(0), it.getInt(1), it.getInt(2), it.getInt(3), it.getInt(4), it.getInt(5), it.getInt(6), it.getInt(7), it.getInt(8)) else intArrayOf(50, 50, 50, 50, 50, 50, 50, 50, 50)
                }
                val userOrganization = db.rawQuery("SELECT 1 FROM career_context WHERE current_organization_id=? AND employment_status='EMPLOYED' LIMIT 1", arrayOf(orgId)).use { it.moveToFirst() }
                val aiSignings = if (userOrganization) 0 else runAiOrganizationOperations(db, careerId, orgId, state, profile[0], profile[2], profile[3], cash, profile[5], profile[6], profile[7], profile[8], simulatedAt)
                val cashAfterPlayers = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use { if (it.moveToFirst()) it.getLong(0) else cash }
                val aiStaffHires = if (userOrganization) 0 else runAiStaffOperations(db, careerId, orgId, state xor 0x5A5A5A5AL, profile[1], profile[4], cashAfterPlayers, simulatedAt)
                val aiAcademySessions = if (userOrganization) 0 else runAiAcademyOperations(db, careerId, orgId, state xor 0x13579BDFL, profile[1], cashAfterPlayers, simulatedAt)
                if (aiSignings + aiStaffHires + aiAcademySessions > 0) events += aiSignings + aiStaffHires + aiAcademySessions
                val cashBeforeOperations = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use { if (it.moveToFirst()) it.getLong(0) else cash }
                val payrollDaily = db.rawQuery("SELECT COALESCE(SUM(c.salary_usd),0)/365 FROM contracts c WHERE c.organization_id=? AND c.ends_at>=?", arrayOf(orgId, simulatedAt.toString())).use { it.moveToFirst(); it.getLong(0) }
                val staffPayrollDaily = db.rawQuery("SELECT COALESCE(SUM(salary_usd),0)/365 FROM staff_contract_terms WHERE organization_id=? AND terminated_at IS NULL AND ends_at>=?", arrayOf(orgId, simulatedAt.toString())).use { it.moveToFirst(); it.getLong(0) }
                val dailyCost = 100L + ((state ushr 8) % 5000L) + (profile[1] * 10L) + payrollDaily + staffPayrollDaily
                insertLedger(db, careerId, orgId, tickId, "WORLD_OPERATIONS", "OPERATING", dailyCost, "EXPENSE", "Daily AI organization operating costs and payroll", simulatedAt, seed)
                val nextCash = cashBeforeOperations - dailyCost
                val insolvencyDays = if (nextCash < 0) {
                    db.rawQuery("SELECT insolvency_days FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use { if (it.moveToFirst()) it.getInt(0) + 1 else 1 }
                } else 0
                val priorStatus = db.rawQuery("SELECT status FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use { if (it.moveToFirst()) it.getString(0) else "ACTIVE" }
                val status = when {
                    priorStatus == "DISSOLVED" -> "DISSOLVED"
                    priorStatus == "BANKRUPT" -> "BANKRUPT"
                    insolvencyDays >= 90 -> "BANKRUPT"
                    insolvencyDays >= 30 -> "RESTRUCTURING"
                    nextCash < 0 -> "WARNING"
                    else -> "ACTIVE"
                }
                db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
                    put("career_id", careerId); put("organization_id", orgId); put("cash_balance_usd", nextCash); put("insolvency_days", insolvencyDays)
                    put("status", status); put("last_review_at", simulatedAt); put("updated_at", simulatedAt)
                }, SQLiteDatabase.CONFLICT_REPLACE)
                if (status == "BANKRUPT" && priorStatus != "BANKRUPT") {
                    resolveBankruptcy(db, careerId, orgId, simulatedAt, tickId)
                    events++
                }
                if (status == "WARNING" || status == "RESTRUCTURING") {
                    insertNews(db, careerId, orgId, "FINANCE", "Financial warning: organization under budget pressure", "The organization's operating balance is below zero. Status: $status.", 100, false, tickId, simulatedAt)
                    events++
                } else if ((state and 7L) == 0L) {
                    insertNews(db, careerId, orgId, "WORLD", "Organization review completed", "AI management reviewed its roster, staff and financial priorities.", 100, false, tickId, simulatedAt)
                    events++
                }
                if (profile[0] < 0) error("Unreachable profile state")
            }
            db.update("save_slots", ContentValues().apply {
                put("current_date", parsedDate.plusDays(1).toString())
                put("last_saved_at", simulatedAt)
            }, "career_id=?", arrayOf(careerId.toString()))
            db.update("world_ticks", ContentValues().apply {
                put("status", "COMPLETED"); put("event_count", events); put("completed_at", simulatedAt)
            }, "id=?", arrayOf(tickId))
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "WORLD_TICK")
                put("entity_type", "CAREER"); put("entity_id", careerId.toString()); put("occurred_at", simulatedAt)
                put("title", "World tick $tickDate"); put("payload_json", "{\"seed\":$seed,\"organizations\":$organizations,\"events\":$events}")
                put("seed", seed); put("engine_version", engineVersion); put("created_at", simulatedAt)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        val debtOrganizations = db.rawQuery(
            "SELECT DISTINCT organization_id FROM organization_debts WHERE career_id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','DEFAULTED')",
            arrayOf(careerId.toString())
        ).use { cur -> buildList { while (cur.moveToNext()) add(cur.getString(0)) } }
        val through = parsedDate.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() - 1L
        debtOrganizations.forEach { debtOrg -> events += runCatching { processDebtRepayments(careerId, debtOrg, through) }.getOrDefault(0) }
        db.update("world_ticks", ContentValues().apply { put("event_count", events) }, "id=?", arrayOf(tickId))
        autoSaveIfRegistered(careerId)
        return Stage7TickResult(tickId, organizations, events, seed)
    }

    fun recordRivalryMeeting(careerId: Long, teamA: String, teamB: String, winner: String?, isFinal: Boolean, importance: Int = 50): Int {
        require(teamA != teamB && importance in 0..100)
        val a = minOf(teamA, teamB); val b = maxOf(teamA, teamB)
        require(winner == null || winner == teamA || winner == teamB)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val existing = db.rawQuery("SELECT id,intensity,meetings,finals,team_a_wins,team_b_wins FROM world_rivalries WHERE career_id=? AND team_a_id=? AND team_b_id=?", arrayOf(careerId.toString(), a, b)).use {
                if (it.moveToFirst()) arrayOf(it.getString(0),it.getInt(1).toString(),it.getInt(2).toString(),it.getInt(3).toString(),it.getInt(4).toString(),it.getInt(5).toString()) else null
            }
            val id = existing?.get(0) ?: UUID.randomUUID().toString()
            val meetings = (existing?.get(2)?.toInt() ?: 0) + 1
            val finals = (existing?.get(3)?.toInt() ?: 0) + if (isFinal) 1 else 0
            val aWins = (existing?.get(4)?.toInt() ?: 0) + if (winner == a) 1 else 0
            val bWins = (existing?.get(5)?.toInt() ?: 0) + if (winner == b) 1 else 0
            val intensity = (existing?.get(1)?.toInt() ?: 0).let { minOf(100, it + max(1, importance / 10) + if (isFinal) 8 else 0) }
            db.insertWithOnConflict("world_rivalries", null, ContentValues().apply {
                put("id", id); put("career_id", careerId); put("team_a_id", a); put("team_b_id", b)
                put("rivalry_type", "DYNAMIC"); put("intensity", intensity); put("meetings", meetings)
                put("finals", finals); put("team_a_wins", aWins); put("team_b_wins", bWins)
                put("last_met_at", System.currentTimeMillis()); put("created_at", System.currentTimeMillis()); put("updated_at", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
            return intensity
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    fun evaluateSeasonHistory(careerId: Long): Int {
        val db = helper.writableDatabase
        val season = db.rawQuery("SELECT season_number FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            require(it.moveToFirst()) { "Career save slot is missing" }; it.getInt(0)
        }
        require(season in 1..60)
        val lastEvaluation = db.rawQuery("SELECT COALESCE(MAX(occurred_at),0) FROM world_history_events WHERE career_id=? AND event_type='SEASON_HISTORY_EVALUATED'", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getLong(0) }
        data class PlayerSeason(val id: String, val name: String, val games: Int, val average: Double, val kills: Int, val bestRating: Int, val bestKills: Int)
        val players = mutableListOf<PlayerSeason>()
        db.rawQuery(
            """SELECT p.id,p.display_name,COUNT(*),AVG(m.rating),SUM(m.kills),MAX(m.rating),MAX(m.kills)
               FROM match_player_stats m JOIN match_games g ON g.id=m.game_id
               JOIN match_series s ON s.id=g.series_id JOIN players p ON p.id=m.player_id
               WHERE s.career_id=? AND s.created_at>? GROUP BY p.id,p.display_name
               ORDER BY AVG(m.rating) DESC,COUNT(*) DESC,p.id""",
            arrayOf(careerId.toString(), lastEvaluation.toString())
        ).use { cur ->
            while (cur.moveToNext()) players += PlayerSeason(cur.getString(0), cur.getString(1), cur.getInt(2), cur.getDouble(3), cur.getInt(4), cur.getInt(5), cur.getInt(6))
        }
        var awards = 0
        val dbNow = System.currentTimeMillis()
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val mvp = players.filter { it.games >= 3 }.maxWithOrNull(compareBy<PlayerSeason> { it.average * 0.7 + it.games.coerceAtMost(10) * 3.0 }.thenBy { it.id })
            mvp?.let { player ->
                val score = (player.average * 0.7 + player.games.coerceAtMost(10) * 3.0).coerceAtMost(100.0)
                val inserted = db.insertWithOnConflict("world_awards", null, ContentValues().apply {
                    put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("season_number", season)
                    put("award_key", "SEASON_MVP"); put("recipient_type", "PLAYER"); put("recipient_id", player.id)
                    put("score", score); put("rationale", "Average match rating ${player.average}; ${player.games} games played.")
                    put("created_at", dbNow)
                }, SQLiteDatabase.CONFLICT_IGNORE)
                if (inserted != -1L) awards++
            }
            val topKills = players.maxWithOrNull(compareBy<PlayerSeason> { it.kills }.thenBy { it.id })
            topKills?.let { player ->
                val inserted = db.insertWithOnConflict("world_awards", null, ContentValues().apply {
                    put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("season_number", season)
                    put("award_key", "TOP_FRAGGER"); put("recipient_type", "PLAYER"); put("recipient_id", player.id)
                    put("score", player.kills.toDouble()); put("rationale", "${player.kills} kills across ${player.games} games.")
                    put("created_at", dbNow)
                }, SQLiteDatabase.CONFLICT_IGNORE)
                if (inserted != -1L) awards++
            }
            val winningTeam = db.rawQuery(
                "SELECT winner_team_id,COUNT(*) AS wins FROM match_series WHERE career_id=? AND created_at>? AND winner_team_id IS NOT NULL GROUP BY winner_team_id ORDER BY wins DESC,winner_team_id LIMIT 1",
                arrayOf(careerId.toString(), lastEvaluation.toString())
            ).use { if (it.moveToFirst()) it.getString(0) to it.getInt(1) else null }
            winningTeam?.let { (teamId, wins) ->
                val inserted = db.insertWithOnConflict("world_awards", null, ContentValues().apply {
                    put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("season_number", season)
                    put("award_key", "TEAM_OF_SEASON"); put("recipient_type", "TEAM"); put("recipient_id", teamId)
                    put("score", wins.toDouble()); put("rationale", "${wins} series won in the evaluated season.")
                    put("created_at", dbNow)
                }, SQLiteDatabase.CONFLICT_IGNORE)
                if (inserted != -1L) awards++
            }
            players.forEach { player ->
                val previousRating = db.rawQuery("SELECT COALESCE(MAX(value),0) FROM world_records WHERE career_id=? AND record_key='PLAYER_SINGLE_MATCH_RATING' AND entity_id=?", arrayOf(careerId.toString(), player.id)).use { it.moveToFirst(); it.getDouble(0) }
                if (player.bestRating.toDouble() > previousRating) {
                    db.insertOrThrow("world_records", null, ContentValues().apply {
                        put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("record_key", "PLAYER_SINGLE_MATCH_RATING")
                        put("entity_type", "PLAYER"); put("entity_id", player.id); put("value", player.bestRating.toDouble())
                        put("achieved_at", dbNow); put("season_number", season); putNull("evidence_event_id")
                    })
                }
                val previousKills = db.rawQuery("SELECT COALESCE(MAX(value),0) FROM world_records WHERE career_id=? AND record_key='PLAYER_SINGLE_MATCH_KILLS' AND entity_id=?", arrayOf(careerId.toString(), player.id)).use { it.moveToFirst(); it.getDouble(0) }
                if (player.bestKills.toDouble() > previousKills) {
                    db.insertOrThrow("world_records", null, ContentValues().apply {
                        put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("record_key", "PLAYER_SINGLE_MATCH_KILLS")
                        put("entity_type", "PLAYER"); put("entity_id", player.id); put("value", player.bestKills.toDouble())
                        put("achieved_at", dbNow); put("season_number", season); putNull("evidence_event_id")
                    })
                }
            }
            db.rawQuery(
                """SELECT p.id,p.display_name,COUNT(*),AVG(m.rating) FROM match_player_stats m
                   JOIN match_games g ON g.id=m.game_id JOIN match_series s ON s.id=g.series_id
                   JOIN players p ON p.id=m.player_id WHERE s.career_id=?
                   GROUP BY p.id,p.display_name HAVING COUNT(*)>=30 AND AVG(m.rating)>=90""",
                arrayOf(careerId.toString())
            ).use { cur ->
                while (cur.moveToNext()) {
                    val playerId = cur.getString(0)
                    val score = cur.getDouble(3)
                    db.insertWithOnConflict("world_hall_of_fame", null, ContentValues().apply {
                        put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("entity_type", "PLAYER")
                        put("entity_id", playerId); put("inducted_at", dbNow); put("score", score)
                        put("criteria_json", org.json.JSONObject().put("competitiveGames", cur.getInt(2)).put("averageRating", score).put("minimumGames", 30).put("minimumAverageRating", 90).toString())
                        put("rationale", "Career average rating reached at least 90 across 30 or more competitive games.")
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "SEASON_HISTORY_EVALUATED")
                put("entity_type", "CAREER"); put("entity_id", careerId.toString()); put("occurred_at", dbNow)
                put("title", "Season $season history evaluated")
                put("payload_json", org.json.JSONObject().put("season", season).put("awardsCreated", awards).put("playersEvaluated", players.size).toString())
                put("seed", 0); put("engine_version", engineVersion); put("created_at", dbNow)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return awards
    }

    fun generateRegeneratedPlayers(careerId: Long, count: Int = 10, seed: Long = System.currentTimeMillis()): Stage7RegenResult {
        require(count in 1..500) { "Youth intake size must be between 1 and 500" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val save = db.rawQuery("SELECT season_number,\"current_date\",archive_status FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
                if (it.moveToFirst()) Triple(it.getInt(0), it.getString(1), it.getString(2)) else Triple(1, java.time.LocalDate.now().toString(), "ACTIVE")
            }
            require(save.third != "ARCHIVED") { "Youth intake is unavailable after the final season is archived" }
            val seasonNumber = save.first.coerceIn(1, 60)
            val alreadyGenerated = db.rawQuery("SELECT 1 FROM regen_generation_log WHERE career_id=? AND season_number=?", arrayOf(careerId.toString(), seasonNumber.toString())).use { it.moveToFirst() }
            require(!alreadyGenerated) { "Youth intake has already been generated for season $seasonNumber" }
            val originCodes = if (NativeBridge.isAvailable) runCatching { NativeBridge.generateRegenOrigins(count, seed) }.getOrElse { fallbackRegenOrigins(count, seed) } else fallbackRegenOrigins(count, seed)
            require(originCodes.size == count && originCodes.all { it in 0..2 }) { "Native regeneration returned invalid origin data" }
            val localCount = originCodes.count { it == 0 }
            val proCount = originCodes.count { it == 1 }
            val noProCount = originCodes.count { it == 2 }
            val localCountry = db.rawQuery("SELECT o.country_id FROM career_context cc JOIN organizations o ON o.id=cc.current_organization_id WHERE cc.career_id=? AND o.country_id IS NOT NULL", arrayOf(careerId.toString())).use {
                if (it.moveToFirst()) it.getString(0) else null
            }
            val professionalCountries = mutableListOf<String>()
            db.rawQuery("SELECT DISTINCT country_id FROM competitions WHERE country_id IS NOT NULL AND is_active=1 AND tier='PRO' ORDER BY country_id", null).use { c -> while (c.moveToNext()) professionalCountries += c.getString(0) }
            val allCountries = mutableListOf<String>()
            db.rawQuery("SELECT id FROM countries ORDER BY id", null).use { c -> while (c.moveToNext()) allCountries += c.getString(0) }
            require(allCountries.isNotEmpty()) { "Country database is empty" }
            val homeCountry = localCountry ?: professionalCountries.firstOrNull() ?: allCountries.first()
            val noProfessionalCountries = allCountries.filterNot { it in professionalCountries }
            val random = java.util.Random(seed)
            fun pick(values: List<String>, fallback: String): String = values.getOrNull(random.nextInt(values.size.coerceAtLeast(1))) ?: fallback
            fun nameParts(countryId: String): Pair<List<String>, List<String>> {
                val samples = mutableListOf<String>()
                db.rawQuery("SELECT display_name FROM players WHERE nationality_country_id=? UNION SELECT display_name FROM staff WHERE country_id=? LIMIT 100", arrayOf(countryId, countryId)).use { c -> while (c.moveToNext()) samples += c.getString(0) }
                val fallback = when (countryId.uppercase()) {
                    "ID" -> listOf("Adi Pratama","Bima Saputra","Dimas Wijaya","Fajar Nugraha","Raka Putra")
                    "PH" -> listOf("Juan Santos","Miguel Reyes","Paolo Garcia","Luis Cruz","Marco Mendoza")
                    "MY" -> listOf("Aiman Abdullah","Amir Ismail","Hakim Rahman","Farid Hassan","Irfan Yusof")
                    "SG" -> listOf("Wei Tan","Jun Lim","Kai Lee","Zhi Ng","Hao Wong")
                    "MM" -> listOf("Aung Win","Htet Oo","Kyaw Tun","Min Hlaing","Thant Aung")
                    "KH" -> listOf("Dara Sok","Vannak Chan","Rith Chea","Sopheak Kim","Sok Heng")
                    "TH" -> listOf("Nattapong Srisai","Thanakorn Sukjai","Kittisak Chaiyaporn","Phurin Saeng","Preecha Rattanakorn")
                    "VN" -> listOf("Minh Nguyen","Quang Tran","Duc Le","Huy Pham","Bao Hoang")
                    "LA" -> listOf("Bounmy Phommasone","Kham Sisoulath","Thavone Keobounphanh","Vong Chanthavong")
                    "BN" -> listOf("Haziq Hassan","Afiq Ali","Faris Bakar","Danial Abdulrahman")
                    "TL" -> listOf("Joao Soares","Mateus Guterres","Domingos Ximenes","Afonso Belo")
                    "BR" -> listOf("Lucas Silva","Gabriel Santos","Pedro Oliveira","Matheus Costa","Rafael Souza")
                    "US" -> listOf("James Miller","Michael Johnson","Ethan Wilson","Daniel Brown","Noah Davis")
                    "DE" -> listOf("Lukas Mueller","Leon Schneider","Finn Fischer","Paul Weber","Jonas Meyer")
                    "FR" -> listOf("Lucas Martin","Hugo Bernard","Nathan Dubois","Enzo Thomas","Louis Robert")
                    "TR" -> listOf("Emir Yilmaz","Kerem Kaya","Arda Demir","Efe Sahin","Mert Celik")
                    "EG" -> listOf("Omar Hassan","Youssef Ahmed","Mahmoud Ali","Karim Ibrahim","Amir Mostafa")
                    "SA" -> listOf("Faisal Alharbi","Omar Alqahtani","Khalid Almutairi","Nasser Alzahrani","Rayan Alotaibi")
                    "IN" -> listOf("Aarav Sharma","Arjun Patel","Vihaan Singh","Aditya Kumar","Reyansh Gupta")
                    "JP" -> listOf("Haruto Sato","Yuto Suzuki","Sota Takahashi","Ren Tanaka","Minato Watanabe")
                    "KR" -> listOf("Minjun Kim","Seojun Lee","Dohyun Park","Jihoon Choi","Hyunwoo Jung")
                    "CN" -> listOf("Wei Zhang","Ming Li","Jun Wang","Hao Chen","Lei Liu")
                    else -> emptyList()
                }
                val usable = if (samples.isNotEmpty()) samples else fallback
                require(usable.isNotEmpty()) { "No nationality-appropriate name source exists for country $countryId" }
                val first = usable.map { it.trim().split(Regex("\\s+")).first() }.distinct()
                val last = usable.map { it.trim().split(Regex("\\s+")).last() }.distinct()
                return first to last
            }
            val roleIds = mutableListOf<String>()
            db.rawQuery("SELECT id FROM game_roles ORDER BY sort_order", null).use { c -> while (c.moveToNext()) roleIds += c.getString(0) }
            require(roleIds.isNotEmpty()) { "Game role database is empty" }
            val attributeKeys = mutableListOf<String>()
            db.rawQuery("SELECT DISTINCT attribute_key FROM player_attributes ORDER BY attribute_key", null).use { c -> while (c.moveToNext()) attributeKeys += c.getString(0) }
            if (attributeKeys.isEmpty()) attributeKeys += listOf("mechanics","game_sense","map_awareness","communication","teamwork","decision_making","aggression","positioning","objective_control","adaptability","consistency","composure","leadership","reflexes","micro")
            val gameDate = runCatching { java.time.LocalDate.parse(save.second) }.getOrElse { java.time.LocalDate.now() }
            originCodes.forEachIndexed { index, origin ->
                val countryId = when (origin) {
                    0 -> homeCountry
                    1 -> pick(professionalCountries, homeCountry)
                    else -> pick(noProfessionalCountries, homeCountry)
                }
                val (firstNames, lastNames) = nameParts(countryId)
                val baseName = firstNames[random.nextInt(firstNames.size)] + " " + lastNames[random.nextInt(lastNames.size)]
                var displayName = baseName
                var suffix = 2
                while (db.rawQuery("SELECT 1 FROM players WHERE display_name=? AND nationality_country_id=? LIMIT 1", arrayOf(displayName, countryId)).use { it.moveToFirst() }) {
                    displayName = "$baseName $suffix"
                    suffix++
                }
                val age = 13 + random.nextInt(7)
                val birthDate = gameDate.minusYears(age.toLong()).minusDays(random.nextInt(365).toLong()).toString()
                val playerId = "regen:" + careerId + ":" + seasonNumber + ":" + (index + 1)
                val currentAbility = 25 + random.nextInt(31)
                val potential = max(currentAbility, 55 + random.nextInt(41))
                db.insertOrThrow("players", null, ContentValues().apply {
                    put("id", playerId); put("display_name", displayName); put("birth_date", birthDate)
                    put("nationality_country_id", countryId); put("primary_role_id", roleIds[random.nextInt(roleIds.size)])
                    put("is_active", 1); put("is_fictional", 1)
                })
                db.insertOrThrow("player_citizenships", null, ContentValues().apply { put("player_id", playerId); put("country_id", countryId); put("is_primary", 1) })
                attributeKeys.forEach { key ->
                    val value = (currentAbility + random.nextInt(11) - 5).coerceIn(1, potential)
                    db.insertOrThrow("player_attributes", null, ContentValues().apply { put("player_id", playerId); put("attribute_key", key); put("value", value) })
                }
                db.insertOrThrow("player_development_profiles", null, ContentValues().apply {
                    put("player_id", playerId); put("potential", potential); put("motivation", 55 + random.nextInt(31))
                    put("morale", 65); put("confidence", 50); put("fatigue", 0); put("burnout", 0)
                    put("health", 100); put("personality_key", listOf("BALANCED","AGGRESSIVE","DISCIPLINED","CREATIVE","CALM")[random.nextInt(5)])
                    put("updated_at", System.currentTimeMillis())
                })
            }
            db.insertOrThrow("regen_generation_log", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("season_number", seasonNumber)
                put("generated_at", System.currentTimeMillis()); put("seed", seed); put("local_count", localCount)
                put("pro_country_count", proCount); put("no_pro_country_count", noProCount); put("engine_version", engineVersion)
            })
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "REGEN_CLASS_GENERATED")
                put("entity_type", "CAREER"); put("entity_id", careerId.toString()); put("occurred_at", System.currentTimeMillis())
                put("title", "Youth intake generated")
                put("payload_json", org.json.JSONObject().put("season", seasonNumber).put("total", count).put("local", localCount).put("professionalCountry", proCount).put("noProfessionalLeague", noProCount).put("seed", seed).toString())
                put("seed", seed); put("engine_version", engineVersion); put("created_at", System.currentTimeMillis())
            })
            db.setTransactionSuccessful()
            return Stage7RegenResult(count, localCount, proCount, noProCount, seasonNumber, seed)
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    private fun fallbackRegenOrigins(count: Int, seed: Long): IntArray {
        val weights = intArrayOf(90, 7, 3)
        val counts = IntArray(3)
        val remainders = IntArray(3)
        weights.forEachIndexed { index, weight ->
            val numerator = count.toLong() * weight
            counts[index] = (numerator / 100).toInt()
            remainders[index] = (numerator % 100).toInt()
        }
        val remaining = count - counts.sum()
        val order = (0..2).sortedWith(compareByDescending<Int> { remainders[it] }.thenBy { it })
        order.take(remaining).forEach { counts[it]++ }
        val result = mutableListOf<Int>()
        counts.forEachIndexed { origin, amount -> repeat(amount) { result += origin } }
        var state = if (seed == 0L) 1L else seed
        for (index in result.lastIndex downTo 1) {
            state = state * 6_364_136_223_846_793_005L + 1_442_695_040_888_963_407L
            val swap = (state ushr 1).rem(index + 1).toInt()
            val value = result[index]; result[index] = result[swap]; result[swap] = value
        }
        return result.toIntArray()
    }

    fun retirePlayer(careerId: Long, playerId: String, age: Int, reason: String, postRetirementPath: String = "RETIRED") {
        require(age >= 0 && reason.isNotBlank())
        require(postRetirementPath in setOf("RETIRED", "STAFF", "MEDIA"))
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val organizationId = db.rawQuery("SELECT current_organization_id FROM career_context WHERE career_id=?", arrayOf(careerId.toString())).use {
                if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
            }
            val player = db.rawQuery("SELECT display_name,nationality_country_id,is_fictional FROM players WHERE id=? AND is_active=1", arrayOf(playerId)).use {
                require(it.moveToFirst()) { "Active player not found" }
                arrayOf(it.getString(0), if (it.isNull(1)) "" else it.getString(1), it.getInt(2).toString())
            }
            val now = System.currentTimeMillis()
            db.insertOrThrow("player_retirements", null, ContentValues().apply {
                put("player_id", playerId); put("career_id", careerId); put("retired_at", now)
                put("age_at_retirement", age); put("reason", reason.trim()); put("post_retirement_path", postRetirementPath)
            })
            if (organizationId != null) {
                db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE player_id=? AND left_at IS NULL AND team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(now, playerId, organizationId))
                db.execSQL("DELETE FROM team_lineup_members WHERE player_id=? AND team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(playerId, organizationId))
                db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND team_id IN (SELECT id FROM teams WHERE organization_id=?) AND is_active=1", arrayOf(now, playerId, organizationId))
                db.execSQL("UPDATE player_contract_terms SET status='TERMINATED' WHERE contract_id IN (SELECT id FROM contracts WHERE player_id=? AND organization_id=?) AND status='ACTIVE'", arrayOf(playerId, organizationId))
            } else {
                db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE player_id=? AND left_at IS NULL", arrayOf(now, playerId))
                db.execSQL("DELETE FROM team_lineup_members WHERE player_id=?", arrayOf(playerId))
                db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND is_active=1", arrayOf(now, playerId))
                db.execSQL("UPDATE player_contract_terms SET status='TERMINATED' WHERE contract_id IN (SELECT id FROM contracts WHERE player_id=?) AND status='ACTIVE'", arrayOf(playerId))
            }
            if (postRetirementPath == "STAFF") {
                val staffId = "retired-staff:$careerId:$playerId"
                db.insertOrThrow("staff", null, ContentValues().apply {
                    put("id", staffId); put("display_name", player[0]); put("specialization", "Former Professional Player")
                    if (player[1].isBlank()) putNull("country_id") else put("country_id", player[1])
                    put("is_fictional", player[2].toInt())
                })
                val playerAttributes = mutableMapOf<String, Int>()
                db.rawQuery("SELECT attribute_key,value FROM player_attributes WHERE player_id=?", arrayOf(playerId)).use { c ->
                    while (c.moveToNext()) playerAttributes[c.getString(0)] = c.getInt(1)
                }
                val staffAttributes = mapOf(
                    "game_knowledge" to (playerAttributes["map_awareness"] ?: 50),
                    "communication" to (playerAttributes["communication"] ?: 50),
                    "leadership" to (playerAttributes["composure"] ?: 50),
                    "development" to (playerAttributes["adaptability"] ?: 50),
                    "analysis" to (playerAttributes["decision_making"] ?: 50)
                )
                staffAttributes.forEach { (key, value) ->
                    db.insertOrThrow("staff_attributes", null, ContentValues().apply {
                        put("staff_id", staffId); put("attribute_key", key); put("value", value.coerceIn(1, 100))
                    })
                }
            } else if (postRetirementPath == "MEDIA") {
                db.insertOrThrow("retired_media_profiles", null, ContentValues().apply {
                    put("career_id", careerId); put("player_id", playerId); put("display_name", player[0])
                    if (player[1].isBlank()) putNull("country_id") else put("country_id", player[1])
                    put("popularity", 50); put("created_at", now)
                })
            }
            val stillRostered = db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE player_id=? AND left_at IS NULL LIMIT 1", arrayOf(playerId)).use { it.moveToFirst() }
            if (!stillRostered) db.update("players", ContentValues().apply { put("is_active", 0) }, "id=?", arrayOf(playerId))
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "PLAYER_RETIRED")
                put("entity_type", "PLAYER"); put("entity_id", playerId); put("occurred_at", now)
                put("title", player[0] + " retired")
                put("payload_json", org.json.JSONObject().put("age", age).put("path", postRetirementPath).put("reason", reason.trim()).toString())
                put("seed", 0); put("engine_version", engineVersion); put("created_at", now)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
    }

    fun registerSaveSlot(saveId: String, careerId: Long, displayName: String, packageVersion: String, engine: String, rulesetVersion: String, currentDate: String?, season: Int) {
        require(saveId.isNotBlank() && displayName.isNotBlank() && season in 1..60)
        val db = helper.writableDatabase
        val existingSaveId = db.rawQuery("SELECT save_id FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        if (existingSaveId != null && existingSaveId != saveId) {
            val existingSnapshots = db.rawQuery("SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf(existingSaveId)).use { it.moveToFirst(); it.getInt(0) }
            require(existingSnapshots == 0) { "A save ID cannot change after snapshots have been created." }
        }
        val values = ContentValues().apply {
            put("save_id", saveId); put("career_id", careerId); put("display_name", displayName)
            put("database_package_version", packageVersion); put("engine_version", engine)
            put("ruleset_snapshot_version", rulesetVersion); put("current_date", currentDate)
            put("season_number", season); put("last_saved_at", System.currentTimeMillis())
            put("archive_status", "ACTIVE")
        }
        if (existingSaveId == null) db.insertOrThrow("save_slots", null, values)
        else db.update("save_slots", values, "career_id=?", arrayOf(careerId.toString()))
        syncSaveCatalog(db, careerId)
    }

    fun autosaveAllActiveSaves(): Int {
        // The app has one active world at a time. Snapshotting every slot here would
        // incorrectly stamp the currently loaded world onto every career save.
        val activeCareer = helper.readableDatabase.rawQuery(
            "SELECT career_id FROM save_catalog WHERE archive_status='ACTIVE' ORDER BY last_saved_at DESC,career_id DESC LIMIT 1",
            null
        ).use { if (it.moveToFirst()) it.getLong(0) else null } ?: return 0
        return if (runCatching { createSaveSnapshot(activeCareer, true) }.isSuccess) 1 else 0
    }

    fun createSaveSnapshot(careerId: Long, knownGood: Boolean = true): SaveSnapshotResult {
        val db = helper.writableDatabase
        requireCareer(db, careerId)
        val save = db.rawQuery("SELECT save_id,season_number,\"current_date\" FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            require(it.moveToFirst()) { "Save slot is not registered for this career" }
            Triple(it.getString(0), it.getInt(1), if (it.isNull(2)) "" else it.getString(2))
        }
        require(save.second in 1..60)
        val managerId = db.rawQuery("SELECT manager_id FROM career_context WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        val tables = worldSnapshotTables(db)
        val payload = org.json.JSONObject().put("schema_version", 17).put("career_id", careerId)
        val tableData = org.json.JSONObject()
        tables.forEach { table ->
            val rows = org.json.JSONArray()
            val selection = snapshotSelection(db, table, careerId, managerId)
            val query = "SELECT * FROM \"$table\"" + (selection.first?.let { " WHERE $it" } ?: "")
            db.rawQuery(query, selection.second).use { cursor ->
                while (cursor.moveToNext()) {
                    val row = org.json.JSONObject()
                    for (index in 0 until cursor.columnCount) {
                        val name = cursor.getColumnName(index)
                        when (cursor.getType(index)) {
                            Cursor.FIELD_TYPE_NULL -> row.put(name, org.json.JSONObject.NULL)
                            Cursor.FIELD_TYPE_INTEGER -> row.put(name, cursor.getLong(index))
                            Cursor.FIELD_TYPE_FLOAT -> row.put(name, cursor.getDouble(index))
                            Cursor.FIELD_TYPE_BLOB -> row.put(name, org.json.JSONObject().put("__blob_base64", Base64.encodeToString(cursor.getBlob(index), Base64.NO_WRAP)))
                            else -> row.put(name, cursor.getString(index))
                        }
                    }
                    if (table == "save_slots") {
                        // Volatile bookkeeping must not make an unchanged world look dirty.
                        row.put("last_saved_at", 0L)
                        row.put("checksum_sha256", org.json.JSONObject.NULL)
                    }
                    rows.put(row)
                }
            }
            tableData.put(table, rows)
        }
        payload.put("tables", tableData)
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        val checksum = sha256(bytes)
        val previousChecksum = db.rawQuery("SELECT checksum_sha256 FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
        }
        if (previousChecksum == checksum) {
            val previous = db.rawQuery(
                "SELECT id,created_at FROM save_snapshots WHERE save_id=? AND checksum_sha256=? AND is_known_good=1 ORDER BY created_at DESC LIMIT 1",
                arrayOf(save.first, checksum)
            ).use { if (it.moveToFirst()) it.getString(0) to it.getLong(1) else null }
            if (previous != null) return SaveSnapshotResult(save.first, previous.first, checksum, previous.second)
        }
        val now = System.currentTimeMillis()
        val snapshotId = UUID.randomUUID().toString()
        val directory = File(appContext.filesDir, "saves/${save.first}")
        require(directory.mkdirs() || directory.isDirectory) { "Cannot create save snapshot directory" }
        val destination = File(directory, "$snapshotId.json")
        val temporary = File(directory, "$snapshotId.tmp")
        FileOutputStream(temporary).use { output -> output.write(bytes); output.fd.sync() }
        require(temporary.renameTo(destination)) { "Atomic save snapshot commit failed" }
        db.beginTransaction()
        try {
            db.insertOrThrow("save_snapshots", null, ContentValues().apply {
                put("id", snapshotId); put("save_id", save.first); put("snapshot_path", destination.absolutePath)
                put("checksum_sha256", checksum); put("schema_version", 17); put("created_at", now)
                put("is_known_good", if (knownGood) 1 else 0)
            })
            db.update("save_slots", ContentValues().apply {
                put("checksum_sha256", checksum); put("last_saved_at", now)
            }, "save_id=?", arrayOf(save.first))
            syncSaveCatalog(db, careerId, now)
            db.insertOrThrow("save_event_log", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("save_id", save.first); put("event_type", "SNAPSHOT_CREATED")
                put("occurred_at", now); put("payload_json", org.json.JSONObject().put("snapshotId", snapshotId).put("checksum", checksum).put("gameDate", save.third).toString())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return SaveSnapshotResult(save.first, snapshotId, checksum, now)
    }

    fun exportSaveArchive(careerId: Long, output: OutputStream) {
        val snapshot = createSaveSnapshot(careerId)
        val file = helper.readableDatabase.rawQuery("SELECT snapshot_path FROM save_snapshots WHERE id=?", arrayOf(snapshot.snapshotId)).use {
            require(it.moveToFirst()); File(it.getString(0))
        }
        val bytes = file.readBytes()
        require(sha256(bytes) == snapshot.checksumSha256) { "Stored save snapshot checksum mismatch" }
        val manifest = org.json.JSONObject().put("format", "MLBBM-SAVE-1")
            .put("save_id", snapshot.saveId).put("career_id", careerId)
            .put("schema_version", 17).put("checksum_sha256", snapshot.checksumSha256)
            .put("created_at", snapshot.createdAt)
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("save.json")); zip.write(bytes); zip.closeEntry()
        }
    }

    fun recoverLatestKnownGoodSnapshot(careerId: Long): SaveSnapshotResult {
        val db = helper.readableDatabase
        data class Candidate(val saveId: String, val path: String, val checksum: String, val schemaVersion: Int, val createdAt: Long)
        val candidates = mutableListOf<Candidate>()
        db.rawQuery(
            """SELECT save_id,snapshot_path,checksum_sha256,schema_version,created_at
               FROM save_snapshots WHERE is_known_good=1 AND save_id IN (SELECT save_id FROM save_catalog WHERE career_id=?) ORDER BY created_at DESC""",
            arrayOf(careerId.toString())
        ).use { cur ->
            while (cur.moveToNext()) candidates += Candidate(cur.getString(0), cur.getString(1), cur.getString(2), cur.getInt(3), cur.getLong(4))
        }
        for (candidate in candidates) {
            val archiveBytes = runCatching {
                val file = File(candidate.path)
                require(file.isFile) { "Snapshot file is missing" }
                val bytes = file.readBytes()
                require(sha256(bytes) == candidate.checksum) { "Snapshot checksum mismatch" }
                val payload = org.json.JSONObject(bytes.toString(Charsets.UTF_8))
                require(payload.optLong("career_id", -1L) == careerId && candidate.saveId.isNotBlank()) { "Snapshot career identity mismatch" }
                require(payload.optInt("schema_version") == candidate.schemaVersion && candidate.schemaVersion in 13..17) {
                    "Snapshot schema version is unsupported"
                }
                val manifest = org.json.JSONObject()
                    .put("format", "MLBBM-SAVE-1")
                    .put("save_id", candidate.saveId)
                    .put("career_id", careerId)
                    .put("schema_version", candidate.schemaVersion)
                    .put("checksum_sha256", candidate.checksum)
                    .put("created_at", candidate.createdAt)
                ByteArrayOutputStream().use { buffer ->
                    ZipOutputStream(buffer).use { zip ->
                        zip.putNextEntry(ZipEntry("manifest.json"))
                        zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry("save.json"))
                        zip.write(bytes)
                        zip.closeEntry()
                    }
                    buffer.toByteArray()
                }
            }.getOrNull() ?: continue
            val restored = runCatching { restoreSaveArchive(ByteArrayInputStream(archiveBytes)) }.getOrNull()
            if (restored != null) return restored
        }
        throw IllegalStateException("No valid known-good snapshot is available for this career.")
    }

    fun restoreSaveArchive(input: InputStream): SaveSnapshotResult {
        var manifestBytes: ByteArray? = null
        var saveBytes: ByteArray? = null
        var total = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && entry.name in setOf("manifest.json", "save.json")) { "Unexpected save archive entry" }
                val entryLimit = if (entry.name == "manifest.json") 1024 * 1024 else 50 * 1024 * 1024
                val buffer = ByteArray(8192)
                val output = ByteArrayOutputStream()
                var entryBytes = 0
                while (true) {
                    val read = zip.read(buffer)
                    if (read < 0) break
                    entryBytes += read
                    total += read
                    require(entryBytes <= entryLimit && total <= 50 * 1024 * 1024) { "Save archive exceeds its size limit" }
                    output.write(buffer, 0, read)
                }
                val bytes = output.toByteArray()
                if (entry.name == "manifest.json") { require(manifestBytes == null); manifestBytes = bytes }
                else { require(saveBytes == null); saveBytes = bytes }
                zip.closeEntry()
            }
        }
        val manifest = org.json.JSONObject(requireNotNull(manifestBytes) { "Save manifest is missing" }.toString(Charsets.UTF_8))
        require(manifest.optString("format") == "MLBBM-SAVE-1") { "Unsupported save archive format" }
        val archiveSchemaVersion = manifest.optInt("schema_version")
        require(archiveSchemaVersion in 13..17) { "Save schema version is not compatible" }
        val bytes = requireNotNull(saveBytes) { "Save data is missing" }
        val checksum = sha256(bytes)
        require(checksum == manifest.getString("checksum_sha256")) { "Save archive checksum verification failed" }
        val payload = org.json.JSONObject(bytes.toString(Charsets.UTF_8))
        val careerId = manifest.getLong("career_id")
        require(payload.getLong("career_id") == careerId && payload.getInt("schema_version") == archiveSchemaVersion) { "Save payload identity mismatch" }
        val tableData = payload.getJSONObject("tables")
        val careerRows = tableData.optJSONArray("careers")
            ?: throw IllegalArgumentException("Save archive is missing its career identity")
        require((0 until careerRows.length()).any { careerRows.getJSONObject(it).optLong("id", -1L) == careerId }) {
            "Save archive career identity does not match its manifest"
        }
        val slotRows = tableData.optJSONArray("save_slots")
            ?: throw IllegalArgumentException("Save archive is missing save slot metadata")
        require((0 until slotRows.length()).any {
            val row = slotRows.getJSONObject(it)
            row.optLong("career_id", -1L) == careerId && row.optString("save_id") == manifest.getString("save_id")
        }) { "Save archive slot metadata does not match its manifest" }
        val db = helper.writableDatabase
        val packageSnapshots = if (archiveSchemaVersion >= 15) captureInstalledPackages(db) else emptyList()
        val careerExists = db.rawQuery("SELECT 1 FROM careers WHERE id=?", arrayOf(careerId.toString())).use { it.moveToFirst() }
        val existingSaveId = if (careerExists) db.rawQuery(
            "SELECT save_id FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())
        ).use { if (it.moveToFirst()) it.getString(0) else null } else null
        if (existingSaveId != null) {
            require(existingSaveId == manifest.getString("save_id")) { "Archive belongs to a different save slot" }
        }
        val isolatedWorldArchive = archiveSchemaVersion >= 15
        val tables = if (isolatedWorldArchive) worldSnapshotTables(db) else careerScopedTables(db)
        val incoming = tableData.keys().asSequence().toSet()
        require(incoming.all { it in tables }) { "Save contains an unsupported or protected table" }
        require("careers" in incoming && "save_slots" in incoming) { "Save archive is missing required career metadata" }
        db.beginTransaction()
        try {
            db.execSQL("PRAGMA defer_foreign_keys=ON")
            if (isolatedWorldArchive) {
                tables.filter { it != "careers" }.forEach { table -> db.delete(table, null, null) }
                db.delete("careers", null, null)
            } else if (careerExists) {
                tables.filter { it != "careers" }.forEach { table ->
                    db.delete(table, "career_id=?", arrayOf(careerId.toString()))
                }
                db.delete("careers", "id=?", arrayOf(careerId.toString()))
            }
            val orderedTables = listOf("careers") + tables.filter { it != "careers" }
            orderedTables.forEach { table ->
                val rows = tableData.optJSONArray(table) ?: return@forEach
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val values = ContentValues()
                    val keys = row.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = row.get(key)
                        when {
                            value == org.json.JSONObject.NULL -> values.putNull(key)
                            value is org.json.JSONObject && value.has("__blob_base64") -> values.put(key, Base64.decode(value.getString("__blob_base64"), Base64.NO_WRAP))
                            value is Number -> {
                                val number = value.toDouble()
                                if (number % 1.0 == 0.0) values.put(key, number.toLong()) else values.put(key, number)
                            }
                            value is Boolean -> values.put(key, if (value) 1 else 0)
                            else -> values.put(key, value.toString())
                        }
                    }
                    db.insertOrThrow(table, null, values)
                }
            }
            if (isolatedWorldArchive) reimportMissingPackages(db, packageSnapshots, tableData)
            // A portable archive may be restored on a clean installation with no catalog row.
            // Rebuild the catalog inside the same transaction before writing save-scoped events.
            syncSaveCatalog(db, careerId)
            db.insertOrThrow("save_event_log", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("save_id", manifest.getString("save_id")); put("event_type", "ARCHIVE_RESTORED")
                put("occurred_at", System.currentTimeMillis()); put("payload_json", org.json.JSONObject().put("checksum", checksum).toString())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return createSaveSnapshot(careerId, true)
    }

    fun setAutosaveFrequency(careerId: Long, frequency: String) {
        require(frequency in setOf("DAILY", "WEEKLY", "FORTNIGHTLY", "OFF"))
        val db = helper.writableDatabase
        requireCareer(db, careerId)
        val saveId = db.rawQuery("SELECT save_id FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            require(it.moveToFirst()) { "Career save slot is missing" }; it.getString(0)
        }
        db.update("save_slots", ContentValues().apply { put("autosave_frequency", frequency) }, "career_id=?", arrayOf(careerId.toString()))
        db.insertOrThrow("save_event_log", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("save_id", saveId)
            put("event_type", "AUTOSAVE_FREQUENCY_CHANGED"); put("occurred_at", System.currentTimeMillis())
            put("payload_json", org.json.JSONObject().put("frequency", frequency).toString())
        })
    }

    fun autosaveFrequency(careerId: Long): String =
        helper.readableDatabase.rawQuery("SELECT autosave_frequency FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst()) it.getString(0) else "OFF"
        }

    fun completeCareerSeason(careerId: Long): Int {
        val db = helper.writableDatabase
        var season = 0
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val row = db.rawQuery("SELECT season_number,archive_status FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
                require(it.moveToFirst()) { "Career save slot is missing" }; it.getInt(0) to it.getString(1)
            }
            require(row.second != "ARCHIVED") { "This career has already reached its final season." }
            season = row.first
            val now = System.currentTimeMillis()
            if (season >= 60) {
                db.update("save_slots", ContentValues().apply { put("archive_status", "ARCHIVED"); put("last_saved_at", now) }, "career_id=?", arrayOf(careerId.toString()))
                db.insertOrThrow("world_history_events", null, ContentValues().apply {
                    put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "CAREER_ARCHIVED")
                    put("entity_type", "CAREER"); put("entity_id", careerId.toString()); put("occurred_at", now)
                    put("title", "Career reached season 60"); put("payload_json", org.json.JSONObject().put("season", 60).toString())
                    put("seed", 0); put("engine_version", engineVersion); put("created_at", now)
                })
            } else {
                season += 1
                db.update("save_slots", ContentValues().apply { put("season_number", season); put("last_saved_at", now) }, "career_id=?", arrayOf(careerId.toString()))
                db.insertOrThrow("world_history_events", null, ContentValues().apply {
                    put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "SEASON_ADVANCED")
                    put("entity_type", "CAREER"); put("entity_id", careerId.toString()); put("occurred_at", now)
                    put("title", "Career advanced to season $season"); put("payload_json", org.json.JSONObject().put("season", season).toString())
                    put("seed", 0); put("engine_version", engineVersion); put("created_at", now)
                })
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autoSaveIfRegistered(careerId, true)
        return season
    }

    private fun autoSaveIfRegistered(careerId: Long, force: Boolean = false) {
        val db = helper.readableDatabase
        val slot = db.rawQuery("SELECT save_id,autosave_frequency,\"current_date\" FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use {
            if (it.moveToFirst()) Triple(it.getString(0), it.getString(1), if (it.isNull(2)) "" else it.getString(2)) else null
        } ?: return
        if (slot.second == "OFF" && !force) return
        if (!force) {
            val currentDate = runCatching { java.time.LocalDate.parse(slot.third) }.getOrNull() ?: return
            val lastDate = db.rawQuery("SELECT payload_json FROM save_event_log WHERE save_id=? AND event_type='SNAPSHOT_CREATED' ORDER BY occurred_at DESC LIMIT 1", arrayOf(slot.first)).use {
                if (it.moveToFirst()) runCatching {
                    val text = org.json.JSONObject(it.getString(0)).optString("gameDate")
                    if (text.isBlank()) null else java.time.LocalDate.parse(text)
                }.getOrNull() else null
            }
            if (lastDate != null) {
                val days = java.time.temporal.ChronoUnit.DAYS.between(lastDate, currentDate)
                val requiredDays = when (slot.second) { "DAILY" -> 1L; "WEEKLY" -> 7L; "FORTNIGHTLY" -> 14L; else -> Long.MAX_VALUE }
                if (days < requiredDays) return
            }
        }
        runCatching { createSaveSnapshot(careerId, true) }
    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean =
        db.rawQuery("PRAGMA table_info(\"$table\")", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(1) == column) found = true
            found
        }

    private fun snapshotSelection(
        db: SQLiteDatabase, table: String, careerId: Long, managerId: String?
    ): Pair<String?, Array<String>> =
        snapshotSelectionRecursive(db, table, careerId, managerId, mutableSetOf()) ?: (null to emptyArray())

    private fun snapshotSelectionRecursive(
        db: SQLiteDatabase, table: String, careerId: Long, managerId: String?, visited: MutableSet<String>
    ): Pair<String, Array<String>>? {
        if (!visited.add(table)) return null
        when {
            table == "careers" -> return "id=?" to arrayOf(careerId.toString())
            hasColumn(db, table, "career_id") -> return "career_id=?" to arrayOf(careerId.toString())
            hasColumn(db, table, "manager_id") -> return "manager_id=?" to arrayOf(managerId.orEmpty())
            table == "manager_profiles" -> return "id=?" to arrayOf(managerId.orEmpty())
        }
        val foreignKeys = mutableListOf<Triple<String, String, String>>()
        db.rawQuery("PRAGMA foreign_key_list(\"$table\")", null).use { cur ->
            while (cur.moveToNext()) {
                val parent = cur.getString(2)
                val childColumn = cur.getString(3)
                val parentColumn = if (cur.isNull(4) || cur.getString(4).isBlank()) primaryKeyColumn(db, parent) else cur.getString(4)
                if (childColumn.isNotBlank() && parentColumn.isNotBlank()) foreignKeys += Triple(parent, childColumn, parentColumn)
            }
        }
        foreignKeys.forEach { (parent, childColumn, parentColumn) ->
            val parentSelection = snapshotSelectionRecursive(db, parent, careerId, managerId, visited.toMutableSet()) ?: return@forEach
            return "\"$childColumn\" IN (SELECT \"$parentColumn\" FROM \"$parent\" WHERE ${parentSelection.first})" to parentSelection.second
        }
        return null
    }

    private fun primaryKeyColumn(db: SQLiteDatabase, table: String): String {
        var selected = ""
        var selectedOrder = Int.MAX_VALUE
        db.rawQuery("PRAGMA table_info(\"$table\")", null).use { cur ->
            while (cur.moveToNext()) {
                val order = cur.getInt(5)
                if (order > 0 && order < selectedOrder) {
                    selectedOrder = order
                    selected = cur.getString(1)
                }
            }
        }
        return selected
    }

    private fun globalWorldTables(db: SQLiteDatabase): List<String> =
        worldSnapshotTables(db).filter { table ->
            table != "careers" && table != "save_slots" &&
                !hasColumn(db, table, "career_id") &&
                !hasColumn(db, table, "manager_id") &&
                table != "manager_profiles" && table != "manager_contract_terms"
        }

    fun ensureWorldBaseline(): Boolean {
        val db = helper.writableDatabase
        val exists = db.rawQuery("SELECT 1 FROM world_baselines WHERE id=1", null).use { it.moveToFirst() }
        if (exists) return false
        val saveCount = db.rawQuery("SELECT COUNT(*) FROM save_catalog", null).use { it.moveToFirst(); it.getInt(0) }
        require(saveCount == 0) { "A world baseline cannot be inferred safely from an existing career. Export or load its save before creating a new isolated career." }
        val packageVersion = db.rawQuery(
            "SELECT version FROM database_packages WHERE is_active=1 ORDER BY created_at DESC LIMIT 1", null
        ).use { if (it.moveToFirst()) it.getString(0) else "bundled" }
        val tableData = org.json.JSONObject()
        globalWorldTables(db).forEach { table ->
            val rows = org.json.JSONArray()
            db.rawQuery("SELECT * FROM \"$table\"", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val row = org.json.JSONObject()
                    for (index in 0 until cursor.columnCount) {
                        val name = cursor.getColumnName(index)
                        when (cursor.getType(index)) {
                            Cursor.FIELD_TYPE_NULL -> row.put(name, org.json.JSONObject.NULL)
                            Cursor.FIELD_TYPE_INTEGER -> row.put(name, cursor.getLong(index))
                            Cursor.FIELD_TYPE_FLOAT -> row.put(name, cursor.getDouble(index))
                            Cursor.FIELD_TYPE_BLOB -> row.put(name, org.json.JSONObject().put("__blob_base64", Base64.encodeToString(cursor.getBlob(index), Base64.NO_WRAP)))
                            else -> row.put(name, cursor.getString(index))
                        }
                    }
                    rows.put(row)
                }
            }
            tableData.put(table, rows)
        }
        val bytes = org.json.JSONObject().put("schema_version", 17).put("database_package_version", packageVersion)
            .put("tables", tableData).toString().toByteArray(Charsets.UTF_8)
        val checksum = sha256(bytes)
        val directory = File(appContext.filesDir, "saves")
        require(directory.mkdirs() || directory.isDirectory) { "Cannot create baseline directory" }
        val destination = File(directory, "world-baseline-v17.json")
        val temporary = File(directory, "world-baseline-v17.tmp")
        FileOutputStream(temporary).use { output -> output.write(bytes); output.fd.sync() }
        require(temporary.renameTo(destination)) { "Atomic world baseline commit failed" }
        db.insertOrThrow("world_baselines", null, ContentValues().apply {
            put("id", 1); put("snapshot_path", destination.absolutePath); put("checksum_sha256", checksum)
            put("schema_version", 17); put("database_package_version", packageVersion); put("created_at", System.currentTimeMillis())
        })
        return true
    }

    fun resetToWorldBaselineIfSavesExist(): Boolean {
        val db = helper.writableDatabase
        val saveCount = db.rawQuery("SELECT COUNT(*) FROM save_catalog", null).use { it.moveToFirst(); it.getInt(0) }
        if (saveCount == 0) return false
        val baseline = db.rawQuery(
            "SELECT snapshot_path,checksum_sha256,schema_version,database_package_version FROM world_baselines WHERE id=1", null
        ).use { cursor ->
            require(cursor.moveToFirst()) {
                "This installation has legacy saves but no original-world baseline. Load or export those saves before starting another career."
            }
            arrayOf(cursor.getString(0), cursor.getString(1), cursor.getInt(2).toString(), cursor.getString(3))
        }
        val file = File(baseline[0])
        require(file.isFile) { "The original-world baseline file is missing" }
        val bytes = file.readBytes()
        require(sha256(bytes) == baseline[1]) { "The original-world baseline checksum is invalid" }
        val payload = org.json.JSONObject(bytes.toString(Charsets.UTF_8))
        require(payload.optInt("schema_version") == baseline[2].toInt() && baseline[2].toInt() in 15..17) {
            "The original-world baseline schema is not compatible"
        }
        val tableData = payload.getJSONObject("tables")
        val globalTables = globalWorldTables(db)
        require(tableData.keys().asSequence().all { it in globalTables }) { "Baseline contains unsupported world tables" }
        val packageSnapshots = captureInstalledPackages(db)
        db.beginTransaction()
        try {
            db.execSQL("PRAGMA defer_foreign_keys=ON")
            worldSnapshotTables(db).forEach { table -> db.delete(table, null, null) }
            globalTables.forEach { table ->
                val rows = tableData.optJSONArray(table) ?: return@forEach
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val values = ContentValues()
                    val keys = row.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = row.get(key)
                        when {
                            value == org.json.JSONObject.NULL -> values.putNull(key)
                            value is org.json.JSONObject && value.has("__blob_base64") -> values.put(key, Base64.decode(value.getString("__blob_base64"), Base64.NO_WRAP))
                            value is Number -> {
                                val number = value.toDouble()
                                if (number % 1.0 == 0.0) values.put(key, number.toLong()) else values.put(key, number)
                            }
                            value is Boolean -> values.put(key, if (value) 1 else 0)
                            else -> values.put(key, value.toString())
                        }
                    }
                    db.insertOrThrow(table, null, values)
                }
            }
            reimportMissingPackages(db, packageSnapshots, tableData)
            val activePackageVersion = db.rawQuery(
                "SELECT version FROM database_packages WHERE is_active=1 ORDER BY created_at DESC LIMIT 1", null
            ).use { if (it.moveToFirst()) it.getString(0) else "bundled" }
            db.update("world_baselines", ContentValues().apply {
                put("database_package_version", activePackageVersion)
            }, "id=1", null)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return true
    }

    private fun captureInstalledPackages(db: SQLiteDatabase): List<Pair<String, String>> {
        val packageRoot = File(appContext.filesDir, "community-packages")
        val snapshots = mutableListOf<Pair<String, String>>()
        db.rawQuery("SELECT package_id FROM database_packages ORDER BY package_id", null).use { cursor ->
            while (cursor.moveToNext()) {
                val packageId = cursor.getString(0)
                val packageDirectory = File(packageRoot, packageId)
                val packageJsonFile = File(packageDirectory, "package.json")
                val savedJson = runCatching {
                    packageJsonFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.also { raw ->
                        require(org.json.JSONObject(raw).getJSONObject("manifest").getString("package_id") == packageId)
                    }
                }.getOrNull()
                val packageJson = savedJson ?: run {
                    val exported = java.io.ByteArrayOutputStream()
                    exportCommunityPackage(packageId, exported)
                    val reconstructed = CommunityPackageArchiveReader.read(java.io.ByteArrayInputStream(exported.toByteArray())).json
                    require(packageDirectory.mkdirs() || packageDirectory.isDirectory) { "Cannot restore package source directory" }
                    packageJsonFile.writeText(reconstructed, Charsets.UTF_8)
                    reconstructed
                }
                snapshots += packageId to packageJson
            }
        }
        return snapshots
    }

    private fun reimportMissingPackages(
        db: SQLiteDatabase,
        packageSnapshots: List<Pair<String, String>>,
        snapshotTables: org.json.JSONObject
    ) {
        val packageOwnedTables = listOf(
            "organizations", "owners", "teams", "players", "staff", "sponsors", "facilities",
            "news_items", "rivalries", "awards", "hall_of_fame_entries", "records"
        )
        packageSnapshots.forEach { (packageId, packageJson) ->
            val alreadyInSnapshot = packageOwnedTables.any { table ->
                val rows = snapshotTables.optJSONArray(table) ?: return@any false
                (0 until rows.length()).any { rows.optJSONObject(it)?.optString("package_id") == packageId }
            }
            if (!alreadyInSnapshot) {
                val restored = DatabasePackageImporter(db).importJson(packageJson, replaceExisting = true)
                require(restored.packageId == packageId) { "Restored package identity mismatch" }
            }
        }
    }

    private fun worldSnapshotTables(db: SQLiteDatabase): List<String> {
        val protected = setOf(
            "official_competition_slots", "competition_rules", "official_competition_rules",
            "team_slots", "official_slots", "slot_configuration", "qualification_slots",
            "registration_eligibility_rules", "competition_format_profiles",
            "database_packages", "data_sources", "regions", "countries", "languages",
            "game_roles", "heroes", "competitions", "migration_history",
            "save_catalog", "save_snapshots", "save_event_log", "world_baselines", "editor_package_revisions",
            "android_metadata"
        )
        val result = mutableListOf<String>()
        db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { cursor ->
            while (cursor.moveToNext()) {
                val table = cursor.getString(0)
                if (table !in protected) result += table
            }
        }
        return result
    }

    private fun syncSaveCatalog(db: SQLiteDatabase, careerId: Long, savedAt: Long = System.currentTimeMillis()) {
        val values = db.rawQuery(
            """SELECT ss.save_id,ss.display_name,COALESCE(mp.display_name,''),
                      COALESCE(o.name,c.organization_name,'Unemployed'),COALESCE(ss."current_date",''),
                      ss.season_number,ss.archive_status
               FROM save_slots ss JOIN careers c ON c.id=ss.career_id
               LEFT JOIN career_context cc ON cc.career_id=ss.career_id
               LEFT JOIN manager_profiles mp ON mp.id=cc.manager_id
               LEFT JOIN organizations o ON o.id=cc.current_organization_id
               WHERE ss.career_id=?""",
            arrayOf(careerId.toString())
        ).use { cursor ->
            require(cursor.moveToFirst()) { "Cannot update catalog for an unregistered save slot" }
            ContentValues().apply {
                put("save_id", cursor.getString(0)); put("career_id", careerId)
                put("display_name", cursor.getString(1)); put("manager_name", cursor.getString(2))
                put("organization_name", cursor.getString(3)); put("current_date", cursor.getString(4))
                put("season_number", cursor.getInt(5)); put("last_saved_at", savedAt)
                put("archive_status", cursor.getString(6))
            }
        }
        val updated = db.update("save_catalog", values, "career_id=?", arrayOf(careerId.toString()))
        if (updated == 0) db.insertOrThrow("save_catalog", null, values)
    }

    private fun careerScopedTables(db: SQLiteDatabase): List<String> {
        val protected = setOf("official_competition_slots", "competition_rules", "official_competition_rules", "team_slots", "official_slots", "slot_configuration", "qualification_slots", "registration_eligibility_rules")
        val result = mutableListOf<String>()
        db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { cursor ->
            while (cursor.moveToNext()) {
                val table = cursor.getString(0)
                if (table in protected || table == "save_snapshots" || table == "save_event_log") continue
                val hasCareerId = db.rawQuery("PRAGMA table_info(\"$table\")", null).use { columns ->
                    var found = false; while (columns.moveToNext()) if (columns.getString(1) == "career_id") found = true; found
                }
                if (table == "careers" || hasCareerId) result += table
            }
        }
        return result
    }

    private fun packageArchiveChecksum(packageJson: ByteArray, assets: Map<String, ByteArray>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(packageJson)
        assets.toSortedMap().forEach { (path, bytes) ->
            digest.update(0.toByte())
            digest.update(path.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun accrueDebtInterest(careerId: Long, debtId: String, through: Long = System.currentTimeMillis()): Long {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val debt = db.rawQuery("SELECT organization_id,outstanding_usd,accrued_interest_usd,annual_interest_bps,last_interest_at,maturity_at,status FROM organization_debts WHERE career_id=? AND id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','DEFAULTED')", arrayOf(careerId.toString(), debtId)).use {
                require(it.moveToFirst()) { "Debt is not active" }
                arrayOf(it.getString(0),it.getLong(1).toString(),it.getLong(2).toString(),it.getInt(3).toString(),it.getLong(4).toString(),it.getLong(5).toString(),it.getString(6))
            }
            val last = debt[4].toLong()
            require(through >= last) { "Interest date cannot move backwards" }
            val days = (through - last) / 86_400_000L
            val interest = debt[1].toLong() * debt[3].toLong() * days / (365L * 10_000L)
            val accrued = Math.addExact(debt[2].toLong(), interest)
            val status = when { debt[6] == "DEFAULTED" -> "DEFAULTED"; through > debt[5].toLong() -> "DELINQUENT"; debt[6] == "RESTRUCTURED" -> "RESTRUCTURED"; else -> "ACTIVE" }
            db.update("organization_debts", ContentValues().apply {
                put("accrued_interest_usd", accrued); put("last_interest_at", through); put("status", status)
            }, "career_id=? AND id=?", arrayOf(careerId.toString(), debtId))
            if (interest > 0) insertLedger(db, careerId, debt[0], debtId, "DEBT_INTEREST", "INTEREST", interest, "EXPENSE", "Accrued loan interest", through, affectsCash = false)
            db.setTransactionSuccessful()
            return accrued
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    fun settleSponsorPeriod(careerId: Long, dealId: String, periodStart: Long, periodEnd: Long, targetAchieved: Boolean): Long {
        require(periodEnd >= periodStart)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val deal = db.rawQuery("SELECT organization_id,annual_value_usd,penalty_usd,starts_at,ends_at,status FROM sponsor_deals WHERE career_id=? AND id=?", arrayOf(careerId.toString(), dealId)).use {
                require(it.moveToFirst()) { "Sponsor deal not found" }
                arrayOf(it.getString(0),it.getLong(1).toString(),it.getLong(2).toString(),it.getLong(3).toString(),it.getLong(4).toString(),it.getString(5))
            }
            require(deal[5] == "ACTIVE" && periodStart >= deal[3].toLong() && periodEnd <= deal[4].toLong()) { "Sponsor deal is not active for this period" }
            val gross = deal[1].toLong() / 12L
            val penalty = if (targetAchieved) 0L else minOf(gross, deal[2].toLong())
            val net = gross - penalty
            db.insertOrThrow("sponsor_settlements", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("deal_id", dealId); put("period_start", periodStart)
                put("period_end", periodEnd); put("gross_payment_usd", gross); put("penalty_usd", penalty)
                put("net_payment_usd", net); put("target_achieved", if (targetAchieved) 1 else 0)
                put("settled_at", System.currentTimeMillis())
            })
            if (gross > 0) insertLedger(db, careerId, deal[0], dealId, "SPONSOR_PERIOD", "SPONSORSHIP", gross, "INCOME", "Sponsor gross period settlement", periodEnd)
            if (penalty > 0) insertLedger(db, careerId, deal[0], dealId, "SPONSOR_PENALTY", "SPONSORSHIP", penalty, "EXPENSE", "Sponsor target penalty", periodEnd)
            if (periodEnd >= deal[4].toLong()) db.update("sponsor_deals", ContentValues().apply { put("status", "COMPLETED") }, "career_id=? AND id=?", arrayOf(careerId.toString(), dealId))
            db.setTransactionSuccessful()
            return net
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    fun processDebtRepayments(careerId: Long, organizationId: String, through: Long): Int {
        val db = helper.writableDatabase
        requireCareerOrganization(db, careerId, organizationId)
        val debtIds = mutableListOf<String>()
        db.rawQuery("SELECT id FROM organization_debts WHERE career_id=? AND organization_id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','DEFAULTED') ORDER BY maturity_at,id", arrayOf(careerId.toString(), organizationId)).use { c -> while (c.moveToNext()) debtIds += c.getString(0) }
        var paidInstallments = 0
        debtIds.forEach { debtId ->
            val terms = db.rawQuery("SELECT starts_at,maturity_at,payment_usd,last_interest_at FROM organization_debts WHERE career_id=? AND id=?", arrayOf(careerId.toString(), debtId)).use { require(it.moveToFirst()); longArrayOf(it.getLong(0),it.getLong(1),it.getLong(2),it.getLong(3)) }
            require(through >= terms[0]) { "Repayment date precedes loan start" }
            val startDate = java.time.Instant.ofEpochMilli(terms[0]).atZone(java.time.ZoneOffset.UTC).toLocalDate()
            var month = 1L
            while (terms[2] > 0) {
                val dueAt = startDate.plusMonths(month).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                if (dueAt > through || dueAt > terms[1]) break
                val live = db.rawQuery("SELECT outstanding_usd,accrued_interest_usd,(SELECT COALESCE(MAX(paid_at),0) FROM debt_payments WHERE debt_id=organization_debts.id) FROM organization_debts WHERE career_id=? AND id=?", arrayOf(careerId.toString(), debtId)).use { if (!it.moveToFirst()) longArrayOf(0,0,0) else longArrayOf(it.getLong(0),it.getLong(1),it.getLong(2)) }
                if (live[0] + live[1] <= 0) break
                if (dueAt > live[2]) {
                    accrueDebtInterest(careerId, debtId, dueAt)
                    val balance = db.rawQuery("SELECT outstanding_usd+accrued_interest_usd FROM organization_debts WHERE career_id=? AND id=?", arrayOf(careerId.toString(), debtId)).use { it.moveToFirst(); it.getLong(0) }
                    val amountDue = minOf(terms[2], balance)
                    val cash = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), organizationId)).use { if (it.moveToFirst()) it.getLong(0) else 0L }
                    if (cash >= amountDue && amountDue > 0) { payDebt(careerId, debtId, amountDue, dueAt); paidInstallments++ }
                    else { db.update("organization_debts", ContentValues().apply { put("status", "DELINQUENT") }, "career_id=? AND id=?", arrayOf(careerId.toString(), debtId)); break }
                }
                month++
            }
            val currentDebt = db.rawQuery("SELECT last_interest_at,outstanding_usd+accrued_interest_usd,status FROM organization_debts WHERE career_id=? AND id=?", arrayOf(careerId.toString(), debtId)).use { if (it.moveToFirst()) Triple(it.getLong(0),it.getLong(1),it.getString(2)) else Triple(through,0L,"PAID") }
            if (currentDebt.third != "PAID" && through >= currentDebt.first) accrueDebtInterest(careerId, debtId, through)
            val remaining = db.rawQuery("SELECT outstanding_usd+accrued_interest_usd FROM organization_debts WHERE career_id=? AND id=?", arrayOf(careerId.toString(), debtId)).use { if (it.moveToFirst()) it.getLong(0) else 0L }
            if (through > terms[1] && remaining > 0) {
                db.update("organization_debts", ContentValues().apply { put("status", "DEFAULTED") }, "career_id=? AND id=?", arrayOf(careerId.toString(), debtId))
                insertNews(db, careerId, organizationId, "FINANCE", "Loan entered default", "A loan passed its maturity date with an outstanding balance.", 100, false, debtId, through)
            }
        }
        autoSaveIfRegistered(careerId, true)
        return paidInstallments
    }

    fun terminateSponsorDeal(careerId: Long, dealId: String, breached: Boolean, at: Long = System.currentTimeMillis()): Long {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val deal = db.rawQuery("SELECT organization_id,penalty_usd,starts_at,ends_at,status FROM sponsor_deals WHERE career_id=? AND id=?", arrayOf(careerId.toString(), dealId)).use { require(it.moveToFirst()) { "Sponsor deal not found" }; arrayOf(it.getString(0),it.getLong(1).toString(),it.getLong(2).toString(),it.getLong(3).toString(),it.getString(4)) }
            require(deal[4] == "ACTIVE" && at >= deal[2].toLong() && at <= deal[3].toLong()) { "Sponsor deal is not active" }
            val penalty = if (breached) deal[1].toLong() else 0L
            db.update("sponsor_deals", ContentValues().apply { put("status", if (breached) "BREACHED" else "TERMINATED") }, "career_id=? AND id=? AND status='ACTIVE'", arrayOf(careerId.toString(), dealId))
            if (penalty > 0) insertLedger(db, careerId, deal[0], dealId, "SPONSOR_TERMINATION_PENALTY", "SPONSORSHIP", penalty, "EXPENSE", "Sponsor contract breach penalty", at)
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "SPONSOR_TERMINATED")
                put("entity_type", "ORGANIZATION"); put("entity_id", deal[0]); put("occurred_at", at)
                put("title", if (breached) "Sponsor agreement breached" else "Sponsor agreement terminated")
                put("payload_json", "{\"dealId\":\"$dealId\",\"penaltyUsd\":$penalty}")
                put("seed", 0); put("engine_version", engineVersion); put("created_at", at)
            })
            insertNews(db, careerId, deal[0], "SPONSOR", if (breached) "Sponsor agreement breached" else "Sponsor agreement ended", "The sponsor agreement is no longer active.", 100, false, dealId)
            db.setTransactionSuccessful()
            return penalty
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    fun renewSponsorDeal(careerId: Long, dealId: String, annualValueUsd: Long, targetType: String, targetValue: Int, startsAt: Long, endsAt: Long, signingBonusUsd: Long = 0, penaltyUsd: Long = 0): String {
        require(annualValueUsd >= 0 && signingBonusUsd >= 0 && penaltyUsd >= 0 && targetType.isNotBlank() && targetValue >= 0 && endsAt >= startsAt)
        val db = helper.writableDatabase
        val renewedId = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val old = db.rawQuery("SELECT organization_id,sponsor_name,ends_at,status FROM sponsor_deals WHERE career_id=? AND id=?", arrayOf(careerId.toString(), dealId)).use { require(it.moveToFirst()) { "Sponsor deal not found" }; arrayOf(it.getString(0),it.getString(1),it.getLong(2).toString(),it.getString(3)) }
            require(old[3] == "ACTIVE" || old[3] == "COMPLETED") { "Only an active or completed sponsor deal can be renewed" }
            require(startsAt > old[2].toLong()) { "Renewal must start after the previous agreement ends" }
            if (old[3] == "ACTIVE" && System.currentTimeMillis() >= old[2].toLong()) db.update("sponsor_deals", ContentValues().apply { put("status", "COMPLETED") }, "career_id=? AND id=? AND status='ACTIVE'", arrayOf(careerId.toString(), dealId))
            db.insertOrThrow("sponsor_deals", null, ContentValues().apply {
                put("id", renewedId); put("career_id", careerId); put("organization_id", old[0]); put("sponsor_name", old[1])
                put("annual_value_usd", annualValueUsd); put("signing_bonus_usd", signingBonusUsd)
                put("target_type", targetType); put("target_value", targetValue); put("penalty_usd", penaltyUsd)
                put("starts_at", startsAt); put("ends_at", endsAt); put("status", "ACTIVE")
                put("source_note", "Renewal of $dealId"); put("created_at", System.currentTimeMillis())
            })
            if (signingBonusUsd > 0) insertLedger(db, careerId, old[0], renewedId, "SPONSOR_SIGNING", "SPONSORSHIP", signingBonusUsd, "INCOME", "Sponsor renewal signing bonus", startsAt)
            insertNews(db, careerId, old[0], "SPONSOR", "Sponsor agreement renewed", "A new sponsor agreement has been signed.", 100, false, renewedId)
            db.setTransactionSuccessful()
            return renewedId
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    fun restructureDebt(careerId: Long, debtId: String, newPaymentUsd: Long, newMaturityAt: Long, at: Long = System.currentTimeMillis()) {
        require(newPaymentUsd > 0 && newMaturityAt > at)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val orgId = db.rawQuery("SELECT organization_id FROM organization_debts WHERE career_id=? AND id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','DEFAULTED')", arrayOf(careerId.toString(), debtId)).use { require(it.moveToFirst()) { "Debt cannot be restructured" }; it.getString(0) }
            db.update("organization_debts", ContentValues().apply { put("payment_usd", newPaymentUsd); put("maturity_at", newMaturityAt); put("status", "RESTRUCTURED") }, "career_id=? AND id=?", arrayOf(careerId.toString(), debtId))
            insertNews(db, careerId, orgId, "FINANCE", "Debt restructuring approved", "The lender and organization agreed to a revised repayment schedule.", 100, false, debtId)
            db.setTransactionSuccessful()
        } finally { db.endTransaction(); autoSaveIfRegistered(careerId, true) }
    }

    private fun runAiOrganizationOperations(
        db: SQLiteDatabase, careerId: Long, organizationId: String, seed: Long,
        aggressiveness: Int, youthPreference: Int, patience: Int, cashBalance: Long,
        superstarPreference: Int, financialConservatism: Int, domesticPreference: Int, riskTolerance: Int, simulatedAt: Long
    ): Int {
        val now = simulatedAt
        val simulationDate = java.time.Instant.ofEpochMilli(simulatedAt).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
        var actions = 0
        val expired = mutableListOf<Pair<String, String>>()
        db.rawQuery(
            """SELECT c.id,c.player_id FROM contracts c JOIN player_contract_terms t ON t.contract_id=c.id
               WHERE c.organization_id=? AND c.ends_at<=? AND t.status='ACTIVE' ORDER BY c.ends_at,c.id""",
            arrayOf(organizationId, now.toString())
        ).use { cur -> while (cur.moveToNext()) expired += cur.getString(0) to cur.getString(1) }
        expired.forEach { (contractId, playerId) ->
            db.update("player_contract_terms", ContentValues().apply { put("status", "EXPIRED") }, "contract_id=?", arrayOf(contractId))
            db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE player_id=? AND left_at IS NULL AND team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(now, playerId, organizationId))
            db.execSQL("DELETE FROM team_lineup_members WHERE player_id=? AND team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(playerId, organizationId))
            val eventId = UUID.randomUUID().toString()
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", eventId); put("career_id", careerId); put("event_type", "AI_CONTRACT_EXPIRED")
                put("entity_type", "PLAYER"); put("entity_id", playerId); put("occurred_at", now)
                put("title", "AI player contract expired"); put("payload_json", org.json.JSONObject().put("organizationId", organizationId).put("contractId", contractId).toString())
                put("seed", seed); put("engine_version", engineVersion); put("created_at", now)
            })
            insertNews(db, careerId, organizationId, "TRANSFER", "AI player contract expired", "The player returned to the free-agent pool after the agreement ended.", 100, false, eventId)
            actions++
        }
        val teamId = db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1 ORDER BY id LIMIT 1", arrayOf(organizationId)).use {
            if (it.moveToFirst()) it.getString(0) else return actions
        }
        val reserveCash = (cashBalance * (patience.coerceIn(0, 100).toLong() + 20L) / 100L).coerceAtMost(cashBalance)
        val availableBudget = (cashBalance - reserveCash).coerceAtLeast(0L)
        if (availableBudget >= 75_000L && aggressiveness >= 15) {
            val renewals = mutableListOf<Triple<String, String, Long>>()
            db.rawQuery(
                """SELECT c.id,c.player_id,COALESCE((SELECT AVG(value) FROM player_attributes a WHERE a.player_id=c.player_id),0)
                   FROM contracts c JOIN player_contract_terms t ON t.contract_id=c.id
                   WHERE c.organization_id=? AND c.ends_at>? AND c.ends_at<=? AND t.status='ACTIVE'
                   ORDER BY c.ends_at,c.id""",
                arrayOf(organizationId, now.toString(), (now + 30L * 86_400_000L).toString())
            ).use { cur -> while (cur.moveToNext()) if (cur.getInt(2) >= 60) renewals += Triple(cur.getString(0), cur.getString(1), cur.getLong(2)) }
            renewals.forEach { (contractId, playerId, ability) ->
                val newSalary = ability * 1_500L
                if (newSalary > availableBudget / 2L) return@forEach
                val currentTerms = db.rawQuery("SELECT contract_seasons FROM player_contract_terms WHERE contract_id=?", arrayOf(contractId)).use { it.moveToFirst(); it.getInt(0) }
                db.update("contracts", ContentValues().apply {
                    put("ends_at", now + 730L * 86_400_000L); put("salary_usd", newSalary)
                }, "id=?", arrayOf(contractId))
                db.update("player_contract_terms", ContentValues().apply {
                    put("contract_seasons", (currentTerms + 1).coerceAtMost(6)); put("status", "ACTIVE")
                }, "contract_id=?", arrayOf(contractId))
                val eventId = UUID.randomUUID().toString()
                db.insertOrThrow("world_history_events", null, ContentValues().apply {
                    put("id", eventId); put("career_id", careerId); put("event_type", "AI_CONTRACT_RENEWED")
                    put("entity_type", "PLAYER"); put("entity_id", playerId); put("occurred_at", now)
                    put("title", "AI organization renewed a player contract")
                    put("payload_json", org.json.JSONObject().put("organizationId", organizationId).put("contractId", contractId).put("salaryUsd", newSalary).toString())
                    put("seed", seed); put("engine_version", engineVersion); put("created_at", now)
                })
                insertNews(db, careerId, organizationId, "TRANSFER", "AI organization renews a player contract", "A key player agreed to an extension.", 100, false, eventId)
                actions++
            }
        }
        val rosterSize = db.rawQuery("SELECT COUNT(*) FROM team_roster_memberships WHERE team_id=? AND left_at IS NULL", arrayOf(teamId)).use { it.moveToFirst(); it.getInt(0) }
        if (rosterSize >= 8 || cashBalance <= 0 || aggressiveness < 15) return actions
        val reservedCash = (cashBalance * (patience.coerceIn(0, 100).toLong() + 20L) / 100L).coerceAtMost(cashBalance)
        val transferBudget = (cashBalance - reservedCash).coerceAtLeast(0L)
        if (transferBudget < 75_000L) return actions
        val localCountry = db.rawQuery("SELECT country_id FROM organizations WHERE id=?", arrayOf(organizationId)).use { if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else "" }
        val roleCounts = mutableMapOf<String, Int>()
        db.rawQuery("SELECT p.primary_role_id,COUNT(*) FROM team_roster_memberships rm JOIN players p ON p.id=rm.player_id WHERE rm.team_id=? AND rm.left_at IS NULL GROUP BY p.primary_role_id", arrayOf(teamId)).use { cur ->
            while (cur.moveToNext()) roleCounts[cur.getString(0)] = cur.getInt(1)
        }
        val neededRole = db.rawQuery("SELECT id FROM game_roles ORDER BY sort_order", null).use { cur ->
            var selected = ""; var minCount = Int.MAX_VALUE
            while (cur.moveToNext()) { val role = cur.getString(0); val count = roleCounts[role] ?: 0; if (count < minCount) { minCount = count; selected = role } }
            selected
        }
        data class Candidate(val id: String, val ability: Int, val age: Int, val salary: Long, val local: Boolean, val sourceOrganization: String?, val sourceTeam: String?, val sourceContract: String?, val transferFee: Long)
        val candidates = mutableListOf<Candidate>()
        db.rawQuery("""SELECT p.id,p.primary_role_id,p.nationality_country_id,
                COALESCE((SELECT AVG(value) FROM player_attributes a WHERE a.player_id=p.id),0),
                CAST((julianday(?) - julianday(p.birth_date))/365.25 AS INTEGER)
            FROM players p WHERE p.is_active=1 AND p.birth_date IS NOT NULL
              AND NOT EXISTS(SELECT 1 FROM team_roster_memberships rm WHERE rm.player_id=p.id AND rm.left_at IS NULL)
              AND NOT EXISTS(SELECT 1 FROM contracts c WHERE c.player_id=p.id AND c.ends_at>?)
              AND EXISTS(SELECT 1 FROM player_attributes a WHERE a.player_id=p.id)
            ORDER BY p.id LIMIT 500""", arrayOf(simulationDate, now.toString())).use { cur ->
            while (cur.moveToNext()) {
                val role = cur.getString(1); val ability = cur.getInt(3); val age = cur.getInt(4)
                if (role != neededRole || ability < 40 || age !in 16..28) continue
                val salary = ability.toLong() * 1_500L
                if (salary > transferBudget) continue
                val local = !cur.isNull(2) && cur.getString(2) == localCountry
                candidates += Candidate(cur.getString(0), ability, age, salary, local, null, null, null, 0L)
            }
        }
        db.rawQuery(
            """SELECT p.id,p.primary_role_id,p.nationality_country_id,
                      COALESCE((SELECT AVG(value) FROM player_attributes a WHERE a.player_id=p.id),0),
                      CAST((julianday(?) - julianday(p.birth_date))/365.25 AS INTEGER),
                      c.id,sourceTeam.organization_id,c.buyout_usd,rm.team_id
               FROM players p JOIN team_roster_memberships rm ON rm.player_id=p.id AND rm.left_at IS NULL
               JOIN teams sourceTeam ON sourceTeam.id=rm.team_id AND sourceTeam.is_active=1
               JOIN contracts c ON c.player_id=p.id AND c.organization_id=sourceTeam.organization_id
               JOIN player_contract_terms t ON t.contract_id=c.id AND t.status='ACTIVE'
               WHERE p.is_active=1 AND p.birth_date IS NOT NULL AND sourceTeam.organization_id<>?
                 AND c.ends_at>? AND c.buyout_usd IS NOT NULL
                 AND NOT EXISTS(SELECT 1 FROM career_context cc WHERE cc.current_organization_id=sourceTeam.organization_id AND cc.employment_status='EMPLOYED')
               ORDER BY p.id LIMIT 500""",
            arrayOf(simulationDate, organizationId, now.toString())
        ).use { cur ->
            while (cur.moveToNext()) {
                val role = cur.getString(1); val ability = cur.getInt(3); val age = cur.getInt(4)
                val fee = cur.getLong(7)
                val salary = ability.toLong() * 1_500L
                if (role != neededRole || ability < 45 || age !in 16..28 || fee < 0 || fee + salary > transferBudget) continue
                val local = !cur.isNull(2) && cur.getString(2) == localCountry
                candidates += Candidate(cur.getString(0), ability, age, salary, local, cur.getString(6), cur.getString(8), cur.getString(5), fee)
            }
        }
        if (candidates.isEmpty()) return actions
        val rustRanking = if (NativeBridge.isAvailable) runCatching {
            NativeBridge.rankTransferCandidates(
                aggressiveness, youthPreference, superstarPreference, financialConservatism,
                domesticPreference, riskTolerance, transferBudget,
                candidates.map { it.age }.toIntArray(),
                candidates.map { it.ability }.toIntArray(),
                candidates.map { it.salary.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }.toIntArray(),
                candidates.map { it.transferFee.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }.toIntArray(),
                candidates.map { if (it.local) 1 else 0 }.toIntArray(),
                candidates.map { 1 }.toIntArray(),
                candidates.map { 100 }.toIntArray(),
                seed
            ).toList()
        }.getOrNull() else null
        val rankedIndices = rustRanking ?: candidates.indices.sortedWith(compareByDescending<Int> { index ->
            val candidate = candidates[index]
            candidate.ability * 4 + (if (candidate.local) 20 else 0) +
                (if (candidate.age <= 20) youthPreference.coerceIn(0, 100) / 2 else 0) +
                aggressiveness.coerceIn(0, 100) -
                ((candidate.salary + candidate.transferFee) * 100 / transferBudget.coerceAtLeast(1)).toInt()
        }.thenBy { index -> (seed xor candidates[index].id.hashCode().toLong()).ushr(1) }.thenBy { index -> candidates[index].id })
        val chosen = rankedIndices.firstOrNull()?.let(candidates::getOrNull) ?: return actions
        val contractId = "ai-contract:$careerId:$organizationId:${chosen.id}:$now"
        val contractEnd = now + 730L * 86_400_000L
        if (chosen.sourceContract != null && chosen.sourceOrganization != null && chosen.sourceTeam != null) {
            db.update("player_contract_terms", ContentValues().apply { put("status", "TERMINATED") }, "contract_id=? AND status='ACTIVE'", arrayOf(chosen.sourceContract))
            db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE team_id=? AND player_id=? AND left_at IS NULL", arrayOf(now, chosen.sourceTeam, chosen.id))
            db.execSQL("DELETE FROM team_lineup_members WHERE team_id=? AND player_id=?", arrayOf(chosen.sourceTeam, chosen.id))
            if (chosen.transferFee > 0) {
                insertLedger(db, careerId, organizationId, chosen.sourceContract, "TRANSFER_FEE", "TRANSFER", chosen.transferFee, "EXPENSE", "AI player transfer fee", now, seed)
                insertLedger(db, careerId, chosen.sourceOrganization, chosen.sourceContract, "TRANSFER_INCOME", "TRANSFER", chosen.transferFee, "INCOME", "AI player transfer fee received", now, seed)
            }
        }
        db.insertOrThrow("contracts", null, ContentValues().apply {
            put("id", contractId); put("player_id", chosen.id); put("organization_id", organizationId)
            put("starts_at", now); put("ends_at", contractEnd); put("salary_usd", chosen.salary); put("buyout_usd", 0)
        })
        db.insertOrThrow("player_contract_terms", null, ContentValues().apply { put("contract_id", contractId); put("contract_seasons", 2); put("status", "ACTIVE"); put("signed_at", now) })
        db.insertOrThrow("team_roster_memberships", null, ContentValues().apply {
            put("id", "ai-roster:$careerId:$organizationId:${chosen.id}"); put("team_id", teamId); put("player_id", chosen.id)
            put("joined_at", now); putNull("left_at"); put("membership_type", "PERMANENT"); put("source", "AI_WORLD")
        })
        db.insertOrThrow("transfers", null, ContentValues().apply { put("id", UUID.randomUUID().toString()); put("player_id", chosen.id); if (chosen.sourceOrganization == null) putNull("from_organization_id") else put("from_organization_id", chosen.sourceOrganization); put("to_organization_id", organizationId); put("fee_usd", chosen.transferFee); put("completed_at", now) })
        val eventId = UUID.randomUUID().toString()
        db.insertOrThrow("world_history_events", null, ContentValues().apply {
            put("id", eventId); put("career_id", careerId); put("event_type", "AI_PLAYER_SIGNED"); put("entity_type", "PLAYER"); put("entity_id", chosen.id)
            put("occurred_at", now); put("title", "AI organization signed a free agent")
            put("payload_json", org.json.JSONObject().put("organizationId", organizationId).put("teamId", teamId).put("salaryUsd", chosen.salary).put("transferFeeUsd", chosen.transferFee).put("sourceOrganizationId", chosen.sourceOrganization).put("role", neededRole).put("ability", chosen.ability).toString())
            put("seed", seed); put("engine_version", engineVersion); put("created_at", now)
        })
        insertNews(db, careerId, organizationId, "TRANSFER", "AI organization signs a player", "A $" + chosen.salary + " annual contract was agreed for a role-gap signing; transfer fee $" + chosen.transferFee + ".", 100, false, eventId)
        return actions + 1
    }

    private fun runAiAcademyOperations(
        db: SQLiteDatabase, careerId: Long, organizationId: String, seed: Long,
        academyInvestment: Int, cashBalance: Long, simulatedAt: Long
    ): Int {
        if (academyInvestment < 20 || cashBalance < 50_000L) return 0
        val simulationDate = java.time.Instant.ofEpochMilli(simulatedAt).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
        val academyTeam = db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='ACADEMY' AND is_active=1 ORDER BY id LIMIT 1", arrayOf(organizationId)).use {
            if (it.moveToFirst()) it.getString(0) else return 0
        }
        data class AcademyPlayer(val id: String, val potential: Int, val fatigue: Int)
        val candidates = mutableListOf<AcademyPlayer>()
        db.rawQuery(
            """SELECT p.id,COALESCE(d.potential,70),COALESCE(d.fatigue,0),
                      CAST((julianday(?) - julianday(p.birth_date))/365.25 AS INTEGER)
               FROM team_roster_memberships rm JOIN players p ON p.id=rm.player_id
               LEFT JOIN player_development_profiles d ON d.player_id=p.id
               WHERE rm.team_id=? AND rm.left_at IS NULL AND p.is_active=1 AND p.birth_date IS NOT NULL
               ORDER BY COALESCE(d.potential,70) DESC,p.id LIMIT 100""",
            arrayOf(simulationDate, academyTeam)
        ).use { cur ->
            while (cur.moveToNext()) {
                val age = cur.getInt(3)
                if (age in 13..19 && cur.getInt(2) < 85) candidates += AcademyPlayer(cur.getString(0), cur.getInt(1), cur.getInt(2))
            }
        }
        if (candidates.isEmpty()) return 0
        val player = candidates.sortedWith(compareByDescending<AcademyPlayer> { it.potential - it.fatigue }.thenBy { (seed xor it.id.hashCode().toLong()).ushr(1) }).first()
        val focusKeys = listOf("mechanics", "game_sense", "communication", "decision_making", "adaptability", "composure")
        val attributes = mutableMapOf<String, Int>()
        db.rawQuery("SELECT attribute_key,value FROM player_attributes WHERE player_id=?", arrayOf(player.id)).use { cur ->
            while (cur.moveToNext()) attributes[cur.getString(0)] = cur.getInt(1)
        }
        val focus = focusKeys.filter { (attributes[it] ?: 50) < player.potential }
            .minByOrNull { attributes[it] ?: 50 } ?: return 0
        val now = simulatedAt
        val academyCoach = db.rawQuery(
            "SELECT ts.staff_id FROM team_staff ts JOIN staff_contract_terms ct ON ct.staff_id=ts.staff_id AND ct.organization_id=? AND ct.terminated_at IS NULL AND ct.ends_at>=? WHERE ts.team_id=? AND ts.role='HEAD_COACH' AND ts.ends_at IS NULL ORDER BY ts.staff_id LIMIT 1",
            arrayOf(organizationId, now.toString(), academyTeam)
        ).use { if (it.moveToFirst()) it.getString(0) else null }
        val planId = "ai-academy-plan:$careerId:$organizationId:${player.id}"
        val existingPlan = db.rawQuery("SELECT id FROM player_training_plans WHERE id=?", arrayOf(planId)).use { it.moveToFirst() }
        if (!existingPlan) {
            db.insertOrThrow("player_training_plans", null, ContentValues().apply {
                put("id", planId); put("player_id", player.id); put("team_id", academyTeam)
                put("focus_key", focus); put("intensity", "NORMAL")
                if (academyCoach == null) putNull("coach_staff_id") else put("coach_staff_id", academyCoach)
                put("is_active", 1); put("starts_at", now); put("updated_at", now)
            })
        } else {
            db.update("player_training_plans", ContentValues().apply { put("focus_key", focus); put("updated_at", now) }, "id=?", arrayOf(planId))
        }
        val currentValue = attributes[focus] ?: 50
        val newValue = (currentValue + 1).coerceAtMost(player.potential).coerceAtMost(100)
        if (attributes.containsKey(focus)) {
            db.update("player_attributes", ContentValues().apply { put("value", newValue) }, "player_id=? AND attribute_key=?", arrayOf(player.id, focus))
        } else {
            db.insertOrThrow("player_attributes", null, ContentValues().apply { put("player_id", player.id); put("attribute_key", focus); put("value", newValue) })
        }
        db.insertWithOnConflict("player_development_profiles", null, ContentValues().apply {
            put("player_id", player.id); put("potential", player.potential); put("motivation", 71)
            put("morale", 70); put("confidence", 50); put("fatigue", player.fatigue.coerceIn(0, 100))
            put("burnout", 0); put("health", 100); put("personality_key", "BALANCED"); put("updated_at", now)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        db.execSQL("UPDATE player_development_profiles SET fatigue=MIN(100,fatigue+2),motivation=MIN(100,motivation+1),updated_at=? WHERE player_id=?", arrayOf(now, player.id))
        db.insertOrThrow("player_training_sessions", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("plan_id", planId); put("player_id", player.id)
            put("focus_key", focus); put("intensity", "NORMAL"); put("attribute_delta", newValue - currentValue)
            put("fatigue_delta", 2); put("outcome", "AI_ACADEMY_DEVELOPMENT"); put("occurred_at", now)
        })
        db.insertOrThrow("world_history_events", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "AI_ACADEMY_TRAINING")
            put("entity_type", "PLAYER"); put("entity_id", player.id); put("occurred_at", now)
            put("title", "AI academy completed a training session")
            put("payload_json", org.json.JSONObject().put("organizationId", organizationId).put("teamId", academyTeam)
                .put("focus", focus).put("attributeValue", newValue).toString())
            put("seed", seed); put("engine_version", engineVersion); put("created_at", now)
        })
        return 1
    }

    private fun runAiStaffOperations(
        db: SQLiteDatabase, careerId: Long, organizationId: String, seed: Long,
        academyInvestment: Int, coachStability: Int, cashBalance: Long, simulatedAt: Long
    ): Int {
        val teams = mutableListOf<Pair<String, String>>()
        db.rawQuery(
            "SELECT id,team_type FROM teams WHERE organization_id=? AND is_active=1 AND team_type IN ('FIRST','ACADEMY') ORDER BY CASE team_type WHEN 'FIRST' THEN 0 ELSE 1 END,id",
            arrayOf(organizationId)
        ).use { cur -> while (cur.moveToNext()) teams += cur.getString(0) to cur.getString(1) }
        if (teams.isEmpty()) return 0
        val now = simulatedAt
        var actions = 0
        val expiredStaff = mutableListOf<Triple<String, String, String>>()
        db.rawQuery(
            """SELECT ts.team_id,ts.staff_id,t.team_type FROM team_staff ts
               JOIN teams t ON t.id=ts.team_id
               JOIN staff_contract_terms ct ON ct.staff_id=ts.staff_id
               WHERE t.organization_id=? AND t.is_active=1 AND ts.ends_at IS NULL
                 AND ct.terminated_at IS NULL AND ct.ends_at<=?
               ORDER BY t.team_type,ts.staff_id""",
            arrayOf(organizationId, now.toString())
        ).use { cur -> while (cur.moveToNext()) expiredStaff += Triple(cur.getString(0), cur.getString(1), cur.getString(2)) }
        expiredStaff.forEach { (teamId, staffId, teamType) ->
            db.execSQL("UPDATE team_staff SET ends_at=? WHERE team_id=? AND staff_id=? AND ends_at IS NULL", arrayOf(now, teamId, staffId))
            db.execSQL("UPDATE staff_contract_terms SET terminated_at=? WHERE staff_id=? AND organization_id=? AND terminated_at IS NULL AND ends_at<=?", arrayOf(now, staffId, organizationId, now))
            val eventId = UUID.randomUUID().toString()
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", eventId); put("career_id", careerId); put("event_type", "AI_STAFF_CONTRACT_EXPIRED")
                put("entity_type", "STAFF"); put("entity_id", staffId); put("occurred_at", now)
                put("title", "AI staff contract expired")
                put("payload_json", org.json.JSONObject().put("organizationId", organizationId).put("teamId", teamId).put("teamType", teamType).toString())
                put("seed", seed); put("engine_version", engineVersion); put("created_at", now)
            })
            insertNews(db, careerId, organizationId, "STAFF", "AI staff contract expired", "The staff member returned to the available staff pool.", 100, false, eventId)
            actions++
        }
        var remainingBudget = (cashBalance / 4L).coerceAtLeast(0L)
        if (remainingBudget < 35_000L) return actions
        teams.forEach { (teamId, teamType) ->
            val priorities = when (teamType) {
                "ACADEMY" -> if (academyInvestment >= 65) listOf("HEAD_COACH", "SCOUT", "ASSISTANT_COACH", "PERFORMANCE_COACH", "TEAM_MANAGER")
                    else listOf("HEAD_COACH", "ASSISTANT_COACH", "TEAM_MANAGER", "SCOUT", "PERFORMANCE_COACH")
                else -> if (academyInvestment >= 65) listOf("SCOUT", "ANALYST", "HEAD_COACH", "PERFORMANCE_COACH")
                    else listOf("HEAD_COACH", "ANALYST", "SCOUT", "PERFORMANCE_COACH")
            }
            for (specialization in priorities) {
                val alreadyStaffed = db.rawQuery(
                    """SELECT 1 FROM team_staff ts JOIN staff_contract_terms ct ON ct.staff_id=ts.staff_id
                       WHERE ts.team_id=? AND ts.role=? AND ts.ends_at IS NULL
                         AND ct.organization_id=? AND ct.terminated_at IS NULL AND ct.ends_at>=? LIMIT 1""",
                    arrayOf(teamId, specialization, organizationId, now.toString())
                ).use { it.moveToFirst() }
                if (alreadyStaffed) continue
                val salary = when (specialization) {
                    "HEAD_COACH" -> 75_000L
                    "ANALYST" -> 45_000L
                    "SCOUT" -> 40_000L
                    "ASSISTANT_COACH" -> 45_000L
                    else -> 35_000L
                }
                if (salary > remainingBudget) continue
                val staffId = db.rawQuery(
                    """SELECT s.id FROM staff s
                       WHERE s.is_fictional=1 AND s.specialization=?
                         AND NOT EXISTS(SELECT 1 FROM team_staff ts WHERE ts.staff_id=s.id AND ts.ends_at IS NULL)
                         AND NOT EXISTS(SELECT 1 FROM staff_contract_terms ct WHERE ct.staff_id=s.id
                           AND ct.terminated_at IS NULL AND ct.ends_at>=?)
                       ORDER BY s.id LIMIT 1""",
                    arrayOf(specialization, now.toString())
                ).use { if (it.moveToFirst()) it.getString(0) else null } ?: continue
                val contractId = "ai-staff-contract:$careerId:$organizationId:$staffId:$now"
                val endsAt = now + 730L * 86_400_000L
                db.insertOrThrow("staff_contract_terms", null, ContentValues().apply {
                    put("id", contractId); put("staff_id", staffId); put("organization_id", organizationId)
                    put("salary_usd", salary); put("contract_seasons", 2); put("workload", 55)
                    put("performance", coachStability.coerceIn(1, 100)); put("starts_at", now); put("ends_at", endsAt)
                })
                db.insertOrThrow("team_staff", null, ContentValues().apply {
                    put("team_id", teamId); put("staff_id", staffId); put("role", specialization); put("starts_at", now); putNull("ends_at")
                })
                listOf("game_knowledge", "communication", "leadership", "development", "analysis").forEach { key ->
                    db.insertWithOnConflict("staff_attributes", null, ContentValues().apply {
                        put("staff_id", staffId); put("attribute_key", key)
                        put("value", 50 + (coachStability.coerceIn(0, 100) - 50) / 5)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                }
                val eventId = UUID.randomUUID().toString()
                db.insertOrThrow("world_history_events", null, ContentValues().apply {
                    put("id", eventId); put("career_id", careerId); put("event_type", "AI_STAFF_HIRED")
                    put("entity_type", "STAFF"); put("entity_id", staffId); put("occurred_at", now)
                    put("title", "AI organization hired staff")
                    put("payload_json", org.json.JSONObject().put("organizationId", organizationId).put("teamId", teamId)
                        .put("teamType", teamType).put("specialization", specialization).put("salaryUsd", salary)
                        .put("contractId", contractId).toString())
                    put("seed", seed); put("engine_version", engineVersion); put("created_at", now)
                })
                insertNews(db, careerId, organizationId, "STAFF",
                    "AI organization hires " + specialization.lowercase().replace('_', ' '),
                    "A two-season staff agreement has been completed for the ${teamType.lowercase()} team.", 100, false, eventId)
                remainingBudget -= salary
                actions++
                break
            }
        }
        return actions
    }

    private fun resolveBankruptcy(db: SQLiteDatabase, careerId: Long, organizationId: String, at: Long, eventId: String) {
        val activeTeams = mutableListOf<String>()
        db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND is_active=1", arrayOf(organizationId)).use { c -> while (c.moveToNext()) activeTeams += c.getString(0) }
        db.execSQL("UPDATE player_contract_terms SET status='TERMINATED' WHERE contract_id IN (SELECT id FROM contracts WHERE organization_id=?) AND status='ACTIVE'", arrayOf(organizationId))
        db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE left_at IS NULL AND team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(at, organizationId))
        db.execSQL("DELETE FROM team_lineup_members WHERE team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(organizationId))
        db.execSQL("UPDATE team_staff SET ends_at=? WHERE ends_at IS NULL AND team_id IN (SELECT id FROM teams WHERE organization_id=?)", arrayOf(at, organizationId))
        db.execSQL("UPDATE staff_contract_terms SET terminated_at=? WHERE organization_id=? AND terminated_at IS NULL", arrayOf(at, organizationId))
        db.execSQL("UPDATE teams SET is_active=0 WHERE organization_id=?", arrayOf(organizationId))
        db.execSQL("UPDATE career_context SET current_organization_id=NULL,employment_status='UNEMPLOYED' WHERE current_organization_id=?", arrayOf(organizationId))

        // Keep official slot definitions immutable. Replace only the career's effective slot owner,
        // and only with a team that passes the same verified roster/country/region gates as registration.
        val affectedSlots = mutableListOf<Triple<String, String, String>>()
        db.rawQuery(
            """SELECT s.id,s.competition_id,s.eligibility_json
               FROM official_competition_slots s
               WHERE s.is_active=1 AND COALESCE(
                 (SELECT csr.new_organization_id FROM career_slot_replacements csr
                  WHERE csr.career_id=? AND csr.slot_id=s.id LIMIT 1),s.organization_id)=?
               ORDER BY s.competition_id,s.slot_key""",
            arrayOf(careerId.toString(), organizationId)
        ).use { c -> while (c.moveToNext()) affectedSlots += Triple(c.getString(0), c.getString(1), c.getString(2)) }

        var replacementCount = 0
        affectedSlots.forEach { (slotId, competitionId, eligibilityJson) ->
            val seasonId = db.rawQuery(
                """SELECT cs.id FROM competition_seasons cs
                   JOIN competitions comp ON comp.id=cs.competition_id
                   JOIN competition_format_profiles profile ON profile.competition_id=comp.id AND profile.verified=1
                   JOIN competition_rules rules ON rules.id=cs.rule_snapshot_id AND rules.is_official=1
                     AND rules.rules_version=profile.rules_version
                   WHERE cs.competition_id=? ORDER BY COALESCE(cs.starts_at,'') DESC,cs.id DESC LIMIT 1""",
                arrayOf(competitionId)
            ).use { if (it.moveToFirst()) it.getString(0) else null } ?: return@forEach
            val eligibility = runCatching { org.json.JSONObject(eligibilityJson) }.getOrNull() ?: return@forEach
            val requiredCountry = eligibility.optString("country_id").takeIf { it.isNotBlank() && it != "null" }
            val requiredRegion = eligibility.optString("region_id").takeIf { it.isNotBlank() && it != "null" }
            val candidates = mutableListOf<Triple<String, String, String>>()
            db.rawQuery(
                """SELECT t.id,o.id,COALESCE(t.country_id,o.country_id)
                   FROM teams t JOIN organizations o ON o.id=t.organization_id
                   LEFT JOIN team_roster_memberships m ON m.team_id=t.id AND m.left_at IS NULL
                   WHERE t.is_active=1 AND t.team_type='FIRST' AND o.id<>?
                     AND NOT EXISTS(SELECT 1 FROM organization_financial_status fs
                       WHERE fs.career_id=? AND fs.organization_id=o.id AND fs.status IN ('BANKRUPT','DISSOLVED'))
                     AND NOT EXISTS(SELECT 1 FROM competition_entries ce
                       WHERE ce.season_id=? AND ce.team_id=t.id)
                     AND NOT EXISTS(SELECT 1 FROM official_competition_slots other
                       WHERE other.competition_id=? AND other.is_active=1
                         AND COALESCE((SELECT csr.new_organization_id FROM career_slot_replacements csr
                           WHERE csr.career_id=? AND csr.slot_id=other.id LIMIT 1),other.organization_id)=o.id)
                   GROUP BY t.id,o.id,COALESCE(t.country_id,o.country_id)
                   HAVING COUNT(m.player_id) BETWEEN 5 AND 10
                   ORDER BY o.id,t.id""",
                arrayOf(organizationId, careerId.toString(), seasonId, competitionId, careerId.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    val teamId = c.getString(0)
                    val candidateOrg = c.getString(1)
                    val country = if (c.isNull(2)) "" else c.getString(2)
                    val eligible = when {
                        requiredCountry != null -> country == requiredCountry
                        requiredRegion != null -> db.rawQuery("SELECT region_id FROM countries WHERE id=?", arrayOf(country)).use { region ->
                            region.moveToFirst() && region.getString(0) == requiredRegion
                        }
                        else -> true
                    }
                    if (eligible) candidates += Triple(teamId, candidateOrg, country)
                }
            }
            val selected = candidates.firstOrNull() ?: return@forEach
            val replacementValues = ContentValues().apply {
                put("new_organization_id", selected.second)
                put("replaced_organization_id", organizationId)
                put("replaced_at", at)
            }
            val existingReplacement = db.rawQuery(
                "SELECT 1 FROM career_slot_replacements WHERE career_id=? AND slot_id=?",
                arrayOf(careerId.toString(), slotId)
            ).use { it.moveToFirst() }
            if (existingReplacement) {
                db.update("career_slot_replacements", replacementValues, "career_id=? AND slot_id=?", arrayOf(careerId.toString(), slotId))
            } else {
                replacementValues.put("id", "bankruptcy-slot:$careerId:$slotId")
                replacementValues.put("career_id", careerId)
                replacementValues.put("slot_id", slotId)
                replacementValues.put("competition_id", competitionId)
                db.insertOrThrow("career_slot_replacements", null, replacementValues)
            }
            replacementCount++
            val replacementEventId = UUID.randomUUID().toString()
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", replacementEventId); put("career_id", careerId); put("event_type", "ORGANIZATION_SLOT_REPLACED")
                put("entity_type", "ORGANIZATION"); put("entity_id", selected.second); put("occurred_at", at)
                put("title", "Professional slot assigned to an eligible replacement")
                put("payload_json", org.json.JSONObject().put("slotId", slotId).put("competitionId", competitionId)
                    .put("formerOrganizationId", organizationId).put("replacementOrganizationId", selected.second)
                    .put("replacementTeamId", selected.first).put("seasonId", seasonId).toString())
                put("seed", 0); put("engine_version", engineVersion); put("created_at", at)
            })
            insertNews(db, careerId, selected.second, "COMPETITION", "A vacant professional slot receives an eligible replacement",
                "The slot was reassigned within this career after the former organization entered bankruptcy.", 100, false, replacementEventId)
        }

        db.insertOrThrow("world_history_events", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "ORGANIZATION_BANKRUPTCY")
            put("entity_type", "ORGANIZATION"); put("entity_id", organizationId); put("occurred_at", at)
            put("title", "Organization enters bankruptcy")
            put("payload_json", org.json.JSONObject().put("teamCount", activeTeams.size).put("releasedRoster", true)
                .put("replacementSlots", replacementCount).toString())
            put("seed", 0); put("engine_version", engineVersion); put("created_at", at)
        })
        val slotMessage = if (replacementCount > 0) "$replacementCount professional slot(s) received an eligibility-checked replacement." else "No eligible replacement was available; affected official slots remain vacant."
        insertNews(db, careerId, organizationId, "FINANCE", "Organization enters bankruptcy proceedings",
            "Active player and staff contracts were terminated. $slotMessage Official slot definitions were not modified.", 100, false, eventId)
    }

    fun recordWorldAward(careerId: Long, season: Int, awardKey: String, recipientType: String, recipientId: String, score: Double, rationale: String): String {
        require(season in 1..60 && awardKey.isNotBlank() && recipientType.isNotBlank() && recipientId.isNotBlank())
        require(score.isFinite() && rationale.isNotBlank())
        val id = UUID.randomUUID().toString()
        helper.writableDatabase.insertOrThrow("world_awards", null, ContentValues().apply {
            put("id", id); put("career_id", careerId); put("season_number", season); put("award_key", awardKey)
            put("recipient_type", recipientType); put("recipient_id", recipientId); put("score", score)
            put("rationale", rationale); put("created_at", System.currentTimeMillis())
        })
        return id
    }

    fun recordWorldRecord(careerId: Long, recordKey: String, entityType: String, entityId: String, value: Double, season: Int, evidenceEventId: String?): String {
        require(recordKey.isNotBlank() && entityType.isNotBlank() && entityId.isNotBlank() && value.isFinite())
        require(season in 1..60)
        val id = UUID.randomUUID().toString()
        helper.writableDatabase.insertOrThrow("world_records", null, ContentValues().apply {
            put("id", id); put("career_id", careerId); put("record_key", recordKey); put("entity_type", entityType)
            put("entity_id", entityId); put("value", value); put("achieved_at", System.currentTimeMillis())
            put("season_number", season); put("evidence_event_id", evidenceEventId)
        })
        return id
    }

    fun inductHallOfFame(careerId: Long, entityType: String, entityId: String, score: Double, criteriaJson: String, rationale: String): String {
        require(entityType.isNotBlank() && entityId.isNotBlank() && score.isFinite())
        require(criteriaJson.startsWith("{") && criteriaJson.endsWith("}") && rationale.isNotBlank())
        val id = UUID.randomUUID().toString()
        helper.writableDatabase.insertOrThrow("world_hall_of_fame", null, ContentValues().apply {
            put("id", id); put("career_id", careerId); put("entity_type", entityType); put("entity_id", entityId)
            put("inducted_at", System.currentTimeMillis()); put("score", score); put("criteria_json", criteriaJson); put("rationale", rationale)
        })
        return id
    }

    fun validateEditorRecords(records: List<Map<String, String?>>): List<Stage7ValidationIssue> {
        val issues = mutableListOf<Stage7ValidationIssue>()
        val ids = mutableSetOf<String>()
        records.forEachIndexed { index, row ->
            val id = row["id"].orEmpty()
            if (id.isBlank()) issues += Stage7ValidationIssue("records[$index].id", "Stable id is required")
            else if (!ids.add(id)) issues += Stage7ValidationIssue("records[$index].id", "Duplicate id: $id")
            row.forEach { (key, value) ->
                if (key.isBlank()) issues += Stage7ValidationIssue("records[$index]", "Blank field name")
                if (value != null && value.length > 10000) issues += Stage7ValidationIssue("records[$index].$key", "Field exceeds 10000 characters")
            }
            if (row.keys.any { it.contains("competition_rule", true) || it.contains("slot_count", true) || it.contains("qualification_slot", true) }) {
                issues += Stage7ValidationIssue("records[$index]", "Competition rules and official slot counts are immutable")
            }
        }
        return issues
    }

    fun recoverDatabaseIfNeeded(): Boolean {
        val issues = runCatching { verifyDatabaseIntegrity() }.getOrElse { listOf(it.message ?: "Database integrity check failed") }
        if (issues.isEmpty()) return false
        val candidateCareerIds = mutableListOf<Long>()
        helper.readableDatabase.rawQuery(
            "SELECT snapshot_path FROM save_snapshots WHERE is_known_good=1 ORDER BY created_at DESC", null
        ).use { cur ->
            while (cur.moveToNext()) {
                val id = runCatching {
                    val payload = org.json.JSONObject(File(cur.getString(0)).readText())
                    payload.optLong("career_id", -1L).takeIf { it > 0L }
                }.getOrNull()
                if (id != null && id !in candidateCareerIds) candidateCareerIds += id
            }
        }
        for (careerId in candidateCareerIds) {
            runCatching { recoverLatestKnownGoodSnapshot(careerId) }
            if (runCatching { verifyDatabaseIntegrity().isEmpty() }.getOrDefault(false)) return true
        }
        return false
    }

    fun verifyDatabaseIntegrity(): List<String> = helper.verifyIntegrity()

    private fun requireCareerOrganization(db: SQLiteDatabase, careerId: Long, organizationId: String) {
        requireCareer(db, careerId); requireOrganization(db, organizationId)
    }
    private fun requireCareer(db: SQLiteDatabase, careerId: Long) {
        require(db.rawQuery("SELECT 1 FROM careers WHERE id=?", arrayOf(careerId.toString())).use { it.moveToFirst() }) { "Career not found" }
    }
    private fun requireOrganization(db: SQLiteDatabase, organizationId: String) {
        require(db.rawQuery("SELECT 1 FROM organizations WHERE id=?", arrayOf(organizationId)).use { it.moveToFirst() }) { "Organization not found" }
    }
    private fun insertLedger(db: SQLiteDatabase, careerId: Long, orgId: String, ref: String, type: String, category: String, amount: Long, direction: String, description: String, at: Long, seed: Long? = null, affectsCash: Boolean = true) {
        require(amount > 0)
        db.insertOrThrow("finance_ledger", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("organization_id", orgId)
            put("transaction_type", type); put("category", category); put("amount_usd", amount)
            put("direction", direction); put("occurred_at", at); put("description", description)
            put("reference_type", "WORLD_EVENT"); put("reference_id", ref); if (seed != null) put("event_seed", seed)
        })
        if (affectsCash) updateCashBalance(db, careerId, orgId, amount, direction, at)
    }

    private fun updateCashBalance(db: SQLiteDatabase, careerId: Long, orgId: String, amount: Long, direction: String, at: Long) {
        val current = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use {
            if (it.moveToFirst()) it.getLong(0) else db.rawQuery("SELECT COALESCE(SUM(balance_usd),0) FROM finance_accounts WHERE organization_id=?", arrayOf(orgId)).use { accounts -> accounts.moveToFirst(); accounts.getLong(0) }
        }
        val next = if (direction == "INCOME") Math.addExact(current, amount) else Math.subtractExact(current, amount)
        val old = db.rawQuery("SELECT insolvency_days,status FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use {
            if (it.moveToFirst()) it.getInt(0) to it.getString(1) else 0 to "ACTIVE"
        }
        val nextStatus = when { old.second == "BANKRUPT" || old.second == "DISSOLVED" -> old.second; next < 0 -> "WARNING"; else -> "ACTIVE" }
        db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", orgId); put("cash_balance_usd", next); put("insolvency_days", old.first)
            put("status", nextStatus); put("last_review_at", at); put("updated_at", at)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun insertNews(db: SQLiteDatabase, careerId: Long, orgId: String, category: String, headline: String, body: String, confidence: Int, rumor: Boolean, eventId: String, occurredAt: Long? = null) {
        val eventTime = occurredAt ?: db.rawQuery("SELECT occurred_at FROM world_history_events WHERE id=?", arrayOf(eventId)).use {
            if (it.moveToFirst()) it.getLong(0) else System.currentTimeMillis()
        }
        db.insertOrThrow("world_news", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("organization_id", orgId)
            put("category", category); put("headline", headline); put("body", body); put("occurred_at", eventTime)
            put("confidence", confidence); put("is_rumor", if (rumor) 1 else 0); put("source_event_id", eventId)
        })
    }
    private fun mixSeed(seed: Long, careerId: Long, date: String): Long {
        var value = seed xor (careerId * -7046029254386353131L)
        date.forEach { value = (value xor it.code.toLong()) * -4658895280553007687L }
        return if (value == 0L) 1L else value
    }
    private fun nextRandom(value: Long): Long = value * 6364136223846793005L + 1442695040888963407L

    override fun close() = helper.close()
}
