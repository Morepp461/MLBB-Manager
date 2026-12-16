package com.morepp461.mlbbmanager.editor

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class PackageArchiveCodecTest {
    private val valid = """{"manifest":{"package_id":"community.qa","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"QA fixture","author":"QA"},"organizations":[],"teams":[],"players":[]}"""

    @Test fun validatesManifestAndCollections() { assertTrue(PackageArchiveCodec.validate(valid).isEmpty()) }

    @Test fun rejectsDuplicateIdsAndProtectedRules() {
        val input = """{"manifest":{"package_id":"community.qa","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0","source_name":"QA"},"players":[{"id":"p1"},{"id":"p1"}],"competition_rules":[]}"""
        val issues = PackageArchiveCodec.validate(input)
        assertTrue(issues.any { it.contains("duplicates identity") })
        assertTrue(issues.any { it.contains("Protected competition") })
    }

    @Test fun rejectsBrokenReferencesAndInvalidActiveRosterSizes() {
        val input = """{"manifest":{"package_id":"community.qa","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0","source_name":"QA","roster_validation_mode":"CAREER"},"organizations":[],"teams":[{"id":"team-1","name":"QA Team","team_type":"FIRST","organization_id":"missing-org"}],"players":[{"id":"player-1","display_name":"QA Player"}],"roster_registrations":[{"id":"registration-1","team_id":"team-1","player_id":"player-1","competition_season_id":"season-1","registered_at":1}]}"""
        val issues = PackageArchiveCodec.validate(input)
        assertTrue(issues.any { it.contains("references missing ID missing-org") })
        assertTrue(issues.any { it.contains("must contain 6–10 players") })
    }

    @Test fun zipRoundTripPreservesJsonAndAssets() {
        val file = File.createTempFile("mlbb-package", ".zip")
        val assets = mapOf("assets/logo.png" to byteArrayOf(1,2,3,4))
        PackageArchiveCodec.write(file, valid, assets)
        val loaded = PackageArchiveCodec.read(file)
        assertEquals(valid, loaded.json)
        assertArrayEquals(assets.getValue("assets/logo.png"), loaded.assets.getValue("assets/logo.png"))
        file.delete()
    }

    @Test fun duplicateChangesOnlyPackageIdentityAndPreservesProvenance() {
        val duplicated = PackageArchiveCodec.duplicate(valid, "community.copy")
        val parsed = com.google.gson.JsonParser.parseString(duplicated).asJsonObject
        val manifest = parsed.getAsJsonObject("manifest")
        assertEquals("community.copy", manifest.get("package_id").asString)
        assertEquals("QA", manifest.get("author").asString)
        assertEquals("QA fixture", manifest.get("source_name").asString)
        assertTrue(PackageArchiveCodec.validate(duplicated).isEmpty())
    }

    @Test fun compareReportsRecordLevelChanges() {
        val left = """{"manifest":{"package_id":"community.qa","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"QA fixture","author":"QA"},"players":[{"id":"p1","display_name":"Player One"}]}"""
        val right = """{"manifest":{"package_id":"community.qa","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"QA fixture","author":"QA"},"players":[{"id":"p1","display_name":"Player Two"},{"id":"p2","display_name":"Player Three"}]}"""
        val differences = PackageArchiveCodec.compare(left, right)
        assertTrue(differences.any { it.contains("players[p1].display_name") && it.contains("Player One") && it.contains("Player Two") })
        assertTrue(differences.any { it.contains("players[p2]: added") })
    }

    @Test fun rejectsTamperedPackageJsonAgainstArchiveChecksum() {
        val file = File.createTempFile("mlbb-checksum", ".zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write("""{"format":"MLBBM-PACKAGE-1","package_id":"community.qa","version":"1.0.0","checksum_sha256":"0000000000000000000000000000000000000000000000000000000000000000"}""".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(valid.toByteArray()); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) { PackageArchiveCodec.read(file) }
        file.delete()
    }

    @Test fun rejectsPathTraversal() {
        val file = File.createTempFile("mlbb-malformed", ".zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("../package.json")); zip.write(valid.toByteArray()); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) { PackageArchiveCodec.read(file) }
        file.delete()
    }
}
