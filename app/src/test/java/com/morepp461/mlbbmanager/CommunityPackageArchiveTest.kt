package com.morepp461.mlbbmanager

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityPackageArchiveTest {
    @Test fun readsPackageJsonAndAssets() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("package.json")); zip.write("{\"manifest\":{}}".toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("assets/logo.png")); zip.write(byteArrayOf(1,2,3)); zip.closeEntry()
        }
        val result = CommunityPackageArchiveReader.read(ByteArrayInputStream(bytes.toByteArray()))
        assertTrue(result.json.contains("manifest"))
        assertArrayEquals(byteArrayOf(1,2,3), result.assets.getValue("assets/logo.png"))
    }

    @Test fun verifiesPortableArchiveManifestChecksumAndIdentity() {
        val packageJson = """{"manifest":{"package_id":"community.qa","version":"1.0.0"}}"""
        val checksum = java.security.MessageDigest.getInstance("SHA-256")
            .digest(packageJson.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val manifest = """{"format":"MLBBM-PACKAGE-1","package_id":"community.qa","version":"1.0.0","checksum_sha256":"$checksum"}"""
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(packageJson.toByteArray()); zip.closeEntry()
        }
        assertEquals(packageJson, CommunityPackageArchiveReader.read(ByteArrayInputStream(bytes.toByteArray())).json)
    }

    @Test fun rejectsTamperedPackageJsonWhenChecksumManifestExists() {
        val packageJson = """{"manifest":{"package_id":"community.qa","version":"1.0.0"}}"""
        val manifest = """{"format":"MLBBM-PACKAGE-1","package_id":"community.qa","version":"1.0.0","checksum_sha256":"0000000000000000000000000000000000000000000000000000000000000000"}"""
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(packageJson.toByteArray()); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) {
            CommunityPackageArchiveReader.read(ByteArrayInputStream(bytes.toByteArray()))
        }
    }

    @Test fun rejectsTamperedAssetWhenChecksumManifestExists() {
        val packageJson = """{"manifest":{"package_id":"community.assets","version":"1.0.0"}}"""
        val originalAsset = byteArrayOf(1, 2, 3)
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        digest.update(packageJson.toByteArray())
        digest.update(0.toByte())
        digest.update("assets/logo.png".toByteArray())
        digest.update(0.toByte())
        digest.update(originalAsset)
        val checksum = digest.digest().joinToString("") { "%02x".format(it) }
        val manifest = """{"format":"MLBBM-PACKAGE-1","package_id":"community.assets","version":"1.0.0","checksum_sha256":"$checksum"}"""
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(packageJson.toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("assets/logo.png")); zip.write(byteArrayOf(9, 9, 9)); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) {
            CommunityPackageArchiveReader.read(ByteArrayInputStream(bytes.toByteArray()))
        }
    }

    @Test fun rejectsZipPathTraversal() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("../package.json")); zip.write("{}".toByteArray()); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) {
            CommunityPackageArchiveReader.read(ByteArrayInputStream(bytes.toByteArray()))
        }
    }
}
