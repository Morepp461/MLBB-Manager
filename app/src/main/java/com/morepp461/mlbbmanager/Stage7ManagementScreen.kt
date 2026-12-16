package com.morepp461.mlbbmanager

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun Stage7ManagementScreen(
    careerId: Long,
    store: Stage7SystemsStore,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var saveBusy by remember { mutableStateOf(false) }
    var autosaveFrequency by remember(careerId) { mutableStateOf("DAILY") }
    var organizationId by remember(careerId) { mutableStateOf<String?>(null) }
    var summary by remember(careerId) { mutableStateOf<Stage7FinanceSummary?>(null) }
    var news by remember(careerId) { mutableStateOf(emptyList<Stage7NewsItem>()) }
    var busy by remember { mutableStateOf(false) }
    var tickDate by remember { mutableStateOf(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)) }

    val exportSavePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            saveBusy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri) ?: error("Cannot create save archive")
                        output.use { store.exportSaveArchive(careerId, it) }
                    }
                }.onSuccess { onMessage("Career save exported with SHA-256 verification.") }
                    .onFailure { onError(it.message ?: "Save export failed.") }
                saveBusy = false
            }
        }
    }
    val restoreSavePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            saveBusy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open save archive")
                        input.use { store.restoreSaveArchive(it) }
                    }
                }.onSuccess {
                    onMessage("Save restored and verified: ${it.saveId}.")
                }.onFailure { onError(it.message ?: "Save restore failed.") }
                saveBusy = false
            }
        }
    }

    fun refresh() {
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val org = store.careerOrganizationId(careerId)
                    val dashboard = Triple(org, org?.let { store.financeSummary(careerId, it) }, store.latestNews(careerId))
                    dashboard to store.autosaveFrequency(careerId)
                }
            }.onSuccess {
                organizationId = it.first.first
                summary = it.first.second
                news = it.first.third
                autosaveFrequency = it.second
            }.onFailure { onError(it.message ?: "World data could not be loaded.") }
        }
    }
    LaunchedEffect(careerId) {
        tickDate = withContext(Dispatchers.IO) { store.currentGameDate(careerId) }
        refresh()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("LIVING WORLD", color = Color(0xFFE34B4B), fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text("AI organizations, finance ledger and career news", color = Color(0xFF9A9EAA), fontSize = 11.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("WORLD SIMULATION", color = Color.White, fontWeight = FontWeight.Bold)
                Text("A seeded calendar tick processes active organizations and records financial activity, news and history.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                OutlinedTextField(value = tickDate, onValueChange = { tickDate = it }, label = { Text("World date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = {
                        val validDate = runCatching { LocalDate.parse(tickDate) }.getOrNull()
                        if (validDate == null) onError("Enter a valid date in YYYY-MM-DD format.")
                        else {
                            busy = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { store.advanceWorldTick(careerId, validDate.toString(), validDate.toString().hashCode().toLong() xor careerId) } }
                                    .onSuccess {
                                        tickDate = validDate.plusDays(1).toString()
                                        runCatching { withContext(Dispatchers.IO) { store.createSaveSnapshot(careerId) } }
                                        onMessage("World day advanced: ${it.processedOrganizations} organizations processed.")
                                        refresh()
                                    }
                                    .onFailure { onError(it.message ?: "World day failed.") }
                                busy = false
                            }
                        }
                    }) { Text("ADVANCE WORLD DAY") }
                    Button(enabled = !busy, onClick = {
                        val seed = System.currentTimeMillis() xor careerId
                        busy = true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { store.generateRegeneratedPlayers(careerId, 10, seed) } }
                                .onSuccess {
                                    runCatching { withContext(Dispatchers.IO) { store.createSaveSnapshot(careerId) } }
                                    onMessage("Season ${it.seasonNumber} youth intake: ${it.total} players, ${it.local} local, ${it.professionalCountry} professional-country, ${it.noProfessionalLeague} no-professional-league.")
                                    refresh()
                                }
                                .onFailure { onError(it.message ?: "Youth intake generation failed.") }
                            busy = false
                        }
                    }) { Text("GENERATE YOUTH INTAKE") }
                    Button(enabled = !busy, onClick = {
                        busy = true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { store.evaluateSeasonHistory(careerId) } }
                                .onSuccess { onMessage("Season history evaluated. New awards: $it.") ; refresh() }
                                .onFailure { onError(it.message ?: "Season history evaluation failed.") }
                            busy = false
                        }
                    }) { Text("EVALUATE SEASON") }
                    OutlinedButton(enabled = !busy, onClick = {
                        busy = true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { store.completeCareerSeason(careerId) } }
                                .onSuccess { onMessage("Career season updated: $it. Season 60 is the final playable season.") ; refresh() }
                                .onFailure { onError(it.message ?: "Season transition failed.") }
                            busy = false
                        }
                    }) { Text("END / ADVANCE SEASON") }
                    OutlinedButton(enabled = !busy, onClick = { refresh() }) { Text("REFRESH") }
                }
                if (busy) CircularProgressIndicator(color = Color(0xFFE34B4B))
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CAREER SAVE", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Atomic local snapshots, SHA-256 checksums and single-career ZIP export/restore. Restores must target the original save slot.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AUTOSAVE: ${autosaveFrequency}", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                    OutlinedButton(enabled = !saveBusy, onClick = {
                        val options = listOf("DAILY", "WEEKLY", "FORTNIGHTLY", "OFF")
                        val next = options[(options.indexOf(autosaveFrequency).coerceAtLeast(0) + 1) % options.size]
                        saveBusy = true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { store.setAutosaveFrequency(careerId, next) } }
                                .onSuccess { autosaveFrequency = next; onMessage("Autosave frequency set to $next.") }
                                .onFailure { onError(it.message ?: "Autosave setting failed.") }
                            saveBusy = false
                        }
                    }) { Text("CHANGE") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !saveBusy, onClick = {
                        saveBusy = true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { store.createSaveSnapshot(careerId) } }
                                .onSuccess { onMessage("Snapshot saved. SHA-256: ${it.checksumSha256}") }
                                .onFailure { onError(it.message ?: "Snapshot failed.") }
                            saveBusy = false
                        }
                    }) { Text("SAVE NOW") }
                    Button(enabled = !saveBusy, onClick = { exportSavePicker.launch("mlbb-career-${careerId}.zip") }) { Text("EXPORT ZIP") }
                    OutlinedButton(enabled = !saveBusy, onClick = { restoreSavePicker.launch(arrayOf("application/zip", "application/x-zip-compressed")) }) { Text("RESTORE ZIP") }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ORGANIZATION FINANCE", color = Color.White, fontWeight = FontWeight.Bold)
                if (organizationId == null) {
                    Text("No active organization is assigned to this GM career.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                } else {
                    Text("Organization ID: $organizationId", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                    Text("Net ledger: ${summary?.balanceUsd ?: 0L} USD", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Income: ${summary?.incomeUsd ?: 0L} USD   •   Expenses: ${summary?.expenseUsd ?: 0L} USD", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                    Text("Outstanding debt: ${summary?.debtUsd ?: 0L} USD   •   Status: ${summary?.status ?: "UNKNOWN"}", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("WORLD NEWS", color = Color.White, fontWeight = FontWeight.Bold)
                if (news.isEmpty()) Text("No world news recorded for this career yet.", color = Color(0xFF9A9EAA), fontSize = 12.sp)
                news.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.headline, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(item.body, color = Color(0xFF9A9EAA), fontSize = 11.sp)
                        Text(item.category, color = Color(0xFFE34B4B), fontSize = 9.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
