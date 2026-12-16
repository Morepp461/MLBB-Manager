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
import androidx.compose.foundation.layout.weight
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

private data class Stage7ScreenData(
    val organizationId: String?,
    val summary: Stage7FinanceSummary?,
    val news: List<Stage7NewsItem>,
    val debts: List<Stage7DebtSummary>,
    val sponsors: List<Stage7SponsorSummary>,
    val ledger: List<Stage7LedgerItem>,
    val autosaveFrequency: String,
    val history: List<Stage7HistoryItem>,
    val awards: List<Stage7AwardItem>,
    val records: List<Stage7RecordItem>,
    val hallOfFame: List<Stage7HallOfFameItem>,
    val rivalries: List<Stage7RivalryItem>,
    val prizeSplit: Stage7PrizeSplitProfile?
)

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
    var debts by remember(careerId) { mutableStateOf(emptyList<Stage7DebtSummary>()) }
    var sponsors by remember(careerId) { mutableStateOf(emptyList<Stage7SponsorSummary>()) }
    var ledger by remember(careerId) { mutableStateOf(emptyList<Stage7LedgerItem>()) }
    var history by remember(careerId) { mutableStateOf(emptyList<Stage7HistoryItem>()) }
    var awards by remember(careerId) { mutableStateOf(emptyList<Stage7AwardItem>()) }
    var records by remember(careerId) { mutableStateOf(emptyList<Stage7RecordItem>()) }
    var hallOfFame by remember(careerId) { mutableStateOf(emptyList<Stage7HallOfFameItem>()) }
    var rivalries by remember(careerId) { mutableStateOf(emptyList<Stage7RivalryItem>()) }
    var prizeSplit by remember(careerId) { mutableStateOf<Stage7PrizeSplitProfile?>(null) }
    var playerPrizePercent by remember(careerId) { mutableStateOf("50") }
    var staffPrizePercent by remember(careerId) { mutableStateOf("10") }
    var showPrizeDialog by remember { mutableStateOf(false) }
    var showFinanceEntryDialog by remember { mutableStateOf(false) }
    var financeEntryType by remember { mutableStateOf("MERCHANDISE_SALES") }
    var financeEntryCategory by remember { mutableStateOf("MERCHANDISE") }
    var financeEntryAmount by remember { mutableStateOf("") }
    var financeEntryDirection by remember { mutableStateOf("INCOME") }
    var financeEntryDescription by remember { mutableStateOf("") }
    var prizeSource by remember { mutableStateOf("") }
    var prizeAmount by remember { mutableStateOf("") }
    var showLoanDialog by remember { mutableStateOf(false) }
    var showSponsorDialog by remember { mutableStateOf(false) }
    var loanLender by remember { mutableStateOf("") }
    var loanPrincipal by remember { mutableStateOf("") }
    var loanInterestBps by remember { mutableStateOf("1200") }
    var loanPayment by remember { mutableStateOf("") }
    var loanMaturityDays by remember { mutableStateOf("365") }
    var sponsorName by remember { mutableStateOf("") }
    var sponsorAnnualValue by remember { mutableStateOf("") }
    var sponsorBonus by remember { mutableStateOf("0") }
    var sponsorTargetType by remember { mutableStateOf("NONE") }
    var sponsorTargetValue by remember { mutableStateOf("0") }
    var sponsorPenalty by remember { mutableStateOf("0") }
    var sponsorDurationDays by remember { mutableStateOf("365") }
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
                    Stage7ScreenData(
                        organizationId = org,
                        summary = org?.let { store.financeSummary(careerId, it) },
                        news = store.latestNews(careerId),
                        debts = org?.let { store.debtSummaries(careerId, it) }.orEmpty(),
                        sponsors = org?.let { store.sponsorSummaries(careerId, it) }.orEmpty(),
                        ledger = org?.let { store.recentLedger(careerId, it) }.orEmpty(),
                        autosaveFrequency = store.autosaveFrequency(careerId),
                        history = store.recentHistory(careerId),
                        awards = store.seasonAwards(careerId),
                        records = store.careerRecords(careerId),
                        hallOfFame = store.hallOfFame(careerId),
                        rivalries = store.careerRivalries(careerId),
                        prizeSplit = org?.let { store.prizeSplitProfile(careerId, it) }
                    )
                }
            }.onSuccess { data ->
                organizationId = data.organizationId
                summary = data.summary
                news = data.news
                debts = data.debts
                sponsors = data.sponsors
                ledger = data.ledger
                autosaveFrequency = data.autosaveFrequency
                history = data.history
                awards = data.awards
                records = data.records
                hallOfFame = data.hallOfFame
                rivalries = data.rivalries
                prizeSplit = data.prizeSplit
                data.prizeSplit?.let { playerPrizePercent = it.playerPercent.toString(); staffPrizePercent = it.staffPercent.toString() }
            }.onFailure { onError(it.message ?: "World data could not be loaded.") }
        }
    }
    fun settleSponsor(deal: Stage7SponsorSummary, targetAchieved: Boolean) {
        val gameDate = runCatching { LocalDate.parse(tickDate) }.getOrNull()
        if (gameDate == null) { onError("Invalid game date."); return }
        val periodStart = maxOf(deal.startsAt, gameDate.withDayOfMonth(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        val periodEnd = minOf(deal.endsAt, gameDate.withDayOfMonth(gameDate.lengthOfMonth()).atTime(23, 59, 59).toInstant(java.time.ZoneOffset.UTC).toEpochMilli())
        if (periodStart > periodEnd) { onError("This sponsor has no settlement period in the selected game month."); return }
        busy = true
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { store.settleSponsorPeriod(careerId, deal.id, periodStart, periodEnd, targetAchieved) } }
                .onSuccess { onMessage("Sponsor settlement recorded.") ; refresh() }
                .onFailure { onError(it.message ?: "Sponsor settlement failed.") }
            busy = false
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
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("FINANCE OPERATIONS", color = Color.White, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy && organizationId != null, onClick = { showLoanDialog = true }) { Text("NEW LOAN") }
                    OutlinedButton(enabled = !busy && organizationId != null, onClick = { showSponsorDialog = true }) { Text("NEW SPONSOR") }
                }
                Text("TOURNAMENT PRIZE DISTRIBUTION • SEASON ${prizeSplit?.seasonNumber ?: 1}", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("Current season: ${prizeSplit?.lockedPlayerPercent?.let { "Players $it% / Staff ${prizeSplit?.lockedStaffPercent}% (locked)" } ?: "not locked yet"}. Profile changes apply to future season locks.", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(playerPrizePercent, { playerPrizePercent = it.filter(Char::isDigit).take(3) }, label = { Text("Players %") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(staffPrizePercent, { staffPrizePercent = it.filter(Char::isDigit).take(3) }, label = { Text("Staff %") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy && organizationId != null, onClick = {
                        val players = playerPrizePercent.toIntOrNull()
                        val staff = staffPrizePercent.toIntOrNull()
                        if (players == null || staff == null || players !in 0..100 || staff !in 0..100 || players + staff > 100) {
                            onError("Prize shares must be valid percentages totalling no more than 100%.")
                        } else {
                            busy = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { store.setPrizeSplitProfile(careerId, organizationId!!, players, staff) } }
                                    .onSuccess { onMessage("Prize split profile saved for future season locks."); refresh() }
                                    .onFailure { onError(it.message ?: "Prize split update failed.") }
                                busy = false
                            }
                        }
                    }) { Text("SAVE SPLIT") }
                    OutlinedButton(enabled = !busy && organizationId != null, onClick = {
                        busy = true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { store.lockSeasonPrizeSplit(careerId, organizationId!!) } }
                                .onSuccess { onMessage("Season prize split locked."); refresh() }
                                .onFailure { onError(it.message ?: "Season split lock failed.") }
                            busy = false
                        }
                    }) { Text("LOCK SEASON") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy && organizationId != null, onClick = { showPrizeDialog = true }) { Text("RECORD TOURNAMENT PRIZE") }
                    OutlinedButton(enabled = !busy && organizationId != null, onClick = { showFinanceEntryDialog = true }) { Text("POST FINANCE ENTRY") }
                }
                Text("Use finance entries for merchandise sales, facility or academy costs, and other verified transactions.", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                Text("LOANS", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                if (debts.isEmpty()) Text("No outstanding loans.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                debts.forEach { debt ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(debt.lender, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("Outstanding $${debt.outstandingUsd} + interest $${debt.interestUsd} • $${debt.paymentUsd}/period • ${debt.status}", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                        Button(enabled = !busy && debt.outstandingUsd + debt.interestUsd > 0, onClick = {
                            val amount = if (debt.paymentUsd > 0) minOf(debt.paymentUsd, debt.outstandingUsd + debt.interestUsd) else debt.outstandingUsd + debt.interestUsd
                            busy = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { store.payDebt(careerId, debt.id, amount) } }
                                    .onSuccess { onMessage("Loan payment posted: $${it} USD.") ; refresh() }
                                    .onFailure { onError(it.message ?: "Loan payment failed.") }
                                busy = false
                            }
                        }) { Text("PAY NEXT INSTALLMENT") }
                    }
                }
                Text("SPONSOR DEALS", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                if (sponsors.isEmpty()) Text("No sponsor deals registered.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                sponsors.forEach { deal ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(deal.sponsorName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("$${deal.annualValueUsd} USD/year • ${deal.targetType} ${deal.targetValue} • ${deal.status}", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                        if (deal.status == "COMPLETED") {
                            OutlinedButton(enabled = !busy, onClick = {
                                val start = runCatching { LocalDate.parse(tickDate).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
                                if (start == null) onError("Invalid game date.")
                                else {
                                    busy = true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) { store.renewSponsorDeal(careerId, deal.id, start, 365L) } }
                                            .onSuccess { onMessage("Sponsor contract renewed for another year."); refresh() }
                                            .onFailure { onError(it.message ?: "Sponsor renewal failed.") }
                                        busy = false
                                    }
                                }
                            }) { Text("RENEW 1 YEAR") }
                        }
                        if (deal.status == "ACTIVE") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(enabled = !busy, onClick = { settleSponsor(deal, true) }) { Text("TARGET MET") }
                                OutlinedButton(enabled = !busy, onClick = { settleSponsor(deal, false) }) { Text("TARGET MISSED") }
                                OutlinedButton(enabled = !busy, onClick = {
                                    busy = true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) { store.terminateSponsorDeal(careerId, deal.id, false) } }
                                            .onSuccess { onMessage("Sponsor deal terminated."); refresh() }
                                            .onFailure { onError(it.message ?: "Sponsor termination failed.") }
                                        busy = false
                                    }
                                }) { Text("END DEAL") }
                            }
                        }
                    }
                }
                Text("RECENT LEDGER", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                if (ledger.isEmpty()) Text("No ledger entries yet.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                ledger.forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${entry.direction} • ${entry.category} • ${entry.amountUsd} USD", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text(entry.description, color = Color(0xFF9A9EAA), fontSize = 10.sp)
                    }
                }
            }
        }
        if (showLoanDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showLoanDialog = false },
                title = { Text("Create organization loan") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(loanLender, { loanLender = it }, label = { Text("Lender") }, singleLine = true)
                        OutlinedTextField(loanPrincipal, { loanPrincipal = it }, label = { Text("Principal USD") }, singleLine = true)
                        OutlinedTextField(loanInterestBps, { loanInterestBps = it }, label = { Text("Annual interest (basis points)") }, singleLine = true)
                        OutlinedTextField(loanPayment, { loanPayment = it }, label = { Text("Payment per month USD") }, singleLine = true)
                        OutlinedTextField(loanMaturityDays, { loanMaturityDays = it }, label = { Text("Maturity days") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        val principal = loanPrincipal.toLongOrNull()
                        val interest = loanInterestBps.toIntOrNull()
                        val payment = loanPayment.toLongOrNull() ?: 0L
                        val days = loanMaturityDays.toLongOrNull()
                        val start = runCatching { LocalDate.parse(tickDate).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
                        if (organizationId == null || loanLender.isBlank() || principal == null || principal <= 0 || interest == null || payment < 0 || days == null || days !in 1L..36_500L || start == null) {
                            onError("Complete the loan fields with valid positive amounts.")
                        } else {
                            busy = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { store.createDebt(careerId, organizationId!!, loanLender, principal, interest, payment, start, start + days * 86_400_000L) } }
                                    .onSuccess { showLoanDialog = false; onMessage("Loan registered."); refresh() }
                                    .onFailure { onError(it.message ?: "Loan creation failed.") }
                                busy = false
                            }
                        }
                    }) { Text("CREATE LOAN") }
                },
                dismissButton = { OutlinedButton(onClick = { showLoanDialog = false }) { Text("CANCEL") } }
            )
        }
        if (showSponsorDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showSponsorDialog = false },
                title = { Text("Create sponsor deal") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(sponsorName, { sponsorName = it }, label = { Text("Sponsor name") }, singleLine = true)
                        OutlinedTextField(sponsorAnnualValue, { sponsorAnnualValue = it }, label = { Text("Annual value USD") }, singleLine = true)
                        OutlinedTextField(sponsorBonus, { sponsorBonus = it }, label = { Text("Signing bonus USD") }, singleLine = true)
                        OutlinedTextField(sponsorTargetType, { sponsorTargetType = it }, label = { Text("Target (NONE, TOP_FOUR, PLAYOFFS, CHAMPION)") }, singleLine = true)
                        OutlinedTextField(sponsorTargetValue, { sponsorTargetValue = it }, label = { Text("Target value") }, singleLine = true)
                        OutlinedTextField(sponsorPenalty, { sponsorPenalty = it }, label = { Text("Penalty USD") }, singleLine = true)
                        OutlinedTextField(sponsorDurationDays, { sponsorDurationDays = it }, label = { Text("Duration days") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        val annual = sponsorAnnualValue.toLongOrNull()
                        val bonus = sponsorBonus.toLongOrNull() ?: 0L
                        val target = sponsorTargetValue.toIntOrNull() ?: 0
                        val penalty = sponsorPenalty.toLongOrNull() ?: 0L
                        val days = sponsorDurationDays.toLongOrNull()
                        val start = runCatching { LocalDate.parse(tickDate).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
                        if (organizationId == null || sponsorName.isBlank() || annual == null || annual < 0 || bonus < 0 || target < 0 || penalty < 0 || days == null || days !in 1L..36_500L || start == null || sponsorTargetType.isBlank()) {
                            onError("Complete the sponsor fields with valid values.")
                        } else {
                            busy = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { store.addSponsorDeal(careerId, organizationId!!, sponsorName, annual, bonus, sponsorTargetType.uppercase(), target, start, start + days * 86_400_000L, penalty) } }
                                    .onSuccess { showSponsorDialog = false; onMessage("Sponsor deal registered."); refresh() }
                                    .onFailure { onError(it.message ?: "Sponsor creation failed.") }
                                busy = false
                            }
                        }
                    }) { Text("CREATE DEAL") }
                },
                dismissButton = { OutlinedButton(onClick = { showSponsorDialog = false }) { Text("CANCEL") } }
            )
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
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CAREER HISTORY & RECORDS", color = Color.White, fontWeight = FontWeight.Bold)
                Text("TIMELINE", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                if (history.isEmpty()) Text("No world history events recorded yet.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                history.forEach { item ->
                    Text("${item.title} • ${item.eventType} • ${item.entityType} ${item.entityId}", color = Color.White, fontSize = 11.sp)
                }
                Text("SEASON AWARDS", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                if (awards.isEmpty()) Text("No season awards recorded yet.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                awards.forEach { item ->
                    Text("${item.awardKey} • S${item.season} • ${item.recipientType} ${item.recipientId} • ${item.score}", color = Color.White, fontSize = 11.sp)
                }
                Text("WORLD RECORDS", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                if (records.isEmpty()) Text("No world records recorded yet.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                records.forEach { item ->
                    Text("${item.recordKey} • ${item.entityType} ${item.entityId} • ${item.value}", color = Color.White, fontSize = 11.sp)
                }
                Text("HALL OF FAME", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                if (hallOfFame.isEmpty()) Text("No Hall of Fame inductees yet.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                hallOfFame.forEach { item ->
                    Text("${item.entityType} ${item.entityId} • Score ${item.score} • ${item.rationale}", color = Color.White, fontSize = 11.sp)
                }
                Text("RIVALRIES", color = Color(0xFFE34B4B), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                if (rivalries.isEmpty()) Text("No rivalries recorded yet.", color = Color(0xFF9A9EAA), fontSize = 11.sp)
                rivalries.forEach { item ->
                    Text("${item.teamAId} vs ${item.teamBId} • Intensity ${item.intensity} • ${item.meetings} meetings / ${item.finals} finals • ${item.teamAWins}-${item.teamBWins}", color = Color.White, fontSize = 11.sp)
                }
            }
        }
        if (showFinanceEntryDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showFinanceEntryDialog = false },
                title = { Text("Post finance ledger entry") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(financeEntryType, { financeEntryType = it.uppercase() }, label = { Text("Transaction type") }, singleLine = true)
                        OutlinedTextField(financeEntryCategory, { financeEntryCategory = it.uppercase() }, label = { Text("Category") }, singleLine = true)
                        OutlinedTextField(financeEntryAmount, { financeEntryAmount = it.filter(Char::isDigit) }, label = { Text("Amount USD") }, singleLine = true)
                        OutlinedTextField(financeEntryDirection, { financeEntryDirection = it.uppercase() }, label = { Text("Direction (INCOME / EXPENSE)") }, singleLine = true)
                        OutlinedTextField(financeEntryDescription, { financeEntryDescription = it }, label = { Text("Description / reference") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        val amount = financeEntryAmount.toLongOrNull()
                        val direction = financeEntryDirection.trim()
                        if (organizationId == null || financeEntryType.isBlank() || financeEntryCategory.isBlank() ||
                            amount == null || amount <= 0 || direction !in setOf("INCOME", "EXPENSE") || financeEntryDescription.isBlank()) {
                            onError("Enter a valid type, category, positive amount, direction and description.")
                        } else {
                            busy = true
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        store.postFinanceTransaction(careerId, organizationId!!, financeEntryType.trim(),
                                            financeEntryCategory.trim(), amount, direction, financeEntryDescription.trim())
                                    }
                                }.onSuccess {
                                    showFinanceEntryDialog = false
                                    financeEntryAmount = ""; financeEntryDescription = ""
                                    onMessage("Finance ledger entry posted.")
                                    refresh()
                                }.onFailure { onError(it.message ?: "Finance entry failed.") }
                                busy = false
                            }
                        }
                    }) { Text("POST ENTRY") }
                },
                dismissButton = { OutlinedButton(onClick = { showFinanceEntryDialog = false }) { Text("CANCEL") } }
            )
        }
        if (showPrizeDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showPrizeDialog = false },
                title = { Text("Distribute tournament prize") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(prizeSource, { prizeSource = it }, label = { Text("Tournament / prize reference") }, singleLine = true)
                        OutlinedTextField(prizeAmount, { prizeAmount = it.filter(Char::isDigit) }, label = { Text("Prize amount USD") }, singleLine = true)
                        Text("The current season's locked split is used. The organization receives the prize first, then player and staff shares are posted as expenses.", color = Color(0xFF9A9EAA), fontSize = 10.sp)
                    }
                },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        val amount = prizeAmount.toLongOrNull()
                        if (organizationId == null || prizeSource.isBlank() || amount == null || amount <= 0) {
                            onError("Enter a tournament reference and a positive prize amount.")
                        } else {
                            busy = true
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        val gameDate = LocalDate.parse(tickDate).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                                        store.settleTournamentPrize(careerId, organizationId!!, prizeSplit?.seasonNumber ?: 1,
                                            "tournament:${prizeSource.trim()}:${System.currentTimeMillis()}", amount, gameDate)
                                    }
                                }.onSuccess {
                                    showPrizeDialog = false
                                    prizeSource = ""; prizeAmount = ""
                                    onMessage("Prize distributed: players ${it.playerPayoutUsd} USD, staff ${it.staffPayoutUsd} USD, organization retained ${it.retainedUsd} USD.")
                                    refresh()
                                }.onFailure { onError(it.message ?: "Prize distribution failed.") }
                                busy = false
                            }
                        }
                    }) { Text("DISTRIBUTE") }
                },
                dismissButton = { OutlinedButton(onClick = { showPrizeDialog = false }) { Text("CANCEL") } }
            )
        }
    }
}
