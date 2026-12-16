package com.morepp461.mlbbmanager

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults

import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Composable
fun DatabaseEditorScreen(
    store: Stage7SystemsStore,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<PackageImportResult?>(null) }
    var packages by remember { mutableStateOf(emptyList<Stage7PackageSummary>()) }
    var exportPackageId by remember { mutableStateOf<String?>(null) }
    var packageJson by remember { mutableStateOf("") }
    var packageAssets by remember { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }
    var replaceExisting by remember { mutableStateOf(false) }
    var duplicateDialog by remember { mutableStateOf(false) }
    var duplicateId by remember { mutableStateOf("") }
    var comparisonText by remember { mutableStateOf<String?>(null) }
    fun refreshPackages() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { store.availableCommunityPackages() } }
                .onSuccess { packages = it }
                .onFailure { onError(it.message ?: "Package list failed.") }
        }
    }
    LaunchedEffect(Unit) { refreshPackages() }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val packageId = exportPackageId
        if (uri != null && packageId != null) {
            busy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri) ?: error("Cannot create package ZIP")
                        output.use { store.exportCommunityPackage(packageId, it) }
                    }
                }.onSuccess { onMessage("Exported community package $packageId.") }
                    .onFailure { onError(it.message ?: "Package export failed.") }
                busy = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("Cannot open selected package")
                        input.use { CommunityPackageArchiveReader.read(it) }
                    }
                }.onSuccess { archive ->
                    packageJson = archive.json
                    packageAssets = archive.assets
                    replaceExisting = false
                    onMessage("Package loaded into the Android editor. Review and edit its JSON before importing.")
                }.onFailure { onError(it.message ?: "Package could not be opened.") }
                busy = false
            }
        }
    }
    val assetPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "asset.png"
                    val safeName = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                    require(safeName.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp")) { "Only PNG, JPG and WebP assets are supported." }
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Cannot read selected asset")
                    require(bytes.size <= 10 * 1024 * 1024) { "Asset exceeds 10 MiB." }
                    "assets/$safeName" to bytes
                }
            }.onSuccess { (path, bytes) ->
                packageAssets = packageAssets + (path to bytes)
                onMessage("Added $path (${bytes.size} bytes).")
            }.onFailure { onError(it.message ?: "Asset could not be added.") }
        }
    }
    val comparePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open comparison package")
                    val other = input.use { CommunityPackageArchiveReader.read(it) }
                    val left = org.json.JSONObject(packageJson)
                    val right = org.json.JSONObject(other.json)
                    val differences = mutableListOf<String>()
                    val leftManifest = left.optJSONObject("manifest") ?: org.json.JSONObject()
                    val rightManifest = right.optJSONObject("manifest") ?: org.json.JSONObject()
                    val manifestKeys = (leftManifest.keys().asSequence().toSet() + rightManifest.keys().asSequence().toSet()).sorted()
                    manifestKeys.forEach { key ->
                        if (leftManifest.opt(key)?.toString() != rightManifest.opt(key)?.toString()) {
                            differences += "manifest.$key: ${leftManifest.opt(key)} → ${rightManifest.opt(key)}"
                        }
                    }
                    val collections = listOf("organizations", "owners", "ownership_history", "teams", "players", "player_citizenships", "player_attributes", "heroes", "player_hero_proficiency", "staff", "staff_attributes", "team_staff", "roster_registrations", "sponsors", "competitions", "facilities", "news_items", "rivalries", "awards", "hall_of_fame_entries", "records")
                    collections.forEach { key ->
                        val a = left.optJSONArray(key) ?: org.json.JSONArray()
                        val b = right.optJSONArray(key) ?: org.json.JSONArray()
                        val aRows = (0 until a.length()).map { a.getJSONObject(it) }.associateBy { it.optString("id").ifBlank { it.optString("player_id") + "|" + it.optString("attribute_key") } }
                        val bRows = (0 until b.length()).map { b.getJSONObject(it) }.associateBy { it.optString("id").ifBlank { it.optString("player_id") + "|" + it.optString("attribute_key") } }
                        val added = (bRows.keys - aRows.keys).size
                        val removed = (aRows.keys - bRows.keys).size
                        val changed = (aRows.keys intersect bRows.keys).count { aRows[it].toString() != bRows[it].toString() }
                        if (added + removed + changed > 0) differences += "$key: +$added / -$removed / changed $changed"
                    }
                    if (differences.isEmpty()) "No manifest or record differences found." else differences.joinToString("\n")
                }
            }.onSuccess { comparisonText = it }
                .onFailure { onError(it.message ?: "Package comparison failed.") }
        }
    }
    val draftPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(packageJson.toByteArray(Charsets.UTF_8)) }
                        ?: error("Cannot save package draft")
                }
            }.onSuccess { onMessage("Package JSON draft saved.") }
                .onFailure { onError(it.message ?: "Draft save failed.") }
        }
    }
    fun buildEditedArchiveFor(json: String, assets: Map<String, ByteArray>): ByteArray {
        val packageBytes = json.toByteArray(Charsets.UTF_8)
        val packageManifest = org.json.JSONObject(json).getJSONObject("manifest")
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(packageBytes)
        assets.toSortedMap().forEach { (path, bytes) ->
            digest.update(0.toByte())
            digest.update(path.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
            digest.update(bytes)
        }
        val checksum = digest.digest().joinToString("") { "%02x".format(it) }
        val archiveManifest = org.json.JSONObject()
            .put("format", "MLBBM-PACKAGE-1")
            .put("package_id", packageManifest.getString("package_id"))
            .put("version", packageManifest.getString("version"))
            .put("checksum_sha256", checksum)
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(archiveManifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("package.json")); zip.write(packageBytes); zip.closeEntry()
            assets.toSortedMap().forEach { (path, bytes) -> zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry() }
        }
        val archiveBytes = buffer.toByteArray()
        CommunityPackageArchiveReader.read(ByteArrayInputStream(archiveBytes))
        return archiveBytes
    }
    fun buildEditedArchive(): ByteArray = buildEditedArchiveFor(packageJson, packageAssets)
    val editedExportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            val json = packageJson
            val assets = packageAssets
            busy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val bytes = buildEditedArchiveFor(json, assets)
                        store.validateCommunityPackage(ByteArrayInputStream(bytes), replaceExisting)
                        val output = context.contentResolver.openOutputStream(uri) ?: error("Cannot create edited package ZIP")
                        output.use { it.write(bytes) }
                    }
                }.onSuccess { onMessage("Edited community package ZIP exported with checksum manifest.") }
                    .onFailure { onError(it.message ?: "Edited package export failed.") }
                busy = false
            }
        }
    }
    fun validateEditedPackage() {
        if (packageJson.isBlank()) { onError("Open a package ZIP before validation."); return }
        busy = true
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    store.validateCommunityPackage(ByteArrayInputStream(buildEditedArchive()), replaceExisting)
                }
            }.onSuccess {
                lastResult = it
                onMessage("Validation passed for ${it.packageId} v${it.version}. No database changes were made.")
            }.onFailure { onError(it.message ?: "Package validation failed.") }
            busy = false
        }
    }
    fun importEditedPackage() {
        if (packageJson.isBlank()) { onError("Open a package ZIP before editing."); return }
        busy = true
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    store.importCommunityPackage(ByteArrayInputStream(buildEditedArchive()), replaceExisting)
                }
            }.onSuccess {
                lastResult = it
                onMessage("Validated and imported ${it.packageId} v${it.version}.")
                packageJson = ""
                packageAssets = emptyMap()
                replaceExisting = false
                refreshPackages()
            }.onFailure { onError(it.message ?: "Edited package validation/import failed.") }
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(4.dp)) {
        UiText("DATABASE EDITOR", color = Color(0xFFE34B4B), fontSize = 22.sp, fontWeight = FontWeight.Black)
        UiText("Community data packages • local database • protected competition configuration", color = Color(0xFF9A9EAA), fontSize = 11.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UiText("IMPORT COMMUNITY PACKAGE", color = Color.White, fontWeight = FontWeight.Bold)
                UiText("Open a community ZIP, edit its package JSON on Android, then validate and import. Assets and provenance are preserved.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                Button(enabled = !busy, onClick = { picker.launch(arrayOf("application/zip", "application/x-zip-compressed")) }) {
                    UiText(if (busy) "LOADING..." else "OPEN PACKAGE IN EDITOR")
                }
                if (packageJson.isNotBlank()) {
                    UiText("PACKAGE JSON • ${packageAssets.size} ASSETS", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = packageJson,
                        onValueChange = { packageJson = it },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 8,
                        maxLines = 16,
                        label = { UiText("Editable package.json") }
                    )
                    OutlinedButton(enabled = !busy, onClick = { draftPicker.launch("mlbb-community-package.json") }) {
                        UiText("SAVE JSON DRAFT")
                    }
                    OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        val packageId = runCatching { org.json.JSONObject(packageJson).getJSONObject("manifest").getString("package_id") }.getOrDefault("community-package")
                        editedExportPicker.launch("mlbb-package-$packageId.zip")
                    }) { UiText("EXPORT EDITED ZIP") }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { assetPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp")) }) { UiText("ADD IMAGE ASSET") }
                        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { comparePicker.launch(arrayOf("application/zip", "application/x-zip-compressed")) }) { UiText("COMPARE ZIP") }
                        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                            duplicateId = runCatching { org.json.JSONObject(packageJson).getJSONObject("manifest").getString("package_id") + ".copy" }.getOrDefault("community.copy")
                            duplicateDialog = true
                        }) { UiText("DUPLICATE") }
                    }
                    if (packageAssets.isNotEmpty()) {
                        UiText("ATTACHED IMAGE ASSETS", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold)
                        packageAssets.keys.sorted().forEach { path ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                UiText(path, color = Color(0xFF9A9EAA), fontSize = 11.sp)
                                OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                                    packageAssets = packageAssets - path
                                    onMessage("Removed $path from the package draft.")
                                }) { UiText("REMOVE ASSET") }
                            }
                        }
                    }
                    OutlinedButton(enabled = !busy, onClick = { validateEditedPackage() }) {
                        UiText("VALIDATE WITHOUT IMPORTING")
                    }
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(
                            checked = replaceExisting,
                            onCheckedChange = { replaceExisting = it },
                            enabled = !busy
                        )
                        UiText("REPLACE INSTALLED PACKAGE (only when no career references it)", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                    }
                    Button(enabled = !busy, onClick = { importEditedPackage() }) {
                        UiText(if (busy) "VALIDATING..." else if (replaceExisting) "VALIDATE & REPLACE INSTALLED PACKAGE" else "VALIDATE & IMPORT EDITED PACKAGE")
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UiText("INSTALLED PACKAGES", color = Color.White, fontWeight = FontWeight.Bold)
                if (packages.isEmpty()) UiText("No community packages installed.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                packages.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        UiText("${item.packageId} • v${item.version}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        UiText("${item.recordCount} records • ${item.author.ifBlank { "Unknown author" }} • ${if (item.isActive) "ACTIVE" else "INACTIVE"}", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!item.isActive) Button(enabled = !busy, onClick = {
                                busy = true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { store.activateCommunityPackage(item.packageId) } }
                                        .onSuccess { onMessage("Activated ${item.packageId}."); refreshPackages() }
                                        .onFailure { onError(it.message ?: "Package activation failed.") }
                                    busy = false
                                }
                            }) { UiText("ACTIVATE") }
                            androidx.compose.material3.OutlinedButton(enabled = !busy, onClick = {
                                exportPackageId = item.packageId
                                exportPicker.launch("mlbb-package-${item.packageId}.zip")
                            }) { UiText("EXPORT") }
                            androidx.compose.material3.OutlinedButton(enabled = !busy && !item.isActive && item.recordCount == 0, onClick = {
                                busy = true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { store.deleteCommunityPackage(item.packageId) } }
                                        .onSuccess { onMessage("Deleted unused package ${item.packageId}."); refreshPackages() }
                                        .onFailure { onError(it.message ?: "Package deletion failed.") }
                                    busy = false
                                }
                            }) { UiText("DELETE") }
                        }
                    }
                }
            }
        }
        lastResult?.let { result ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    UiText("LAST IMPORT", color = Color.White, fontWeight = FontWeight.Bold)
                    UiText("${result.packageId} • ${result.version}", color = Color(0xFFE34B4B), fontWeight = FontWeight.SemiBold)
                    result.importedCounts.forEach { (table, count) -> UiText("$table: $count", color = Color(0xFF9A9EAA), fontSize = 11.sp) }
                    UiText("SHA-256: ${result.checksumSha256}", color = Color(0xFF9A9EAA), fontSize = 9.sp)
                }
            }
        }
        UiText("Competition rules, qualification logic and official team-slot counts remain immutable to community packages.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
    }
    if (duplicateDialog) {
        AlertDialog(
            onDismissRequest = { duplicateDialog = false },
            title = { UiText("Duplicate community package") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UiText("Choose a new unique package ID. Existing author, source and license provenance will be preserved.")
                    OutlinedTextField(value = duplicateId, onValueChange = { duplicateId = it }, label = { UiText("New package ID") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    val duplicated = runCatching {
                        store.duplicateCommunityPackageJson(packageJson, duplicateId.trim())
                    }.getOrElse { onError(it.message ?: "Package JSON is invalid."); return@TextButton }
                    busy = true
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                store.validateCommunityPackage(ByteArrayInputStream(buildEditedArchiveFor(duplicated, packageAssets)))
                            }
                        }.onSuccess {
                            packageJson = duplicated
                            lastResult = it
                            onMessage("Duplicate package draft created. Export its ZIP to save it.")
                            duplicateDialog = false
                        }.onFailure { onError(it.message ?: "Duplicate package validation failed.") }
                        busy = false
                    }
                }) { UiText("DUPLICATE") }
            },
            dismissButton = { TextButton(onClick = { duplicateDialog = false }) { UiText("CANCEL") } }
        )
    }
    comparisonText?.let { result ->
        AlertDialog(
            onDismissRequest = { comparisonText = null },
            title = { UiText("Package comparison") },
            text = { UiText(result) },
            confirmButton = { TextButton(onClick = { comparisonText = null }) { UiText("CLOSE") } }
        )
    }
}
