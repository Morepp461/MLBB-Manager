package com.morepp461.mlbbmanager

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val MatchBg=Color(0xFF171922)
private val MatchPanel=Color(0xFF222631)
private val MatchMuted=Color(0xFF9CA3B1)
private val MatchRed=Color(0xFFE34B4B)
private val MatchGold=Color(0xFFE2B45B)

private data class MatchCenterRefreshData(val fixtures:List<MatchFixtureOption>,val userTeam:String?,val brackets:List<MatchBracketOption>,val nationalMatches:List<MatchNationalOption>,val nationalBrackets:List<MatchNationalBracketOption>,val players:List<MatchPlayerOption>,val heroes:List<MatchHeroOption>)

@Composable
fun MatchCenterScreen(
    careerId:Long,
    store:MatchEngineStore,
    onMessage:(String)->Unit,
    onError:(String)->Unit
) {
    val scope= rememberCoroutineScope()
    var fixtures by remember { mutableStateOf(emptyList<MatchFixtureOption>()) }
    var bracketMatches by remember { mutableStateOf(emptyList<MatchBracketOption>()) }
    var nationalMatches by remember { mutableStateOf(emptyList<MatchNationalOption>()) }
    var nationalBracketMatches by remember { mutableStateOf(emptyList<MatchNationalBracketOption>()) }
    var rosterPlayers by remember { mutableStateOf(emptyList<MatchPlayerOption>()) }
    var heroOptions by remember { mutableStateOf(emptyList<MatchHeroOption>()) }
    var selectedPlayerId by remember { mutableStateOf("") }
    var selectedHeroId by remember { mutableStateOf("") }
    var heroMastery by remember { mutableFloatStateOf(25f) }
    var playerMenu by remember { mutableStateOf(false) }
    var heroMenu by remember { mutableStateOf(false) }
    var userTeam by remember { mutableStateOf<String?>(null) }
    var philosophy by remember { mutableStateOf("OBJECTIVE_CONTROL") }
    var speedMode by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<MatchSimulationSummary?>(null) }
    var visibleEvents by remember { mutableStateOf(emptyList<MatchTimelineItem>()) }

    fun refresh() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                val team=store.userTeam(careerId)
                MatchCenterRefreshData(store.fixtures(),team,store.bracketMatches(),store.nationalMatches(),
                    store.nationalBracketMatches(),if(team!=null)store.userTeamPlayers(team) else emptyList(),store.heroOptions())
            } }.onSuccess {
                fixtures=it.fixtures
                userTeam=it.userTeam
                bracketMatches=it.brackets
                nationalMatches=it.nationalMatches
                nationalBracketMatches=it.nationalBrackets
                rosterPlayers=it.players
                heroOptions=it.heroes
                if(userTeam!=null) philosophy=withContext(Dispatchers.IO){store.teamPhilosophy(userTeam!!)}
                if(selectedPlayerId.isBlank()) selectedPlayerId=rosterPlayers.firstOrNull()?.id.orEmpty()
                if(selectedHeroId.isBlank()) selectedHeroId=heroOptions.firstOrNull()?.id.orEmpty()
                if(selectedPlayerId.isNotBlank()&&selectedHeroId.isNotBlank()) {
                    heroMastery=withContext(Dispatchers.IO){store.heroProficiency(selectedPlayerId,selectedHeroId)}.toFloat()
                }
            }.onFailure { onError(it.message ?: "Gagal memuat jadwal pertandingan.") }
        }
    }
    LaunchedEffect(careerId) { refresh() }

    LaunchedEffect(summary,speedMode) {
        val events=summary?.events ?: emptyList()
        visibleEvents=emptyList()
        val pause=when(speedMode) { 0->1000L;1->500L;2->200L;3->100L;else->0L }
        for(event in events) {
            visibleEvents=visibleEvents+event
            if(pause>0) delay(pause)
        }
    }

    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(12.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                UiText("MATCH CENTER",color=MatchGold,fontSize=19.sp,fontWeight=FontWeight.Black)
                UiText("AI vs AI match simulation, coach draft, match timeline and player statistics.",
                    color=MatchMuted,fontSize=11.sp)
                if(!NativeBridge.isAvailable) {
                    UiText("Native Rust engine is unavailable for this device ABI.",color=MatchRed,fontSize=11.sp)
                }
                if(userTeam!=null) {
                    UiText("TEAM PHILOSOPHY",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxWidth()) {
                        listOf(
                            "EARLY_AGGRESSION" to "Early",
                            "LATE_SCALING" to "Late",
                            "PICK_OFF" to "Pick-off",
                            "TEAMFIGHT" to "Teamfight",
                            "SPLIT_PUSH" to "Split",
                            "OBJECTIVE_CONTROL" to "Objective"
                        ).forEach { (key,label)->
                            FilterChip(
                                selected=philosophy==key,
                                onClick={
                                    philosophy=key
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO){store.setTeamPhilosophy(userTeam!!,key)} }
                                            .onSuccess { onMessage("Team philosophy updated: "+label) }
                                            .onFailure { onError(it.message ?: "Gagal menyimpan filosofi tim.") }
                                    }
                                },
                                label={UiText(label,fontSize=10.sp)},
                                colors=FilterChipDefaults.filterChipColors(
                                    selectedContainerColor=MatchRed,selectedLabelColor=Color.White
                                )
                            )
                        }
                    }
                }
                if(userTeam!=null) {
                    UiText("PLAYER HERO MASTERY",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    val selectedPlayer=rosterPlayers.firstOrNull{it.id==selectedPlayerId}
                    val selectedHero=heroOptions.firstOrNull{it.id==selectedHeroId}
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(onClick={playerMenu=true},modifier=Modifier.fillMaxWidth()) {
                                UiText(selectedPlayer?.name ?: "Select player",fontSize=9.sp,maxLines=1)
                            }
                            DropdownMenu(expanded=playerMenu,onDismissRequest={playerMenu=false}) {
                                rosterPlayers.forEach { player->
                                    DropdownMenuItem(text={UiText(player.name)},onClick={
                                        selectedPlayerId=player.id;playerMenu=false
                                        scope.launch { heroMastery=withContext(Dispatchers.IO){store.heroProficiency(player.id,selectedHeroId)}.toFloat() }
                                    })
                                }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(onClick={heroMenu=true},modifier=Modifier.fillMaxWidth()) {
                                UiText(selectedHero?.name ?: "Select hero",fontSize=9.sp,maxLines=1)
                            }
                            DropdownMenu(expanded=heroMenu,onDismissRequest={heroMenu=false}) {
                                heroOptions.forEach { hero->
                                    DropdownMenuItem(text={UiText(hero.name+" • "+hero.role)},onClick={
                                        selectedHeroId=hero.id;heroMenu=false
                                        scope.launch { heroMastery=withContext(Dispatchers.IO){store.heroProficiency(selectedPlayerId,hero.id)}.toFloat() }
                                    })
                                }
                            }
                        }
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        UiText("Proficiency",color=MatchMuted,fontSize=10.sp,modifier=Modifier.weight(1f))
                        UiText(heroMastery.roundToInt().toString()+"/100",color=MatchGold,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    }
                    Slider(value=heroMastery,onValueChange={heroMastery=it},valueRange=1f..100f,steps=98)
                    Button(
                        enabled=selectedPlayer!=null && selectedHero!=null,
                        onClick={
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) {
                                    store.setHeroProficiency(selectedPlayerId,selectedHeroId,heroMastery.roundToInt())
                                } }.onSuccess { onMessage("Hero proficiency saved for "+(selectedPlayer?.name ?: "player")+".") }
                                    .onFailure { onError(it.message ?: "Gagal menyimpan hero proficiency.") }
                            }
                        },
                        colors=ButtonDefaults.buttonColors(containerColor=MatchGold,contentColor=Color.Black),
                        modifier=Modifier.fillMaxWidth()
                    ) { UiText("SAVE HERO PROFICIENCY",fontSize=10.sp,fontWeight=FontWeight.Bold) }
                }
                UiText("SIMULATION PLAYBACK",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    listOf("1×","2×","5×","10×","Instant").forEachIndexed { index,label->
                        FilterChip(
                            selected=speedMode==index,
                            onClick={speedMode=index},
                            label={UiText(label,fontSize=10.sp)},
                            colors=FilterChipDefaults.filterChipColors(
                                selectedContainerColor=MatchGold,selectedLabelColor=Color.Black
                            )
                        )
                    }
                }
                UiText("Speed only changes timeline playback. Match outcomes remain deterministic for the same seed.",
                    color=MatchMuted,fontSize=10.sp)
            }
        }

        Row(verticalAlignment=Alignment.CenterVertically) {
            UiText("FIXTURES",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp,modifier=Modifier.weight(1f))
            TextButton(onClick={refresh()}) { UiText("REFRESH",color=MatchGold,fontSize=10.sp) }
        }
        if(fixtures.isEmpty()) {
            MatchInfoCard("No fixtures available","Initialize a competition season and register teams in Competition Hub first.")
        } else {
            fixtures.forEach { fixture->
                Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(10.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(fixture.competitionName,color=MatchGold,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                            UiText(fixture.status,color=if(fixture.status=="SCHEDULED") MatchGold else MatchMuted,fontSize=9.sp)
                        }
                        UiText(fixture.roundLabel+" • BO"+fixture.bestOf,color=MatchMuted,fontSize=10.sp)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(fixture.homeTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp,modifier=Modifier.weight(1f))
                            UiText(
                                if(fixture.homeWins!=null) fixture.homeWins.toString()+" : "+fixture.awayWins else "VS",
                                color=MatchGold,fontWeight=FontWeight.Black,fontSize=14.sp
                            )
                            UiText(fixture.awayTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp,
                                modifier=Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.End)
                        }
                        if(fixture.status=="SCHEDULED") {
                            Button(
                                enabled=!loading && NativeBridge.isAvailable,
                                onClick={
                                    loading=true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) {
                                            store.simulateFixture(fixture.id,careerId,System.currentTimeMillis(),speedMode)
                                        } }.onSuccess {
                                            summary=it
                                            onMessage("Match simulation completed and saved to the local career database.")
                                            refresh()
                                        }.onFailure { onError(it.message ?: "Match simulation failed.") }
                                        loading=false
                                    }
                                },
                                colors=ButtonDefaults.buttonColors(containerColor=MatchRed),
                                modifier=Modifier.fillMaxWidth()
                            ) {
                                if(loading) CircularProgressIndicator(modifier=Modifier.size(16.dp),strokeWidth=2.dp,color=Color.White)
                                else UiText("SIMULATE MATCH",fontWeight=FontWeight.Bold,fontSize=11.sp)
                            }
                        }
                        else if(fixture.status=="COMPLETED") {
                            OutlinedButton(
                                onClick={
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO){store.loadResult(fixture.id)} }
                                            .onSuccess { saved->if(saved!=null)summary=saved else onError("Match history not found.") }
                                            .onFailure { onError(it.message ?: "Gagal memuat match history.") }
                                    }
                                },
                                modifier=Modifier.fillMaxWidth()
                            ) { UiText("VIEW MATCH HISTORY",fontSize=10.sp,color=MatchGold) }
                        }
                    }
                }
            }
        }

        UiText("PLAYOFF BRACKET",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp)
        if(bracketMatches.isEmpty()) {
            MatchInfoCard("No playoff matches ready","Playoff matches appear here after a competition bracket has been generated.")
        } else {
            bracketMatches.forEach { bracket->
                Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(10.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(bracket.competitionName,color=MatchGold,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                            UiText(bracket.status,color=MatchMuted,fontSize=9.sp)
                        }
                        UiText(bracket.roundLabel+" • BO"+bracket.bestOf,color=MatchMuted,fontSize=10.sp)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(bracket.homeTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp,modifier=Modifier.weight(1f))
                            UiText("VS",color=MatchGold,fontWeight=FontWeight.Black,fontSize=13.sp)
                            UiText(bracket.awayTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp,
                                modifier=Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.End)
                        }
                        if(bracket.status=="READY") {
                            Button(
                                enabled=!loading && NativeBridge.isAvailable,
                                onClick={
                                    loading=true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) {
                                            store.simulateBracketNode(bracket.id,careerId,System.currentTimeMillis(),speedMode)
                                        } }.onSuccess {
                                            summary=it
                                            onMessage("Playoff match simulated and bracket progression saved.")
                                            refresh()
                                        }.onFailure { onError(it.message ?: "Playoff simulation failed.") }
                                        loading=false
                                    }
                                },
                                colors=ButtonDefaults.buttonColors(containerColor=MatchRed),
                                modifier=Modifier.fillMaxWidth()
                            ) { UiText("SIMULATE PLAYOFF",fontSize=11.sp,fontWeight=FontWeight.Bold) }
                        } else if(bracket.status=="COMPLETED") {
                            OutlinedButton(onClick={
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.loadBracketResult(bracket.id)} }
                                        .onSuccess { saved->if(saved!=null)summary=saved else onError("No saved match replay for this bracket node.") }
                                        .onFailure { onError(it.message ?: "Gagal memuat playoff history.") }
                                }
                            },modifier=Modifier.fillMaxWidth()) {
                                UiText("VIEW PLAYOFF HISTORY",fontSize=10.sp,color=MatchGold)
                            }
                        }
                    }
                }
            }
        }

        UiText("NATIONAL EVENTS",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp)
        if(nationalMatches.isEmpty()) {
            MatchInfoCard("No national event matches","Create and schedule a national-team event in Competition Hub to populate this section.")
        } else {
            nationalMatches.forEach { match->
                Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(10.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(match.eventName,color=MatchGold,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                            UiText(match.status,color=MatchMuted,fontSize=9.sp)
                        }
                        UiText("BO"+match.bestOf,color=MatchMuted,fontSize=10.sp)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(match.homeTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp,modifier=Modifier.weight(1f))
                            UiText("VS",color=MatchGold,fontWeight=FontWeight.Black,fontSize=13.sp)
                            UiText(match.awayTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp,
                                modifier=Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.End)
                        }
                        if(match.status=="SCHEDULED") {
                            Button(enabled=!loading && NativeBridge.isAvailable,onClick={
                                loading=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){
                                        store.simulateNationalMatch(match.id,careerId,System.currentTimeMillis(),speedMode)
                                    } }.onSuccess { summary=it;onMessage("National event match simulated and saved.");refresh() }
                                        .onFailure { onError(it.message ?: "National match simulation failed.") }
                                    loading=false
                                }
                            },colors=ButtonDefaults.buttonColors(containerColor=MatchRed),modifier=Modifier.fillMaxWidth()) {
                                UiText("SIMULATE NATIONAL MATCH",fontSize=10.sp,fontWeight=FontWeight.Bold)
                            }
                        } else if(match.status=="COMPLETED") {
                            OutlinedButton(onClick={
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.loadNationalResult(match.id)} }
                                        .onSuccess { saved->if(saved!=null)summary=saved else onError("No saved national match replay.") }
                                        .onFailure { onError(it.message ?: "Gagal memuat national match history.") }
                                }
                            },modifier=Modifier.fillMaxWidth()) { UiText("VIEW NATIONAL HISTORY",fontSize=10.sp,color=MatchGold) }
                        }
                    }
                }
            }
        }

        UiText("NATIONAL PLAYOFFS",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp)
        if(nationalBracketMatches.isEmpty()) {
            MatchInfoCard("No national playoff matches","National knockout nodes appear after the event playoff bracket is generated.")
        } else {
            nationalBracketMatches.forEach { match->
                Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(10.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(match.eventName,color=MatchGold,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                            UiText(match.status,color=MatchMuted,fontSize=9.sp)
                        }
                        UiText(match.roundLabel+" • BO"+match.bestOf,color=MatchMuted,fontSize=10.sp)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText(match.homeTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp,modifier=Modifier.weight(1f))
                            UiText("VS",color=MatchGold,fontWeight=FontWeight.Black,fontSize=13.sp)
                            UiText(match.awayTeamName,color=Color.White,fontWeight=FontWeight.Bold,fontSize=12.sp,
                                modifier=Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.End)
                        }
                        if(match.status=="READY") {
                            Button(enabled=!loading && NativeBridge.isAvailable,onClick={
                                loading=true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){
                                        store.simulateNationalBracketNode(match.id,careerId,System.currentTimeMillis(),speedMode)
                                    } }.onSuccess { summary=it;onMessage("National playoff simulated and bracket advanced.");refresh() }
                                        .onFailure { onError(it.message ?: "National playoff simulation failed.") }
                                    loading=false
                                }
                            },colors=ButtonDefaults.buttonColors(containerColor=MatchRed),modifier=Modifier.fillMaxWidth()) {
                                UiText("SIMULATE NATIONAL PLAYOFF",fontSize=10.sp,fontWeight=FontWeight.Bold)
                            }
                        } else if(match.status=="COMPLETED") {
                            OutlinedButton(onClick={
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO){store.loadNationalBracketResult(match.id)} }
                                        .onSuccess { saved->if(saved!=null)summary=saved else onError("No saved national playoff replay.") }
                                        .onFailure { onError(it.message ?: "Gagal memuat national playoff history.") }
                                }
                            },modifier=Modifier.fillMaxWidth()) { UiText("VIEW NATIONAL PLAYOFF HISTORY",fontSize=10.sp,color=MatchGold) }
                        }
                    }
                }
            }
        }

        summary?.let { result->
            Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    UiText("LATEST RESULT",color=MatchGold,fontSize=12.sp,fontWeight=FontWeight.Bold)
                    UiText(result.winnerName.uppercase(),color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Black)
                    UiText(result.homeName+"  "+result.homeWins+" : "+result.awayWins+"  "+result.awayName,
                        color=MatchMuted,fontSize=12.sp)
                    UiText(result.engineVersion+" • "+if(result.isDraw) "League draw" else "Series completed",
                        color=MatchMuted,fontSize=9.sp)
                    MatchMapMvp(result,visibleEvents)
                    UiText("FINAL GAME TEAM STATS",color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        MatchTeamStatsCard(result.homeName,result.homeStats,MatchRed,Modifier.weight(1f))
                        MatchTeamStatsCard(result.awayName,result.awayStats,MatchGold,Modifier.weight(1f))
                    }
                    UiText("AI DRAFT • BANS & PICKS",color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp)
                    result.draft.groupBy{it.game}.forEach { (gameNumber,actions)->
                        UiText("GAME "+gameNumber,color=MatchGold,fontSize=10.sp,fontWeight=FontWeight.Bold)
                        actions.forEach { action->
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                UiText(action.action,color=if(action.action=="BAN")MatchRed else MatchGold,fontSize=9.sp,fontWeight=FontWeight.Bold)
                                UiText(action.teamName,color=Color.White,fontSize=9.sp,modifier=Modifier.weight(1f))
                                UiText(action.heroName,color=MatchMuted,fontSize=9.sp)
                            }
                        }
                    }
                    UiText("PLAYER PERFORMANCE",color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        MatchPlayerList(result.homeName,result.homePlayers,Modifier.weight(1f))
                        MatchPlayerList(result.awayName,result.awayPlayers,Modifier.weight(1f))
                    }
                    UiText("LIVE TIMELINE • "+visibleEvents.size+"/"+result.events.size,color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp)
                    visibleEvents.forEach { event->
                        Row(verticalAlignment=Alignment.Top,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            UiText("G"+event.game+"  "+event.minute+"′",color=MatchGold,fontSize=10.sp,fontWeight=FontWeight.Bold)
                            Column(Modifier.weight(1f)) {
                                UiText(event.kind+" • "+event.lane,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold)
                                UiText(event.description,color=MatchMuted,fontSize=10.sp)
                            }
                        }
                        HorizontalDivider(color=MatchBg)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchMapMvp(result:MatchSimulationSummary,events:List<MatchTimelineItem>) {
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue=0.65f,targetValue=1f,
        animationSpec=infiniteRepeatable(tween(900),RepeatMode.Reverse)
    )
    val lanes=listOf("EXP","MID","GOLD")
    val laneData=lanes.map { lane->
        val laneEvents=events.filter{it.lane==lane}
        val homeCount=laneEvents.count{it.description.contains(result.homeName)}
        val awayCount=laneEvents.count{it.description.contains(result.awayName)}
        val total=(homeCount+awayCount).coerceAtLeast(1)
        lane to homeCount.toFloat()/total.toFloat()
    }
    val homeTurtles=events.count{it.kind=="TURTLE" && it.description.contains(result.homeName)}
    val awayTurtles=events.count{it.kind=="TURTLE" && it.description.contains(result.awayName)}
    val homeLords=events.count{it.kind=="LORD" && it.description.contains(result.homeName)}
    val awayLords=events.count{it.kind=="LORD" && it.description.contains(result.awayName)}
    Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
        UiText("ANIMATED MAP MVP • THREE LANES + JUNGLE",color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF111A1B),RoundedCornerShape(9.dp))) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val w=size.width
                val h=size.height
                val ys=listOf(h*0.2f,h*0.5f,h*0.8f)
                drawRect(Color(0xFF233A2B).copy(alpha=0.65f),Offset(w*0.36f,h*0.18f),Size(w*0.28f,h*0.64f))
                ys.forEachIndexed { index,y->
                    drawLine(Color(0xFF65717A),Offset(w*0.08f,y),Offset(w*0.92f,y),strokeWidth=5f)
                    drawCircle(MatchRed,7f,Offset(w*0.28f,y))
                    drawCircle(MatchGold,7f,Offset(w*0.72f,y))
                    val ratio=laneData[index].second
                    val markerX=w*(0.12f+0.76f*ratio)
                    drawCircle(Color.White.copy(alpha=0.18f),13f*pulse,Offset(markerX,y),style=Stroke(2f))
                    drawCircle(Color.White,5f,Offset(markerX,y))
                }
                drawLine(Color(0xFF87949A),Offset(w*0.5f,h*0.12f),Offset(w*0.5f,h*0.88f),strokeWidth=2f)
                drawCircle(MatchRed,15f,Offset(w*0.07f,h*0.5f))
                drawCircle(MatchGold,15f,Offset(w*0.93f,h*0.5f))
                drawCircle(MatchGold.copy(alpha=0.45f),17f*pulse,Offset(w*0.43f,h*0.43f),style=Stroke(2f))
                drawCircle(MatchGold,7f,Offset(w*0.43f,h*0.43f))
                drawCircle(MatchRed.copy(alpha=0.45f),17f*pulse,Offset(w*0.57f,h*0.57f),style=Stroke(2f))
                drawCircle(MatchRed,7f,Offset(w*0.57f,h*0.57f))
            }
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                UiText(result.homeName,color=MatchRed,fontSize=9.sp,fontWeight=FontWeight.Bold)
                UiText(result.awayName,color=MatchGold,fontSize=9.sp,fontWeight=FontWeight.Bold)
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(6.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                UiText("TURTLE "+homeTurtles+"/"+awayTurtles,color=MatchGold,fontSize=9.sp)
                UiText("LORD "+homeLords+"/"+awayLords,color=MatchRed,fontSize=9.sp)
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            UiText("Turrets "+result.homeStats.turrets+" : "+result.awayStats.turrets,color=MatchMuted,fontSize=9.sp)
            UiText("Base HP "+result.homeStats.baseHealth+"% : "+result.awayStats.baseHealth+"%",color=MatchMuted,fontSize=9.sp)
            UiText("Jungle objectives update with timeline",color=MatchMuted,fontSize=9.sp)
        }
        lanes.forEach { lane->
            val laneEvents=events.filter{it.lane==lane}
            val homeCount=laneEvents.count{it.description.contains(result.homeName)}
            val awayCount=laneEvents.count{it.description.contains(result.awayName)}
            val total=(homeCount+awayCount).coerceAtLeast(1)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                UiText(lane,color=MatchMuted,fontSize=9.sp,modifier=Modifier.width(38.dp))
                LinearProgressIndicator(
                    progress=homeCount.toFloat()/total.toFloat(),
                    modifier=Modifier.weight(1f).height(7.dp),
                    color=MatchRed,trackColor=MatchGold
                )
                UiText((homeCount+awayCount).toString(),color=Color.White,fontSize=9.sp)
            }
        }
    }
}

