package com.morepp461.mlbbmanager.editor

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class EditorPackage(val json: String, val assets: Map<String, ByteArray>)

object PackageArchiveCodec {
    private const val MAX_JSON = 20 * 1024 * 1024
    private const val MAX_ASSET = 10 * 1024 * 1024
    private const val MAX_TOTAL = 50 * 1024 * 1024
    private const val MAX_ENTRIES = 2_000
    private val idPattern = Regex("^[A-Za-z0-9][A-Za-z0-9._:-]{0,79}$")
    private val semver = Regex("^\\d+\\.\\d+\\.\\d+(?:[-+][A-Za-z0-9.-]+)?$")
    private val collections = listOf("organizations","owners","ownership_history","teams","players","player_citizenships","player_attributes","heroes","player_hero_proficiency","staff","staff_attributes","team_staff","roster_registrations","sponsors","competitions","facilities","news_items","rivalries","awards","hall_of_fame_entries","records")
    private val protected = setOf("competition_rules","official_competition_rules","team_slots","official_slots","slot_configuration","qualification_slots","registration_eligibility_rules")

    fun read(file: File): EditorPackage {
        require(file.isFile && file.length() <= MAX_TOTAL.toLong()) { "Package file is missing or too large" }
        var json: String? = null
        var manifest: String? = null
        val assets = linkedMapOf<String, ByteArray>()
        var total = 0
        var count = 0
        ZipInputStream(FileInputStream(file)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                require(count <= MAX_ENTRIES) { "Too many ZIP entries" }
                if (entry.isDirectory) { zip.closeEntry(); continue }
                val path = entry.name
                require(safePath(path)) { "Unsafe package path: $path" }
                val entryLimit = when (path) {
                    "package.json" -> MAX_JSON
                    "manifest.json" -> 1024 * 1024
                    else -> MAX_ASSET
                }
                val bytes = readLimited(zip, entryLimit)
                total += bytes.size
                require(total <= MAX_TOTAL) { "Expanded package is too large" }
                when {
                    path == "manifest.json" -> {
                        require(manifest == null) { "Duplicate manifest.json" }
                        manifest = bytes.toString(Charsets.UTF_8)
                    }
                    path == "package.json" -> {
                        require(json == null && bytes.size <= MAX_JSON) { "Invalid or oversized package.json" }
                        json = bytes.toString(Charsets.UTF_8)
                    }
                    path.startsWith("assets/") -> {
                        require(assetPath(path)) { "Unsupported asset type: $path" }
                        require(assets.put(path, bytes) == null) { "Duplicate asset path: $path" }
                    }
                    else -> error("Unexpected package entry: $path")
                }
                zip.closeEntry()
            }
        }
        val content = requireNotNull(json) { "package.json is missing" }
        manifest?.let { raw ->
            val metadata = JsonParser.parseString(raw).asJsonObject
            require(string(metadata, "format") == "MLBBM-PACKAGE-1") { "Unsupported package archive manifest" }
            require(string(metadata, "checksum_sha256") == archiveChecksum(content.toByteArray(Charsets.UTF_8), assets)) { "Package archive checksum verification failed" }
            val packageManifest = JsonParser.parseString(content).asJsonObject.getAsJsonObject("manifest")
            require(string(metadata, "package_id") == string(packageManifest, "package_id") &&
                string(metadata, "version") == string(packageManifest, "version")) { "Package archive identity does not match package.json" }
        }
        val issues = validate(content, assets)
        require(issues.isEmpty()) { issues.joinToString("\n") }
        return EditorPackage(content, assets)
    }

    fun write(file: File, json: String, assets: Map<String, ByteArray> = emptyMap()) {
        val issues = validate(json, assets)
        require(issues.isEmpty()) { issues.joinToString("\n") }
        val root = JsonParser.parseString(json).asJsonObject
        val packageManifest = root.getAsJsonObject("manifest")
        val packageBytes = json.toByteArray(Charsets.UTF_8)
        val archiveManifest = JsonObject().apply {
            addProperty("format", "MLBBM-PACKAGE-1")
            addProperty("package_id", string(packageManifest, "package_id"))
            addProperty("version", string(packageManifest, "version"))
            addProperty("checksum_sha256", archiveChecksum(packageBytes, assets))
        }
        val parent = file.absoluteFile.parentFile
        require(parent.mkdirs() || parent.isDirectory) { "Cannot create package export directory" }
        val temporary = File.createTempFile(".${file.name}.", ".tmp", parent)
        try {
            ZipOutputStream(FileOutputStream(temporary)).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json")); zip.write(archiveManifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
                zip.putNextEntry(ZipEntry("package.json"))
                zip.write(packageBytes)
                zip.closeEntry()
                assets.toSortedMap().forEach { (path, bytes) ->
                    require(safePath(path) && assetPath(path) && bytes.size <= MAX_ASSET) { "Invalid asset: $path" }
                    zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry()
                }
            }
            try {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    fun validate(json: String, assets: Map<String, ByteArray> = emptyMap()): List<String> {
        if (json.toByteArray(Charsets.UTF_8).size > MAX_JSON) return listOf("package.json exceeds 20 MiB")
        val parsed = runCatching { JsonParser.parseString(json) }.getOrElse { return listOf("Invalid JSON: ${it.message}") }
        if (!parsed.isJsonObject) return listOf("Package root must be an object")
        val root = parsed.asJsonObject
        val manifest = root.getAsJsonObject("manifest") ?: return listOf("manifest is required")
        val issues = mutableListOf<String>()
        val packageId = string(manifest, "package_id")
        val version = string(manifest, "version")
        val minVersion = string(manifest, "min_game_version")
        if (!idPattern.matches(packageId)) issues += "Invalid manifest.package_id"
        if (!semver.matches(version)) issues += "Invalid manifest.version"
        if (!semver.matches(minVersion)) issues += "Invalid manifest.min_game_version"
        if (manifest.get("content_schema_version")?.let { runCatching { it.asInt }.getOrNull() } != 1) issues += "Unsupported content_schema_version"
        if (string(manifest, "license_id").isBlank()) issues += "manifest.license_id is required"
        if (string(manifest, "source_name").isBlank()) issues += "manifest.source_name is required"
        protected.forEach { key -> if (containsKey(root, key)) issues += "Protected competition rule/slot field is forbidden: $key" }
        collections.forEach { key ->
            val value = root.get(key) ?: return@forEach
            if (!value.isJsonArray) { issues += "$key must be an array"; return@forEach }
            val ids = mutableSetOf<String>()
            value.asJsonArray.forEachIndexed { index, row ->
                if (!row.isJsonObject) issues += "$key[$index] must be an object"
                else {
                    val identity = identity(row.asJsonObject)
                    if (identity.isBlank()) issues += "$key[$index] is missing a stable identity"
                    else if (!ids.add(identity)) issues += "$key[$index] duplicates identity $identity"
                }
            }
        }
        val rosterMode = string(manifest, "roster_validation_mode").ifBlank { "CAREER" }
        if (rosterMode !in setOf("CAREER", "REFERENCE_SNAPSHOT")) issues += "Invalid manifest.roster_validation_mode"
        val packageCollections = collections.associateWith { key ->
            root.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { element -> element.isJsonObject }?.asJsonObject } ?: emptyList()
        }
        fun ids(key: String) = packageCollections[key].orEmpty().mapNotNull { string(it, "id").takeIf(String::isNotBlank) }.toSet()
        fun required(row: JsonObject, field: String, table: String, index: Int, max: Int) {
            val value = string(row, field)
            if (value.isBlank() || value.length > max) issues += "$table[$index].$field is required (max $max)"
        }
        fun reference(table: String, field: String, targetIds: Set<String>) {
            packageCollections[table].orEmpty().forEachIndexed { index, row ->
                val value = string(row, field)
                if (value.isNotBlank() && value !in targetIds) issues += "$table[$index].$field references missing ID $value"
            }
        }
        val organizationIds = ids("organizations")
        val ownerIds = ids("owners")
        val teamIds = ids("teams")
        val playerIds = ids("players")
        val staffIds = ids("staff")
        val heroIds = ids("heroes")
        packageCollections["organizations"].orEmpty().forEachIndexed { i, row -> required(row, "name", "organizations", i, 100) }
        packageCollections["owners"].orEmpty().forEachIndexed { i, row -> required(row, "display_name", "owners", i, 100) }
        packageCollections["ownership_history"].orEmpty().forEachIndexed { i, row ->
            required(row, "organization_id", "ownership_history", i, 80); required(row, "owner_id", "ownership_history", i, 80)
            val share = row.get("share_percent")?.let { runCatching { it.asDouble }.getOrNull() }
            if (share == null || share <= 0.0 || share > 100.0) issues += "ownership_history[$i].share_percent must be in (0,100]"
        }
        reference("ownership_history", "organization_id", organizationIds)
        reference("ownership_history", "owner_id", ownerIds)
        packageCollections["teams"].orEmpty().forEachIndexed { i, row ->
            required(row, "name", "teams", i, 100); required(row, "organization_id", "teams", i, 80)
            if (string(row, "team_type") !in setOf("FIRST", "ACADEMY")) issues += "teams[$i].team_type must be FIRST or ACADEMY"
        }
        reference("teams", "organization_id", organizationIds)
        packageCollections["players"].orEmpty().forEachIndexed { i, row ->
            required(row, "display_name", "players", i, 80)
            val birthDate = string(row, "birth_date")
            if (birthDate.isNotBlank()) {
                val parsed = runCatching { java.time.LocalDate.parse(birthDate) }.getOrNull()
                if (parsed == null || parsed.isAfter(java.time.LocalDate.now())) issues += "players[$i].birth_date must be a valid non-future ISO date"
            }
        }
        packageCollections["player_citizenships"].orEmpty().forEachIndexed { i, row ->
            required(row, "player_id", "player_citizenships", i, 80); required(row, "country_id", "player_citizenships", i, 2)
        }
        reference("player_citizenships", "player_id", playerIds)
        packageCollections["player_attributes"].orEmpty().forEachIndexed { i, row ->
            required(row, "player_id", "player_attributes", i, 80); required(row, "attribute_key", "player_attributes", i, 60)
            val value = row.get("value")?.let { runCatching { it.asInt }.getOrNull() }
            if (value == null || value !in 1..100) issues += "player_attributes[$i].value must be 1..100"
        }
        reference("player_attributes", "player_id", playerIds)
        packageCollections["heroes"].orEmpty().forEachIndexed { i, row -> required(row, "display_name", "heroes", i, 80) }
        packageCollections["player_hero_proficiency"].orEmpty().forEachIndexed { i, row ->
            required(row, "player_id", "player_hero_proficiency", i, 80); required(row, "hero_id", "player_hero_proficiency", i, 80)
            val value = row.get("proficiency")?.let { runCatching { it.asInt }.getOrNull() }
            if (value == null || value !in 1..100) issues += "player_hero_proficiency[$i].proficiency must be 1..100"
        }
        reference("player_hero_proficiency", "player_id", playerIds)
        reference("player_hero_proficiency", "hero_id", heroIds)
        packageCollections["staff"].orEmpty().forEachIndexed { i, row ->
            required(row, "display_name", "staff", i, 80); required(row, "specialization", "staff", i, 60)
        }
        packageCollections["staff_attributes"].orEmpty().forEachIndexed { i, row ->
            required(row, "staff_id", "staff_attributes", i, 80); required(row, "attribute_key", "staff_attributes", i, 60)
            val value = row.get("value")?.let { runCatching { it.asInt }.getOrNull() }
            if (value == null || value !in 1..100) issues += "staff_attributes[$i].value must be 1..100"
        }
        reference("staff_attributes", "staff_id", staffIds)
        packageCollections["team_staff"].orEmpty().forEachIndexed { i, row ->
            required(row, "team_id", "team_staff", i, 80); required(row, "staff_id", "team_staff", i, 80); required(row, "role", "team_staff", i, 60)
        }
        reference("team_staff", "team_id", teamIds)
        reference("team_staff", "staff_id", staffIds)
        packageCollections["roster_registrations"].orEmpty().forEachIndexed { i, row ->
            required(row, "team_id", "roster_registrations", i, 80); required(row, "player_id", "roster_registrations", i, 80)
            required(row, "competition_season_id", "roster_registrations", i, 80)
        }
        reference("roster_registrations", "team_id", teamIds)
        reference("roster_registrations", "player_id", playerIds)
        packageCollections["sponsors"].orEmpty().forEachIndexed { i, row -> required(row, "name", "sponsors", i, 100) }
        packageCollections["competitions"].orEmpty().forEachIndexed { i, row -> required(row, "name", "competitions", i, 120) }
        packageCollections["facilities"].orEmpty().forEachIndexed { i, row ->
            required(row, "organization_id", "facilities", i, 80); required(row, "facility_type", "facilities", i, 60)
            val level = row.get("level")?.let { runCatching { it.asInt }.getOrNull() }
            val condition = row.get("condition_percent")?.let { runCatching { it.asInt }.getOrNull() }
            if (level == null || level < 0) issues += "facilities[$i].level must be non-negative"
            if (condition == null || condition !in 0..100) issues += "facilities[$i].condition_percent must be 0..100"
        }
        reference("facilities", "organization_id", organizationIds)
        packageCollections["news_items"].orEmpty().forEachIndexed { i, row ->
            required(row, "headline", "news_items", i, 200); required(row, "category", "news_items", i, 40)
            if (row.get("published_at")?.let { runCatching { it.asLong }.isSuccess } != true) issues += "news_items[$i].published_at must be an integer timestamp"
        }
        reference("news_items", "organization_id", organizationIds)
        reference("news_items", "team_id", teamIds)
        reference("news_items", "player_id", playerIds)
        packageCollections["rivalries"].orEmpty().forEachIndexed { i, row ->
            required(row, "organization_a_id", "rivalries", i, 80); required(row, "organization_b_id", "rivalries", i, 80)
            if (string(row, "organization_a_id") == string(row, "organization_b_id")) issues += "rivalries[$i] must reference two different organizations"
            val intensity = row.get("intensity")?.let { runCatching { it.asInt }.getOrNull() }
            if (intensity == null || intensity !in 1..100) issues += "rivalries[$i].intensity must be 1..100"
        }
        reference("rivalries", "organization_a_id", organizationIds)
        reference("rivalries", "organization_b_id", organizationIds)
        packageCollections["awards"].orEmpty().forEachIndexed { i, row ->
            required(row, "name", "awards", i, 120); required(row, "recipient_type", "awards", i, 20)
            required(row, "recipient_id", "awards", i, 80)
            if (row.get("awarded_at")?.let { runCatching { it.asLong }.isSuccess } != true) issues += "awards[$i].awarded_at must be an integer timestamp"
        }
        packageCollections["hall_of_fame_entries"].orEmpty().forEachIndexed { i, row ->
            required(row, "subject_type", "hall_of_fame_entries", i, 20); required(row, "subject_id", "hall_of_fame_entries", i, 80)
            required(row, "category", "hall_of_fame_entries", i, 60)
            val score = row.get("score")?.let { runCatching { it.asDouble }.getOrNull() }
            if (score == null || !score.isFinite() || score < 0.0) issues += "hall_of_fame_entries[$i].score must be a finite non-negative number"
        }
        packageCollections["records"].orEmpty().forEachIndexed { i, row ->
            required(row, "record_key", "records", i, 80); required(row, "subject_type", "records", i, 20)
            required(row, "subject_id", "records", i, 80)
            val value = row.get("value")?.let { runCatching { it.asDouble }.getOrNull() }
            if (value == null || !value.isFinite()) issues += "records[$i].value must be finite"
        }
        val rosterCounts = mutableMapOf<Pair<String, String>, Int>()
        packageCollections["roster_registrations"].orEmpty().forEach { row ->
            if (row.get("released_at")?.isJsonNull != false) {
                val key = string(row, "team_id") to string(row, "competition_season_id")
                rosterCounts[key] = (rosterCounts[key] ?: 0) + 1
            }
        }
        val minimumRoster = if (rosterMode == "REFERENCE_SNAPSHOT") 5 else 6
        rosterCounts.forEach { (key, count) ->
            if (count !in minimumRoster..10) issues += "Active roster ${key.first}/${key.second} must contain $minimumRoster–10 players; found $count"
        }
        val maxGameVersion = string(manifest, "max_game_version")
        if (maxGameVersion.isNotBlank() && !semver.matches(maxGameVersion)) issues += "Invalid manifest.max_game_version"

        var assetBytes = 0L
        if (assets.size > MAX_ENTRIES) issues += "Too many assets"
        assets.forEach { (path, bytes) ->
            if (!safePath(path) || !assetPath(path)) issues += "Invalid asset path/type: $path"
            if (bytes.size > MAX_ASSET) issues += "Asset exceeds 10 MiB: $path"
            assetBytes += bytes.size
        }
        if (assetBytes > MAX_TOTAL) issues += "Assets exceed 50 MiB"
        return issues.distinct()
    }

    fun sectionSummary(json: String, assets: Map<String, ByteArray>): Map<String, Int> {
        val root = JsonParser.parseString(json).asJsonObject
        return collections.associateWith { key -> root.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.size() ?: 0 } + ("assets" to assets.size)
    }

    fun duplicate(json: String, newPackageId: String): String {
        require(idPattern.matches(newPackageId)) { "Invalid duplicate package ID" }
        val root = JsonParser.parseString(json).asJsonObject
        val manifest = root.getAsJsonObject("manifest") ?: error("manifest is required")
        manifest.addProperty("package_id", newPackageId)
        val idMaps = collections.associateWith { collection ->
            root.get(collection)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { element ->
                element.takeIf { it.isJsonObject }?.asJsonObject?.let { row ->
                    string(row, "id").takeIf(String::isNotBlank)?.let { oldId ->
                        oldId to "${newPackageId.take(16)}:${collection.take(8)}:${sha256("$newPackageId|$collection|$oldId".toByteArray(Charsets.UTF_8)).take(16)}"
                    }
                }
            }?.toMap().orEmpty()
        }
        fun remap(target: String, value: String): String = idMaps[target]?.get(value) ?: value
        collections.forEach { collection ->
            root.get(collection)?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { element ->
                if (element.isJsonObject) {
                    val row = element.asJsonObject
                    val oldId = string(row, "id")
                    if (oldId.isNotBlank()) row.addProperty("id", remap(collection, oldId))
                }
            }
        }
        fun remapField(collection: String, field: String, target: String) {
            root.get(collection)?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { element ->
                if (element.isJsonObject) {
                    val row = element.asJsonObject
                    if (row.has(field) && !row.get(field).isJsonNull) row.addProperty(field, remap(target, string(row, field)))
                }
            }
        }
        remapField("ownership_history", "organization_id", "organizations")
        remapField("ownership_history", "owner_id", "owners")
        remapField("teams", "organization_id", "organizations")
        remapField("player_citizenships", "player_id", "players")
        remapField("player_attributes", "player_id", "players")
        remapField("player_hero_proficiency", "player_id", "players")
        remapField("player_hero_proficiency", "hero_id", "heroes")
        remapField("staff_attributes", "staff_id", "staff")
        remapField("team_staff", "team_id", "teams")
        remapField("team_staff", "staff_id", "staff")
        remapField("roster_registrations", "team_id", "teams")
        remapField("roster_registrations", "player_id", "players")
        remapField("facilities", "organization_id", "organizations")
        remapField("news_items", "organization_id", "organizations")
        remapField("news_items", "team_id", "teams")
        remapField("news_items", "player_id", "players")
        remapField("rivalries", "organization_a_id", "organizations")
        remapField("rivalries", "organization_b_id", "organizations")
        root.get("awards")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { element ->
            if (element.isJsonObject) {
                val row = element.asJsonObject
                val target = when (string(row, "recipient_type")) {
                    "PLAYER" -> "players"; "TEAM" -> "teams"; "ORGANIZATION" -> "organizations"
                    "OWNER" -> "owners"; "STAFF" -> "staff"; else -> null
                }
                if (target != null) row.addProperty("recipient_id", remap(target, string(row, "recipient_id")))
            }
        }
        listOf("hall_of_fame_entries", "records").forEach { collection ->
            root.get(collection)?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { element ->
                if (element.isJsonObject) {
                    val row = element.asJsonObject
                    val target = when (string(row, "subject_type")) {
                        "PLAYER" -> "players"; "TEAM" -> "teams"; "ORGANIZATION" -> "organizations"
                        "OWNER" -> "owners"; "STAFF" -> "staff"; "HERO" -> "heroes"; else -> null
                    }
                    if (target != null) row.addProperty("subject_id", remap(target, string(row, "subject_id")))
                }
            }
        }
        val duplicated = root.toString()
        val issues = validate(duplicated)
        require(issues.isEmpty()) { issues.joinToString("\\n") }
        return duplicated
    }

    fun compare(left: String, right: String): List<String> {
        val a = JsonParser.parseString(left).asJsonObject
        val b = JsonParser.parseString(right).asJsonObject
        val leftManifest = a.getAsJsonObject("manifest")
        val rightManifest = b.getAsJsonObject("manifest")
        val result = mutableListOf(
            "Package: ${string(leftManifest, "package_id")} v${string(leftManifest, "version")} vs ${string(rightManifest, "package_id")} v${string(rightManifest, "version")}"
        )
        val manifestKeys = (leftManifest.keySet() + rightManifest.keySet()).toSortedSet()
        manifestKeys.forEach { key ->
            val before = leftManifest.get(key)
            val after = rightManifest.get(key)
            if (before != after) result += "manifest.$key: ${before ?: "<missing>"} -> ${after ?: "<missing>"}"
        }
        collections.forEach { key ->
            fun records(root: JsonObject): Map<String, JsonObject> =
                root.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { element ->
                    element.takeIf { it.isJsonObject }?.asJsonObject
                }?.associateBy { identity(it) } ?: emptyMap()
            val before = records(a)
            val after = records(b)
            (before.keys - after.keys).sorted().forEach { id -> result += "$key[$id]: removed" }
            (after.keys - before.keys).sorted().forEach { id -> result += "$key[$id]: added" }
            (before.keys intersect after.keys).sorted().forEach { id ->
                val oldRow = before.getValue(id)
                val newRow = after.getValue(id)
                (oldRow.keySet() + newRow.keySet()).toSortedSet().forEach { field ->
                    val oldValue = oldRow.get(field)
                    val newValue = newRow.get(field)
                    if (oldValue != newValue) result += "$key[$id].$field: ${oldValue ?: "<missing>"} -> ${newValue ?: "<missing>"}"
                }
            }
        }
        if (result.size == 1) result += "No manifest or record-level differences found."
        return result
    }

    private fun archiveChecksum(packageJson: ByteArray, assets: Map<String, ByteArray>): String {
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

    private fun string(obj: JsonObject?, key: String) = obj?.get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asString.trim() }.getOrDefault("") } ?: ""
    private fun identity(row: JsonObject): String {
        row.get("id")?.takeIf { !it.isJsonNull }?.let { return runCatching { it.asString }.getOrDefault("") }
        return listOf("team_id","player_id","staff_id","hero_id","attribute_key").mapNotNull { k -> row.get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asString }.getOrNull() } }.joinToString("|")
    }
    private fun containsKey(element: JsonElement, key: String): Boolean = when {
        element.isJsonObject -> element.asJsonObject.entrySet().any { (name, value) -> name.equals(key, true) || containsKey(value, key) }
        element.isJsonArray -> element.asJsonArray.any { containsKey(it, key) }
        else -> false
    }
    private fun safePath(path: String) = path.isNotBlank() && !path.startsWith("/") && !path.contains('\\') && path.split('/').none { it.isBlank() || it == "." || it == ".." }
    private fun assetPath(path: String) = path.startsWith("assets/") && path.substringAfterLast('.', "").lowercase() in setOf("png","jpg","jpeg","webp")
    private fun readLimited(zip: ZipInputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            total += read
            require(total <= limit) { "ZIP entry exceeds size limit" }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
