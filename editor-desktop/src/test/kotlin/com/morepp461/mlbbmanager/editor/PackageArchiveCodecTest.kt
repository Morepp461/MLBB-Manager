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

    @Test fun duplicateRemapsIdsAndReferencesAndPreservesProvenance() {
        val source = """{"manifest":{"package_id":"community.qa","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"QA fixture","author":"QA"},"organizations":[{"id":"org-1","name":"Org"}],"teams":[{"id":"team-1","name":"Team","team_type":"FIRST","organization_id":"org-1"}],"players":[{"id":"player-1","display_name":"Player"}],"facilities":[{"id":"facility-1","organization_id":"org-1","facility_type":"TRAINING","level":1,"condition_percent":90}]}"""
        val duplicated = PackageArchiveCodec.duplicate(source, "community.copy")
        val parsed = com.google.gson.JsonParser.parseString(duplicated).asJsonObject
        val manifest = parsed.getAsJsonObject("manifest")
        assertEquals("community.copy", manifest.get("package_id").asString)
        assertEquals("QA", manifest.get("author").asString)
        assertEquals("QA fixture", manifest.get("source_name").asString)
        val organizationId = parsed.getAsJsonArray("organizations")[0].asJsonObject.get("id").asString
        val team = parsed.getAsJsonArray("teams")[0].asJsonObject
        val facility = parsed.getAsJsonArray("facilities")[0].asJsonObject
        assertNotEquals("org-1", organizationId)
        assertEquals(organizationId, team.get("organization_id").asString)
        assertEquals(organizationId, facility.get("organization_id").asString)
        assertNotEquals("team-1", team.get("id").asString)
        assertNotEquals("player-1", parsed.getAsJsonArray("players")[0].asJsonObject.get("id").asString)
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

    @Test fun validatesFacilitiesAndHistoricalCommunityContent() {
        val input = """{"manifest":{"package_id":"community.history","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"QA fixture","author":"QA"},"organizations":[{"id":"org-a","name":"Organization A"},{"id":"org-b","name":"Organization B"}],"players":[{"id":"player-a","display_name":"Player A"}],"facilities":[{"id":"facility-a","organization_id":"org-a","facility_type":"TRAINING","level":2,"condition_percent":90}],"news_items":[{"id":"news-a","headline":"A headline","category":"WORLD","published_at":1760000000,"organization_id":"org-a"}],"rivalries":[{"id":"rivalry-a","organization_a_id":"org-a","organization_b_id":"org-b","intensity":75,"is_permanent":false,"created_at":1760000000}],"awards":[{"id":"award-a","name":"Season MVP","recipient_type":"PLAYER","recipient_id":"player-a","awarded_at":1760000000}],"hall_of_fame_entries":[{"id":"hof-a","subject_type":"PLAYER","subject_id":"player-a","category":"LEGEND","score":90.5,"recorded_at":1760000000}],"records":[{"id":"record-a","record_key":"MOST_WINS","subject_type":"PLAYER","subject_id":"player-a","value":12,"achieved_at":1760000000}]}"""
        assertTrue(PackageArchiveCodec.validate(input).toString(), PackageArchiveCodec.validate(input).isEmpty())
        val summary = PackageArchiveCodec.sectionSummary(input, emptyMap())
        assertEquals(1, summary["facilities"])
        assertEquals(1, summary["awards"])
        assertEquals(1, summary["records"])
    }

    @Test fun rejectsTamperedAssetAgainstArchiveChecksum() {
        val file = File.createTempFile("mlbb-asset-checksum", ".zip")
        val packageJson = valid
        val originalAsset = byteArrayOf(1, 2, 3)
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        digest.update(packageJson.toByteArray())
        digest.update(0.toByte())
        digest.update("assets/logo.png".toByteArray())
        digest.update(0.toByte())
        digest.update(originalAsset)
        val checksum = digest.digest().joinToString("") { "%02x".format(it) }
        val manifest = """{"format":"MLBBM-PACKAGE-1","package_id":"community.qa","version":"1.0.0","checksum_sha256":"$checksum"}"""
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(packageJson.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("assets/logo.png")); zip.write(byteArrayOf(9, 9, 9)); zip.closeEntry()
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