@Composable
private fun MatchTeamStatsCard(name:String,stats:MatchTeamSummary,accent:Color,modifier:Modifier=Modifier) {
    Card(modifier=modifier,colors=CardDefaults.cardColors(containerColor=MatchBg),shape=RoundedCornerShape(8.dp)) {
        Column(Modifier.fillMaxWidth().padding(9.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            UiText(name,color=accent,fontWeight=FontWeight.Bold,fontSize=11.sp)
            UiText("K/D/A  "+stats.kills+"/"+stats.deaths+"/"+stats.assists,color=Color.White,fontSize=10.sp)
            UiText("Gold  "+stats.gold+"  •  Damage  "+stats.damage,color=MatchMuted,fontSize=9.sp)
            UiText("Turrets "+stats.turrets+"  •  Turtle "+stats.turtles+"  •  Lord "+stats.lords,color=MatchMuted,fontSize=9.sp)
            UiText("Base HP "+stats.baseHealth+"%",color=MatchMuted,fontSize=9.sp)
        }
    }
}

@Composable
private fun MatchPlayerList(name:String,players:List<MatchPlayerSummary>,modifier:Modifier=Modifier) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(5.dp)) {
        UiText(name,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold)
        players.forEach { p->
            Column(Modifier.fillMaxWidth().background(MatchBg,RoundedCornerShape(6.dp)).padding(7.dp)) {
                UiText(p.playerName,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold)
                UiText(p.heroName+" • "+p.kills+"/"+p.deaths+"/"+p.assists+" • "+p.rating,
                    color=MatchMuted,fontSize=9.sp)
            }
        }
    }
}

@Composable
private fun MatchInfoCard(title:String,description:String) {
    Card(colors=CardDefaults.cardColors(containerColor=MatchPanel),shape=RoundedCornerShape(10.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            UiText(title,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp)
            UiText(description,color=MatchMuted,fontSize=11.sp)
        }
    }
}
