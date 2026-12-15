package com.morepp461.mlbbmanager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private val Stage5Panel=Color(0xFF1A1C24)
private val Stage5Raised=Color(0xFF252833)
private val Stage5Accent=Color(0xFFE34B4B)
private val Stage5White=Color(0xFFF4F5F7)
private val Stage5Muted=Color(0xFF9A9EAA)

@Composable
fun CompetitionHubScreen(careerId:Long,store:CompetitionManagementStore,onMessage:(String)->Unit,onError:(String)->Unit) {
    val scope= rememberCoroutineScope()
    var seasons by remember { mutableStateOf(emptyList<Stage5Season>()) }
    var selected by remember { mutableStateOf<Stage5Season?>(null) }
    var standings by remember { mutableStateOf(emptyList<Stage5Standing>()) }
    var fixtures by remember { mutableStateOf(emptyList<Stage5Fixture>()) }
    var bracket by remember { mutableStateOf(emptyList<Stage5BracketNode>()) }
    var calendar by remember { mutableStateOf(emptyList<Stage5CalendarEvent>()) }
    var countries by remember { mutableStateOf(emptyList<Pair<String,String>>()) }
    var countryId by remember { mutableStateOf("ID") }
    var eligiblePlayers by remember { mutableStateOf(emptyList<Stage5NationalPlayer>()) }
    var callups by remember { mutableStateOf(emptyList<Stage5Callup>()) }
    var busy by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf("COMPETITIONS") }

    fun refreshAll() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                Triple(store.seasons(),store.calendar(),store.countries())
            } }.onSuccess { data ->
                seasons=data.first
                calendar=data.second
                countries=data.third
                if(selected==null) selected=seasons.firstOrNull()
                selected?.let { season ->
                    runCatching { withContext(Dispatchers.IO) {
                        Triple(store.standings(season.seasonId),store.fixtures(season.seasonId),store.bracket(season.seasonId))
                    } }.onSuccess { state -> standings=state.first;fixtures=state.second;bracket=state.third }
                        .onFailure { onError(it.message ?: "Gagal memuat data kompetisi.") }
                }
                runCatching { withContext(Dispatchers.IO) {
                    store.eligibleNationalPlayers(countryId) to store.nationalCallups(careerId,countryId)
                } }.onSuccess { state -> eligiblePlayers=state.first;callups=state.second }
            }.onFailure { onError(it.message ?: "Gagal memuat database kompetisi.") }
        }
    }
    LaunchedEffect(store) { refreshAll() }
    LaunchedEffect(countryId) {
        runCatching { withContext(Dispatchers.IO) {
            store.eligibleNationalPlayers(countryId) to store.nationalCallups(careerId,countryId)
        } }.onSuccess { eligiblePlayers=it.first;callups=it.second }
            .onFailure { onError(it.message ?: "Gagal memuat eligibility tim nasional.") }
    }
    LaunchedEffect(selected?.seasonId) {
        selected?.let { season ->
            runCatching { withContext(Dispatchers.IO) {
                Triple(store.standings(season.seasonId),store.fixtures(season.seasonId),store.bracket(season.seasonId))
            } }.onSuccess { standings=it.first;fixtures=it.second;bracket=it.third }
                .onFailure { onError(it.message ?: "Gagal memuat season.") }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("COMPETITIONS","CALENDAR","NATIONAL TEAM").forEach { item ->
                FilterChip(selected=section==item,onClick={section=item},label={Text(item,fontSize=10.sp)},
                    colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Stage5Accent,selectedLabelColor=Stage5White))
            }
            Spacer(Modifier.weight(1f))
            if(busy) CircularProgressIndicator(color=Stage5Accent,modifier=Modifier.size(20.dp),strokeWidth=2.dp)
            TextButton(onClick={refreshAll()}) { Text("REFRESH",color=Stage5White) }
        }

        when(section) {
            "COMPETITIONS" -> {
                Panel5 {
                    Text("COMPETITION DATABASE",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    Text("Season dan format dibaca dari snapshot lokal. Format yang belum diverifikasi tidak dapat menghasilkan jadwal.",color=Stage5Muted,fontSize=11.sp)
                    if(seasons.isEmpty()) Text("Belum ada season kompetisi yang tersedia.",color=Stage5Muted,fontSize=12.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        seasons.forEach { season ->
                            FilterChip(selected=selected?.seasonId==season.seasonId,onClick={selected=season},label={Text("${season.competitionName} • ${season.seasonLabel}",fontSize=10.sp)})
                        }
                    }
                    selected?.let { season ->
                        Text(season.competitionName,color=Stage5White,fontSize=20.sp,fontWeight=FontWeight.Bold)
                        Text("${season.seasonLabel} • ${season.tier} • ${season.formatKey} • ${if(season.verified) "FORMAT VERIFIED" else "FORMAT PENDING"}",color=if(season.verified) Color(0xFF80C99A) else Color(0xFFE7B96B),fontSize=10.sp)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=!busy && season.verified, onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.initializeSeason(season.seasonId)} }
                                        .onSuccess { onMessage("Jadwal dibuat: $it pertandingan.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Jadwal gagal dibuat.") }
                                    busy=false
                                }
                            },colors=ButtonDefaults.buttonColors(containerColor=Stage5Accent)){Text("GENERATE SCHEDULE")}
                            if(season.formatKey.startsWith("SWISS")) OutlinedButton(enabled=!busy,onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.generateNextSwissRound(season.seasonId)} }
                                        .onSuccess { onMessage("Ronde Swiss berikutnya dibuat: $it pertandingan.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Ronde Swiss belum dapat dibuat.") }
                                    busy=false
                                }
                            }){Text("NEXT SWISS ROUND")}
                            OutlinedButton(enabled=!busy && season.verified,onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.buildPlayoffBracket(season.seasonId)} }
                                        .onSuccess { onMessage("Bracket playoff dibuat: $it pertandingan.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Bracket belum dapat dibuat.") }
                                    busy=false
                                }
                            }){Text("BUILD PLAYOFF")}
                        }
                    }
                }
                Panel5 {
                    Text("LEAGUE STANDINGS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(standings.isEmpty()) Text("Belum ada klasemen. Generate jadwal dan catat hasil pertandingan untuk membangun standings.",color=Stage5Muted,fontSize=12.sp)
                    standings.forEach { row ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(row.rank.toString(),color=Stage5Accent,fontWeight=FontWeight.Bold,modifier=Modifier.width(22.dp))
                            Text(row.teamName,color=Stage5White,modifier=Modifier.weight(1f),fontSize=12.sp)
                            Text("${row.played}  ${row.wins}-${row.draws}-${row.losses}  ${row.gameFor}:${row.gameAgainst}  Pts ${row.points}",color=Stage5Muted,fontSize=10.sp)
                        }
                    }
                }
                Panel5 {
                    Text("FIXTURES & RESULTS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(fixtures.isEmpty()) Text("Jadwal belum dibuat.",color=Stage5Muted,fontSize=12.sp)
                    fixtures.take(80).forEach { fixture ->
                        var homeScore by remember(fixture.id) { mutableStateOf("") }
                        var awayScore by remember(fixture.id) { mutableStateOf("") }
                        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text("${fixture.homeTeam} vs ${fixture.awayTeam}",color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                            Text("${fixture.roundLabel} • ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(fixture.scheduledAt))} • BO${fixture.bestOf} • ${fixture.status}",color=Stage5Muted,fontSize=10.sp)
                            if(fixture.homeGames!=null) Text("Result: ${fixture.homeGames} - ${fixture.awayGames}",color=Stage5White,fontSize=11.sp)
                            else Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(homeScore,{homeScore=it.filter(Char::isDigit).take(1)},label={Text("Home")},singleLine=true,modifier=Modifier.weight(1f))
                                OutlinedTextField(awayScore,{awayScore=it.filter(Char::isDigit).take(1)},label={Text("Away")},singleLine=true,modifier=Modifier.weight(1f))
                                Button(enabled=!busy && homeScore.isNotBlank() && awayScore.isNotBlank(),onClick={
                                    busy=true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO){store.recordResult(fixture.id,homeScore.toInt(),awayScore.toInt())} }
                                            .onSuccess { onMessage("Hasil pertandingan tersimpan.");refreshAll() }
                                            .onFailure { onError(it.message ?: "Hasil tidak valid.") }
                                        busy=false
                                    }
                                }){Text("SAVE")}
                            }
                            HorizontalDivider(color=Stage5Raised)
                        }
                    }
                    if(fixtures.size>80) Text("Menampilkan 80 dari ${fixtures.size} fixture.",color=Stage5Muted,fontSize=10.sp)
                }
                Panel5 {
                    Text("PLAYOFF BRACKET",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(bracket.isEmpty()) Text("Bracket belum dibuat atau format playoff belum mendukung pembentukan bracket.",color=Stage5Muted,fontSize=12.sp)
                    bracket.forEach { node ->
                        Text("${node.round} • ${node.homeTeam ?: "TBD"} vs ${node.awayTeam ?: "TBD"} • ${node.status}${node.winnerTeam?.let{" • Winner: $it"} ?: ""}",color=Stage5White,fontSize=11.sp)
                    }
                }
            }
            "CALENDAR" -> Panel5 {
                Text("GLOBAL COMPETITIVE CALENDAR",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                if(calendar.isEmpty()) Text("Belum ada event terjadwal. Kalender akan terisi setelah jadwal season dibuat.",color=Stage5Muted,fontSize=12.sp)
                calendar.forEach { event ->
                    Text(event.title,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    Text("${event.eventType} • ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(event.startsAt))} • ${event.timezone} • ${event.status}",color=Stage5Muted,fontSize=10.sp)
                    HorizontalDivider(color=Stage5Raised)
                }
            }
            else -> {
                Panel5 {
                    Text("NATIONAL TEAM SELECTION",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    Text("Panggilan hanya dapat diberikan kepada pemain aktif yang memiliki kewarganegaraan utama atau catatan citizenship untuk negara yang dipilih.",color=Stage5Muted,fontSize=11.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        countries.forEach { (id,name) ->
                            FilterChip(selected=countryId==id,onClick={countryId=id},label={Text(name,fontSize=10.sp)})
                        }
                    }
                    Text("ELIGIBLE PLAYERS • ${eligiblePlayers.size}",color=Stage5White,fontWeight=FontWeight.Bold,fontSize=12.sp)
                    eligiblePlayers.forEach { player ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(player.name,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                Text("${player.role} • ${player.club ?: "Free agent"} • ${player.age?.let{"Age $it"} ?: "Age unknown"}",color=Stage5Muted,fontSize=10.sp)
                            }
                            Button(enabled=!busy && callups.none{it.playerId==player.id && it.status!="RELEASED"},onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.callUp(careerId,countryId,player.id)} }
                                        .onSuccess { onMessage("Panggilan tim nasional dikirim ke ${player.name}.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Panggilan gagal.") }
                                    busy=false
                                }
                            }){Text("CALL UP")}
                        }
                        HorizontalDivider(color=Stage5Raised)
                    }
                }
                Panel5 {
                    Text("NATIONAL SQUAD • ${countries.firstOrNull{it.first==countryId}?.second ?: countryId}",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(callups.isEmpty()) Text("Belum ada pemain yang dipanggil.",color=Stage5Muted,fontSize=12.sp)
                    callups.forEach { callup ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(callup.playerName,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                Text("${callup.role} • ${callup.status}",color=Stage5Muted,fontSize=10.sp)
                            }
                            if(callup.status=="CALLED") {
                                TextButton(onClick={scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.decideCallup(careerId,callup.id,true)} }
                                        .onSuccess { onMessage("Panggilan diterima.");refreshAll() }.onFailure { onError(it.message ?: "Gagal memperbarui panggilan.") }
                                }}){Text("ACCEPT")}
                                TextButton(onClick={scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.decideCallup(careerId,callup.id,false)} }
                                        .onSuccess { onMessage("Panggilan ditolak.");refreshAll() }.onFailure { onError(it.message ?: "Gagal memperbarui panggilan.") }
                                }}){Text("DECLINE")}
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Panel5(content:@Composable ColumnScope.()->Unit) {
    Card(colors=CardDefaults.cardColors(containerColor=Stage5Panel),shape=RoundedCornerShape(13.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
