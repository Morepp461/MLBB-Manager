package com.morepp461.mlbbmanager

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import org.json.JSONObject
import java.util.zip.ZipInputStream

data class CommunityPackageArchive(val json: String, val assets: Map<String, ByteArray>)

internal object CommunityPackageArchiveReader {
    private const val MAX_JSON = 20 * 1024 * 1024
    private const val MAX_ASSET = 10 * 1024 * 1024
    private const val MAX_TOTAL = 50 * 1024 * 1024
    private const val MAX_ENTRIES = 2_000

    fun read(input: InputStream): CommunityPackageArchive {
        var json: String? = null
        var manifest: String? = null
        val assets = linkedMapOf<String, ByteArray>()
        var total = 0
        var count = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                require(count <= MAX_ENTRIES) { "Package contains too many entries" }
                if (entry.isDirectory) { zip.closeEntry(); continue }
                val path = entry.name
                require(safePath(path)) { "Unsafe package path: $path" }
                val limit = when (path) { "package.json" -> MAX_JSON; "manifest.json" -> 1024 * 1024; else -> MAX_ASSET }
                val bytes = readLimited(zip, limit)
                total += bytes.size
                require(total <= MAX_TOTAL) { "Expanded package exceeds 50 MiB" }
                when {
                    path == "manifest.json" -> {
                        require(manifest == null) { "Duplicate manifest.json" }
                        manifest = bytes.toString(Charsets.UTF_8)
                    }
                    path == "package.json" -> {
                        require(json == null) { "Duplicate package.json" }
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
        val packageJson = requireNotNull(json) { "package.json is missing" }
        manifest?.let { raw ->
            val metadata = JSONObject(raw)
            require(metadata.optString("format") == "MLBBM-PACKAGE-1") { "Unsupported package archive manifest" }
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(packageJson.toByteArray(Charsets.UTF_8))
            assets.toSortedMap().forEach { (path, bytes) ->
                digest.update(0.toByte())
                digest.update(path.toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
                digest.update(bytes)
            }
            val checksum = digest.digest().joinToString("") { "%02x".format(it) }
            require(metadata.optString("checksum_sha256") == checksum) { "Package archive checksum verification failed" }
            val root = JSONObject(packageJson)
            val packageManifest = root.getJSONObject("manifest")
            require(metadata.optString("package_id") == packageManifest.optString("package_id") &&
                metadata.optString("version") == packageManifest.optString("version")) {
                "Package archive identity does not match package.json"
            }
        }
        return CommunityPackageArchive(packageJson, assets)
    }

    private fun safePath(path: String) =
        path.isNotBlank() && !path.startsWith("/") && !path.contains('\\') &&
            path.split('/').none { it.isBlank() || it == "." || it == ".." }

    private fun assetPath(path: String) =
        path.startsWith("assets/") && path.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp")

    private fun readLimited(zip: ZipInputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var count = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            count += read
            require(count <= limit) { "ZIP entry exceeds its size limit" }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
