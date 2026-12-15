package com.morepp461.mlbbmanager.editor

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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
    private val collections = listOf("organizations","owners","ownership_history","teams","players","player_citizenships","player_attributes","heroes","player_hero_proficiency","staff","staff_attributes","team_staff","roster_registrations","sponsors","competitions")
    private val protected = setOf("competition_rules","official_competition_rules","team_slots","official_slots","slot_configuration","qualification_slots","registration_eligibility_rules")

    fun read(file: File): EditorPackage {
        require(file.isFile && file.length() <= MAX_TOTAL.toLong()) { "Package file is missing or too large" }
        var json: String? = null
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
                val bytes = readLimited(zip, MAX_ASSET)
                total += bytes.size
                require(total <= MAX_TOTAL) { "Expanded package is too large" }
                when {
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
        val issues = validate(content, assets)
        require(issues.isEmpty()) { issues.joinToString("\n") }
        return EditorPackage(content, assets)
    }

    fun write(file: File, json: String, assets: Map<String, ByteArray> = emptyMap()) {
        val issues = validate(json, assets)
        require(issues.isEmpty()) { issues.joinToString("\n") }
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("package.json"))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            assets.toSortedMap().forEach { (path, bytes) ->
                require(safePath(path) && assetPath(path) && bytes.size <= MAX_ASSET) { "Invalid asset: $path" }
                zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry()
            }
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

    fun compare(left: String, right: String): List<String> {
        val a = JsonParser.parseString(left).asJsonObject
        val b = JsonParser.parseString(right).asJsonObject
        val result = mutableListOf("Package IDs: ${string(a.getAsJsonObject("manifest"), "package_id")} vs ${string(b.getAsJsonObject("manifest"), "package_id")}")
        collections.forEach { key ->
            val leftCount = a.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.size() ?: 0
            val rightCount = b.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.size() ?: 0
            if (leftCount != rightCount) result += "$key: $leftCount vs $rightCount"
        }
        if (result.size == 1) result += "All supported collection counts match."
        return result
    }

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
