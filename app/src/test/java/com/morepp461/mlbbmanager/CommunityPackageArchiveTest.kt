package com.morepp461.mlbbmanager

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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
