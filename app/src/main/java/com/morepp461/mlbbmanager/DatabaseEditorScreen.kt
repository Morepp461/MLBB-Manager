package com.morepp461.mlbbmanager

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("Cannot open selected package")
                        input.use { store.importCommunityPackage(it) }
                    }
                }.onSuccess {
                    lastResult = it
                    onMessage("Imported ${it.packageId} v${it.version} successfully.")
                }.onFailure { onError(it.message ?: "Package import failed.") }
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(4.dp)) {
        Text("DATABASE EDITOR", color = Color(0xFFE34B4B), fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text("Community data packages • local database • protected competition configuration", color = Color(0xFF9A9EAA), fontSize = 11.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("IMPORT COMMUNITY PACKAGE", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Choose a ZIP exported by the desktop editor. The package manifest, schema, license, provenance, IDs, roster constraints and protected competition fields are validated before the database transaction commits.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                Button(enabled = !busy, onClick = { picker.launch(arrayOf("application/zip", "application/x-zip-compressed")) }) {
                    Text(if (busy) "IMPORTING..." else "OPEN PACKAGE ZIP")
                }
            }
        }
        lastResult?.let { result ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("LAST IMPORT", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("${result.packageId} • ${result.version}", color = Color(0xFFE34B4B), fontWeight = FontWeight.SemiBold)
                    result.importedCounts.forEach { (table, count) -> Text("$table: $count", color = Color(0xFF9A9EAA), fontSize = 11.sp) }
                    Text("SHA-256: ${result.checksumSha256}", color = Color(0xFF9A9EAA), fontSize = 9.sp)
                }
            }
        }
        Text("Competition rules, qualification logic and official team-slot counts remain immutable to community packages.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
    }
}
