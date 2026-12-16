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
    var eligibleTeams by remember { mutableStateOf(emptyList<Stage5TeamOption>()) }
    var fixtures by remember { mutableStateOf(emptyList<Stage5Fixture>()) }
    var bracket by remember { mutableStateOf(emptyList<Stage5BracketNode>()) }
    var calendar by remember { mutableStateOf(emptyList<Stage5CalendarEvent>()) }
    var countries by remember { mutableStateOf(emptyList<Pair<String,String>>()) }
    var countryId by remember { mutableStateOf("ID") }
    var eligiblePlayers by remember { mutableStateOf(emptyList<Stage5NationalPlayer>()) }
    var callups by remember { mutableStateOf(emptyList<Stage5Callup>()) }
    var nationalEvents by remember { mutableStateOf(emptyList<Stage5NationalEvent>()) }
    var selectedEvent by remember { mutableStateOf<Stage5NationalEvent?>(null) }
    var eventMatches by remember { mutableStateOf(emptyList<Stage5NationalEventMatch>()) }
    var eventBracket by remember { mutableStateOf(emptyList<Stage5BracketNode>()) }
    var eventStandings by remember { mutableStateOf(emptyList<Stage5NationalStanding>()) }
    var nationalJobOffers by remember { mutableStateOf(emptyList<Stage5NationalJobOffer>()) }
    var nationalStaffCandidates by remember { mutableStateOf(emptyList<Stage5NationalStaff>()) }
    var nationalStaff by remember { mutableStateOf(emptyList<Stage5NationalStaff>()) }
    var nationalStaffRole by remember { mutableStateOf("HEAD_COACH") }
    var eventName by remember { mutableStateOf("") }
    var communityName by remember { mutableStateOf("") }
    var communityStart by remember { mutableStateOf("2027-01-01") }
    var communityEnd by remember { mutableStateOf("2027-01-07") }
    var communityTier by remember { mutableStateOf("COMMUNITY") }
    var communityLegs by remember { mutableStateOf(1) }
    var eventStart by remember { mutableStateOf("2027-01-01") }
    var eventEnd by remember { mutableStateOf("2027-01-07") }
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
                nationalEvents=withContext(Dispatchers.IO){store.nationalEvents()}
                nationalJobOffers=withContext(Dispatchers.IO){store.nationalTeamJobOffers(careerId)}
                nationalStaffCandidates=withContext(Dispatchers.IO){store.availableNationalStaff(countryId)}
                nationalStaff=withContext(Dispatchers.IO){store.nationalTeamStaff(countryId)}
                selectedEvent?.let { event ->
                    val eventState=withContext(Dispatchers.IO) {
                        Triple(store.nationalEventMatches(event.id),store.nationalEventBracket(event.id),store.nationalEventStandings(event.id))
                    }
                    eventMatches=eventState.first
                    eventBracket=eventState.second
                    eventStandings=eventState.third
                }
                if(selected==null) selected=seasons.firstOrNull()
                selected?.let { season ->
                    runCatching { withContext(Dispatchers.IO) {
                        Pair(Triple(store.standings(season.seasonId),store.fixtures(season.seasonId),store.bracket(season.seasonId)),if(season.tier in setOf("COMMUNITY","SEMI_PRO")) store.eligibleCommunityTeams(season.seasonId) else store.eligibleTeams(season.seasonId,careerId))
                    } }.onSuccess { state -> standings=state.first.first;fixtures=state.first.second;bracket=state.first.third;eligibleTeams=state.second }
                        .onFailure { onError(it.message ?: "Gagal memuat data kompetisi.") }
                }
                runCatching { withContext(Dispatchers.IO) {
                    Triple(store.eligibleNationalPlayers(countryId),store.nationalCallups(careerId,countryId),store.nationalTeamJobOffers(careerId))
                } }.onSuccess { state -> eligiblePlayers=state.first;callups=state.second;nationalJobOffers=state.third }
            }.onFailure { onError(it.message ?: "Gagal memuat database kompetisi.") }
        }
    }
    LaunchedEffect(store) { refreshAll() }
    LaunchedEffect(countryId) {
        runCatching { withContext(Dispatchers.IO) {
            Triple(store.eligibleNationalPlayers(countryId),store.nationalCallups(careerId,countryId),store.nationalTeamJobOffers(careerId))
        } }.onSuccess { eligiblePlayers=it.first;callups=it.second;nationalJobOffers=it.third }
            .onFailure { onError(it.message ?: "Gagal memuat eligibility tim nasional.") }
        runCatching { withContext(Dispatchers.IO){Pair(store.availableNationalStaff(countryId),store.nationalTeamStaff(countryId))} }
            .onSuccess { nationalStaffCandidates=it.first;nationalStaff=it.second }
            .onFailure { onError(it.message ?: "Gagal memuat staf tim nasional.") }
    }
    LaunchedEffect(selected?.seasonId) {
        selected?.let { season ->
            runCatching { withContext(Dispatchers.IO) {
                Pair(Triple(store.standings(season.seasonId),store.fixtures(season.seasonId),store.bracket(season.seasonId)),if(season.tier in setOf("COMMUNITY","SEMI_PRO")) store.eligibleCommunityTeams(season.seasonId) else store.eligibleTeams(season.seasonId,careerId))
            } }.onSuccess { standings=it.first.first;fixtures=it.first.second;bracket=it.first.third;eligibleTeams=it.second }
                .onFailure { onError(it.message ?: "Gagal memuat season.") }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("COMPETITIONS","CALENDAR","NATIONAL TEAM").forEach { item ->
                FilterChip(selected=section==item,onClick={section=item},label={UiText(item,fontSize=10.sp)},
                    colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Stage5Accent,selectedLabelColor=Stage5White))
            }
            Spacer(Modifier.weight(1f))
            if(busy) CircularProgressIndicator(color=Stage5Accent,modifier=Modifier.size(20.dp),strokeWidth=2.dp)
            TextButton(onClick={refreshAll()}) { UiText("REFRESH",color=Stage5White) }
        }

        when(section) {
            "COMPETITIONS" -> {
                Panel5 {
                    UiText("COMPETITION DATABASE",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    UiText("Season dan format dibaca dari snapshot lokal. Format yang belum diverifikasi tidak dapat menghasilkan jadwal.",color=Stage5Muted,fontSize=11.sp)
                    if(seasons.isEmpty()) UiText("Belum ada season kompetisi yang tersedia.",color=Stage5Muted,fontSize=12.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        seasons.forEach { season ->
                            FilterChip(selected=selected?.seasonId==season.seasonId,onClick={selected=season},label={UiText("${season.competitionName} • ${season.seasonLabel}",fontSize=10.sp)})
                        }
                    }
                    selected?.let { season ->
                        UiText(season.competitionName,color=Stage5White,fontSize=20.sp,fontWeight=FontWeight.Bold)
                        UiText("${season.seasonLabel} • ${season.tier} • ${season.formatKey} • ${if(season.verified) "FORMAT VERIFIED" else "FORMAT PENDING"}",color=if(season.verified) Color(0xFF80C99A) else Color(0xFFE7B96B),fontSize=10.sp)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=!busy && season.verified, onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.initializeSeason(season.seasonId)} }
                                        .onSuccess { onMessage("Jadwal dibuat: $it pertandingan.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Jadwal gagal dibuat.") }
                                    busy=false
                                }
                            },colors=ButtonDefaults.buttonColors(containerColor=Stage5Accent)){UiText("GENERATE SCHEDULE")}
                            if(season.formatKey.startsWith("SWISS")) OutlinedButton(enabled=!busy,onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.generateNextSwissRound(season.seasonId)} }
                                        .onSuccess { onMessage("Ronde Swiss berikutnya dibuat: $it pertandingan.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Ronde Swiss belum dapat dibuat.") }
                                    busy=false
                                }
                            }){UiText("NEXT SWISS ROUND")}
                            OutlinedButton(enabled=!busy && season.verified && season.tier !in setOf("COMMUNITY","SEMI_PRO"),onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.buildPlayoffBracket(season.seasonId)} }
                                        .onSuccess { onMessage("Bracket playoff dibuat: $it pertandingan.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Bracket belum dapat dibuat.") }
                                    busy=false
                                }
                            }){UiText("BUILD PLAYOFF")}
                        }
                    }
                }
                selected?.let { season ->
                Panel5 {
                    UiText("LEAGUE STANDINGS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(standings.isEmpty()) UiText("Belum ada klasemen. Generate jadwal dan catat hasil pertandingan untuk membangun standings.",color=Stage5Muted,fontSize=12.sp)
                    standings.forEach { row ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            UiText(row.rank.toString(),color=Stage5Accent,fontWeight=FontWeight.Bold,modifier=Modifier.width(22.dp))
                            UiText(row.teamName,color=Stage5White,modifier=Modifier.weight(1f),fontSize=12.sp)
                            UiText("${row.groupKey?.let{"Group $it • "} ?: ""}${row.played}  ${row.wins}-${row.draws}-${row.losses}  ${row.gameFor}:${row.gameAgainst}  Pts ${row.points}",color=Stage5Muted,fontSize=10.sp)
                        }
                    }
                }
                Panel5 {
                    UiText(if(season.tier in setOf("COMMUNITY","SEMI_PRO")) "LOCAL TEAM REGISTRATION" else "OFFICIAL SLOT REGISTRATION",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(eligibleTeams.isEmpty()) UiText(if(season.tier in setOf("COMMUNITY","SEMI_PRO")) "Tidak ada tim lokal yang memenuhi eligibility dan roster minimum." else "Tidak ada slot resmi yang dapat diisi oleh tim pada karier ini.",color=Stage5Muted,fontSize=11.sp)
                    eligibleTeams.forEach { team ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                UiText(team.name,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                UiText("${team.organization} • ${team.country} • ${team.rosterCount} active players",color=Stage5Muted,fontSize=10.sp)
                            }
                            Button(enabled=!busy,onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){
                                        if(season.tier in setOf("COMMUNITY","SEMI_PRO")) store.registerCommunityTeam(season.seasonId,team.id)
                                        else store.registerTeamForSeason(season.seasonId,team.id,careerId,team.slotId)
                                    } }
                                        .onSuccess { onMessage(if(season.tier in setOf("COMMUNITY","SEMI_PRO")) "Tim didaftarkan ke kompetisi komunitas." else "Tim berhasil didaftarkan ke slot resmi.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Registrasi tim ditolak oleh aturan kompetisi.") }
                                    busy=false
                                }
                            }){UiText("REGISTER")}
                        }
                    }
                }
                Panel5 {
                    UiText("FIXTURES & RESULTS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(fixtures.isEmpty()) UiText("Jadwal belum dibuat.",color=Stage5Muted,fontSize=12.sp)
                    fixtures.take(80).forEach { fixture ->
                        var homeScore by remember(fixture.id) { mutableStateOf("") }
                        var awayScore by remember(fixture.id) { mutableStateOf("") }
                        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            UiText("${fixture.homeTeam} vs ${fixture.awayTeam}",color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                            UiText("${fixture.roundLabel} • ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(fixture.scheduledAt))} • BO${fixture.bestOf} • ${fixture.status}",color=Stage5Muted,fontSize=10.sp)
                            if(fixture.homeGames!=null) UiText("Result: ${fixture.homeGames} - ${fixture.awayGames}",color=Stage5White,fontSize=11.sp)
                            else Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(homeScore,{homeScore=it.filter(Char::isDigit).take(1)},label={UiText("Home")},singleLine=true,modifier=Modifier.weight(1f))
                                OutlinedTextField(awayScore,{awayScore=it.filter(Char::isDigit).take(1)},label={UiText("Away")},singleLine=true,modifier=Modifier.weight(1f))
                                Button(enabled=!busy && homeScore.isNotBlank() && awayScore.isNotBlank(),onClick={
                                    busy=true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO){store.recordResult(fixture.id,homeScore.toInt(),awayScore.toInt())} }
                                            .onSuccess { onMessage("Hasil pertandingan tersimpan.");refreshAll() }
                                            .onFailure { onError(it.message ?: "Hasil tidak valid.") }
                                        busy=false
                                    }
                                }){UiText("SAVE")}
                            }
                            HorizontalDivider(color=Stage5Raised)
                        }
                    }
                    if(fixtures.size>80) UiText("Menampilkan 80 dari ${fixtures.size} fixture.",color=Stage5Muted,fontSize=10.sp)
                }
                Panel5 {
                    UiText("PLAYOFF BRACKET",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(bracket.isEmpty()) UiText("Bracket belum dibuat atau format playoff belum mendukung pembentukan bracket.",color=Stage5Muted,fontSize=12.sp)
                    bracket.forEach { node ->
                        UiText("${node.round} • ${node.homeTeam ?: "TBD"} vs ${node.awayTeam ?: "TBD"} • ${node.status}${node.winnerTeam?.let{" • Winner: $it"} ?: ""}",color=Stage5White,fontSize=11.sp)
                    }
                }
                }
                Panel5 {
                    UiText("COMMUNITY / SEMI-PRO COMPETITIONS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    UiText("Kompetisi pengembangan lokal. Hasilnya tidak membuka jalur kualifikasi regional dan tidak menggantikan slot profesional.",color=Stage5Muted,fontSize=11.sp)
                    OutlinedTextField(communityName,{communityName=it},label={UiText("Competition name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(communityStart,{communityStart=it},label={UiText("Start (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.weight(1f))
                        OutlinedTextField(communityEnd,{communityEnd=it},label={UiText("End (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.weight(1f))
                    }
                    UiText("Country: $countryId",color=Stage5Muted,fontSize=10.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        countries.forEach { (id,name) -> FilterChip(selected=countryId==id,onClick={countryId=id},label={UiText(name,fontSize=9.sp)}) }
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected=communityTier=="COMMUNITY",onClick={communityTier="COMMUNITY"},label={UiText("COMMUNITY")})
                        FilterChip(selected=communityTier=="SEMI_PRO",onClick={communityTier="SEMI_PRO"},label={UiText("SEMI-PRO")})
                        FilterChip(selected=communityLegs==1,onClick={communityLegs=1},label={UiText("1 LEG")})
                        FilterChip(selected=communityLegs==2,onClick={communityLegs=2},label={UiText("2 LEGS")})
                    }
                    Button(enabled=!busy && communityName.isNotBlank(),onClick={
                        busy=true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) {
                                val zone=java.time.ZoneId.of("Asia/Jakarta")
                                val start=java.time.LocalDate.parse(communityStart).atStartOfDay(zone).toInstant().toEpochMilli()
                                val end=java.time.LocalDate.parse(communityEnd).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1
                                store.createCommunityCompetition(communityName,countryId,start,end,communityLegs,3,communityTier)
                            } }.onSuccess { seasonId ->
                                onMessage("Kompetisi pengembangan dibuat.")
                                communityName=""
                                selected=withContext(Dispatchers.IO){store.seasons().firstOrNull{it.seasonId==seasonId}}
                                refreshAll()
                            }.onFailure { onError(it.message ?: "Kompetisi komunitas gagal dibuat.") }
                            busy=false
                        }
                    }){UiText("CREATE LOCAL COMPETITION")}
                    seasons.filter{it.tier in setOf("COMMUNITY","SEMI_PRO")}.forEach { local ->
                        TextButton(onClick={selected=local}) {
                            UiText("${local.competitionName} • ${local.seasonLabel}",color=Stage5White)
                        }
                    }
                }
            }
            "CALENDAR" -> Panel5 {
                UiText("GLOBAL COMPETITIVE CALENDAR",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                if(calendar.isEmpty()) UiText("Belum ada event terjadwal. Kalender akan terisi setelah jadwal season dibuat.",color=Stage5Muted,fontSize=12.sp)
                calendar.forEach { event ->
                    UiText(event.title,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    UiText("${event.eventType} • ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(event.startsAt))} • ${event.timezone} • ${event.status}",color=Stage5Muted,fontSize=10.sp)
                    HorizontalDivider(color=Stage5Raised)
                }
            }
            else -> {
                Panel5 {
                    UiText("NATIONAL TEAM SELECTION",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    UiText("Panggilan hanya dapat diberikan kepada pemain aktif yang memiliki kewarganegaraan utama atau catatan citizenship untuk negara yang dipilih.",color=Stage5Muted,fontSize=11.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        countries.forEach { (id,name) ->
                            FilterChip(selected=countryId==id,onClick={countryId=id},label={UiText(name,fontSize=10.sp)})
                        }
                    }
                    UiText("ELIGIBLE PLAYERS • ${eligiblePlayers.size}",color=Stage5White,fontWeight=FontWeight.Bold,fontSize=12.sp)
                    eligiblePlayers.forEach { player ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                UiText(player.name,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                UiText("${player.role} • ${player.club ?: "Free agent"} • ${player.age?.let{"Age $it"} ?: "Age unknown"}",color=Stage5Muted,fontSize=10.sp)
                            }
                            Button(enabled=!busy && callups.none{it.playerId==player.id && it.status!="RELEASED"},onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.callUp(careerId,countryId,player.id)} }
                                        .onSuccess { onMessage("Panggilan tim nasional dikirim ke ${player.name}.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Panggilan gagal.") }
                                    busy=false
                                }
                            }){UiText("CALL UP")}
                        }
                        HorizontalDivider(color=Stage5Raised)
                    }
                }
                Panel5 {
                    UiText("NATIONAL SQUAD • ${countries.firstOrNull{it.first==countryId}?.second ?: countryId}",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(callups.isEmpty()) UiText("Belum ada pemain yang dipanggil.",color=Stage5Muted,fontSize=12.sp)
                    callups.forEach { callup ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                UiText(callup.playerName,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                UiText("${callup.role} • ${callup.status}",color=Stage5Muted,fontSize=10.sp)
                            }
                            if(callup.status=="CALLED") {
                                TextButton(onClick={scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.decideCallup(careerId,callup.id,true)} }
                                        .onSuccess { onMessage("Panggilan diterima.");refreshAll() }.onFailure { onError(it.message ?: "Gagal memperbarui panggilan.") }
                                }}){UiText("ACCEPT")}
                                TextButton(onClick={scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.decideCallup(careerId,callup.id,false)} }
                                        .onSuccess { onMessage("Panggilan ditolak.");refreshAll() }.onFailure { onError(it.message ?: "Gagal memperbarui panggilan.") }
                                }}){UiText("DECLINE")}
                            }
                        }
                    }
                }

                Panel5 {
                    UiText("NATIONAL TEAM COACH OFFERS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    if(nationalJobOffers.isEmpty()) UiText("Belum ada tawaran melatih tim nasional.",color=Stage5Muted,fontSize=11.sp)
                    nationalJobOffers.filter{it.status=="PENDING"}.forEach { offer ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                UiText("${offer.countryName} National Team",color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                UiText("USD ${offer.salaryUsd} • ${offer.seasons} season(s) • Expires ${Date(offer.expiresAt)}",color=Stage5Muted,fontSize=10.sp)
                            }
                            Button(enabled=!busy,onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.acceptNationalTeamJob(careerId,offer.id)} }
                                        .onSuccess { onMessage("Tawaran pelatih tim nasional diterima.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Tawaran tidak dapat diterima.") }
                                    busy=false
                                }
                            }){UiText("ACCEPT")}
                        }
                    }
                }
                Panel5 {
                    UiText("NATIONAL TEAM STAFF",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    UiText("Staff nasional memiliki penugasan terpisah dari kontrak klub. Satu staf hanya dapat aktif pada satu tim nasional.",color=Stage5Muted,fontSize=10.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        listOf("HEAD_COACH","ASSISTANT_COACH","ANALYST","TEAM_MANAGER","PERFORMANCE_COACH").forEach { role ->
                            FilterChip(selected=nationalStaffRole==role,onClick={nationalStaffRole=role},label={UiText(role.replace('_',' '),fontSize=9.sp)})
                        }
                    }
                    if(nationalStaff.isEmpty()) UiText("Belum ada staf yang ditugaskan.",color=Stage5Muted,fontSize=11.sp)
                    nationalStaff.forEach { staff ->
                        UiText("${staff.role?.replace('_',' ')} • ${staff.name} • ${staff.specialization}",color=Stage5White,fontSize=10.sp)
                    }
                    UiText("AVAILABLE CANDIDATES",color=Stage5White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    if(nationalStaffCandidates.isEmpty()) UiText("Tidak ada kandidat staf yang tersedia.",color=Stage5Muted,fontSize=10.sp)
                    nationalStaffCandidates.take(20).forEach { staff ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                UiText(staff.name,color=Stage5White,fontSize=11.sp,fontWeight=FontWeight.SemiBold)
                                UiText(staff.specialization,color=Stage5Muted,fontSize=9.sp)
                            }
                            TextButton(enabled=!busy,onClick={
                                busy=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.assignNationalStaff(countryId,staff.id,nationalStaffRole)} }
                                        .onSuccess { onMessage("${staff.name} ditugaskan sebagai ${nationalStaffRole.replace('_',' ')}.");refreshAll() }
                                        .onFailure { onError(it.message ?: "Penugasan staf gagal.") }
                                    busy=false
                                }
                            }){UiText("ASSIGN")}
                        }
                    }
                }
                Panel5 {
                    UiText("NATIONAL COMPETITIONS",color=Stage5Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    OutlinedTextField(eventName,{eventName=it},label={UiText("Event name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(eventStart,{eventStart=it},label={UiText("Start (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.weight(1f))
                        OutlinedTextField(eventEnd,{eventEnd=it},label={UiText("End (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.weight(1f))
                    }
                    var eventScope by remember { mutableStateOf("REGIONAL") }
                    var eventFormat by remember { mutableStateOf("ROUND_ROBIN") }
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        listOf("REGIONAL","CONTINENTAL","GLOBAL","INVITATIONAL").forEach { value ->
                            FilterChip(selected=eventScope==value,onClick={eventScope=value},label={UiText(value,fontSize=9.sp)})
                        }
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        listOf("ROUND_ROBIN","GROUPS_KNOCKOUT","SINGLE_ELIMINATION","DOUBLE_ELIMINATION").forEach { value ->
                            FilterChip(selected=eventFormat==value,onClick={eventFormat=value},label={UiText(value.replace('_',' '),fontSize=9.sp)})
                        }
                    }
                    Button(enabled=!busy && eventName.isNotBlank(),onClick={
                        busy=true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) {
                                val zone=java.time.ZoneId.of("Asia/Jakarta")
                                val start=java.time.LocalDate.parse(eventStart).atStartOfDay(zone).toInstant().toEpochMilli()
                                val end=java.time.LocalDate.parse(eventEnd).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1
                                store.createNationalEvent(eventName,eventScope,eventFormat,3,start,end)
                            } }.onSuccess { onMessage("National event dibuat.");eventName="";refreshAll() }
                                .onFailure { onError(it.message ?: "National event gagal dibuat.") }
                            busy=false
                        }
                    }){UiText("CREATE EVENT")}
                    if(nationalEvents.isEmpty()) UiText("Belum ada kompetisi nasional.",color=Stage5Muted,fontSize=11.sp)
                    nationalEvents.forEach { event ->
                        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    UiText(event.name,color=Stage5White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                                    UiText("${event.scope} • ${event.format} • BO${event.bestOf}",color=Stage5Muted,fontSize=10.sp)
                                }
                                TextButton(onClick={
                                    selectedEvent=event
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) {
                                            Triple(store.nationalEventMatches(event.id),store.nationalEventBracket(event.id),store.nationalEventStandings(event.id))
                                        } }.onSuccess { eventMatches=it.first;eventBracket=it.second;eventStandings=it.third }
                                            .onFailure { onError(it.message ?: "Gagal memuat event.") }
                                    }
                                }){UiText(if(selectedEvent?.id==event.id)"SELECTED" else "OPEN")}
                            }
                            if(selectedEvent?.id==event.id) {
                                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(enabled=!busy,onClick={
                                        busy=true
                                        scope.launch {
                                            runCatching { withContext(Dispatchers.IO){store.registerNationalTeam(event.id,countryId)} }
                                                .onSuccess { onMessage("Tim nasional ditambahkan ke event.");refreshAll() }
                                                .onFailure { onError(it.message ?: "Tim nasional gagal didaftarkan.") }
                                            busy=false
                                        }
                                    }){UiText("ADD ${countryId}")}
                                    Button(enabled=!busy,onClick={
                                        busy=true
                                        scope.launch {
                                            runCatching { withContext(Dispatchers.IO){store.generateNationalEventSchedule(event.id)} }
                                                .onSuccess { onMessage("Jadwal nasional dibuat: $it match/node.");refreshAll() }
                                                .onFailure { onError(it.message ?: "Jadwal nasional gagal dibuat.") }
                                            busy=false
                                        }
                                    }){UiText("GENERATE")}
                                }
                                eventStandings.forEach { standing ->
                                    UiText("${standing.groupKey?.let{"Group $it • "} ?: ""}${standing.rank}. ${standing.countryName} • ${standing.played} GP • ${standing.wins}W-${standing.losses}L • ${standing.points} pts",color=Stage5Muted,fontSize=10.sp)
                                }
                                if(event.format=="GROUPS_KNOCKOUT" && eventBracket.isEmpty()) {
                                    Button(enabled=!busy && eventMatches.isNotEmpty() && eventMatches.all{it.status=="COMPLETED"},onClick={
                                        busy=true
                                        scope.launch {
                                            runCatching { withContext(Dispatchers.IO){store.buildNationalEventPlayoffs(event.id)} }
                                                .onSuccess { onMessage("National knockout bracket dibuat: $it pertandingan.");refreshAll() }
                                                .onFailure { onError(it.message ?: "Group stage belum memenuhi syarat playoff.") }
                                            busy=false
                                        }
                                    }) { UiText("BUILD NATIONAL PLAYOFFS") }
                                }
                                eventMatches.forEach { match ->
                                    var hs by remember(match.id){mutableStateOf("")}
                                    var ascore by remember(match.id){mutableStateOf("")}
                                    UiText("${match.home} vs ${match.away} • ${match.status}",color=Stage5White,fontSize=11.sp)
                                    if(match.status=="SCHEDULED") Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                                        OutlinedTextField(hs,{hs=it.filter(Char::isDigit).take(1)},label={UiText("Home")},modifier=Modifier.weight(1f),singleLine=true)
                                        OutlinedTextField(ascore,{ascore=it.filter(Char::isDigit).take(1)},label={UiText("Away")},modifier=Modifier.weight(1f),singleLine=true)
                                        Button(enabled=hs.isNotBlank()&&ascore.isNotBlank()&&!busy,onClick={
                                            scope.launch {
                                                runCatching { withContext(Dispatchers.IO){store.recordNationalEventResult(match.id,hs.toInt(),ascore.toInt())} }
                                                    .onSuccess { onMessage("Hasil event nasional disimpan.");refreshAll() }.onFailure { onError(it.message ?: "Skor tidak valid.") }
                                            }
                                        }){UiText("SAVE")}
                                    } else UiText("Result: ${match.homeGames}-${match.awayGames}",color=Stage5Muted,fontSize=10.sp)
                                }
                                eventBracket.forEach { node ->
                                    UiText("${node.round}: ${node.homeTeam ?: "TBD"} vs ${node.awayTeam ?: "TBD"} • ${node.status}",color=Stage5White,fontSize=11.sp)
                                    if(node.status=="READY") {
                                        var hs by remember(node.id){mutableStateOf("")}
                                        var ascore by remember(node.id){mutableStateOf("")}
                                        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                                            OutlinedTextField(hs,{hs=it.filter(Char::isDigit).take(1)},label={UiText("Home")},modifier=Modifier.weight(1f),singleLine=true)
                                            OutlinedTextField(ascore,{ascore=it.filter(Char::isDigit).take(1)},label={UiText("Away")},modifier=Modifier.weight(1f),singleLine=true)
                                            Button(enabled=hs.isNotBlank()&&ascore.isNotBlank(),onClick={
                                                scope.launch {
                                                    runCatching { withContext(Dispatchers.IO){store.recordNationalBracketResult(node.id,hs.toInt(),ascore.toInt())} }
                                                        .onSuccess { onMessage("Hasil bracket nasional disimpan.");refreshAll() }.onFailure { onError(it.message ?: "Skor bracket tidak valid.") }
                                                }
                                            }){UiText("SAVE")}
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color=Stage5Raised)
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
