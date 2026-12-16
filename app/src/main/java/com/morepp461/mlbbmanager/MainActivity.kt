package com.morepp461.mlbbmanager

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

private val Canvas = Color(0xFF101116)
private val Panel = Color(0xFF1A1C24)
private val Raised = Color(0xFF252833)
private val Accent = Color(0xFFE34B4B)
private val Muted = Color(0xFF9A9EAA)
private val White = Color(0xFFF4F5F7)

class MainActivity : ComponentActivity() {
    override fun onStop() {
        super.onStop()
        runBlocking(Dispatchers.IO) {
            runCatching { Stage7SystemsStore(applicationContext).use { it.autosaveAllActiveSaves() } }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runBlocking(Dispatchers.IO) {
            runCatching {
                Stage7SystemsStore(applicationContext).use {
                    it.recoverDatabaseIfNeeded()
                    it.ensureWorldBaseline()
                }
            }.onFailure { android.util.Log.e("MLBBManager", "Automatic save recovery or world baseline setup failed", it) }
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val store = CareerManagementStore(this)
        val playerStore = PlayerManagementStore(this)
        val competitionStore = CompetitionManagementStore(this)
        val matchStore = MatchEngineStore(this)
        val worldStore = Stage7SystemsStore(this)
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize(), color=Canvas) { ManagerApp(store, playerStore, competitionStore, matchStore, worldStore) } } }
    }
}

@Composable
private fun ManagerApp(store: CareerManagementStore, playerStore: PlayerManagementStore, competitionStore: CompetitionManagementStore, matchStore: MatchEngineStore, worldStore: Stage7SystemsStore) {
    val scope= rememberCoroutineScope()
    DisposableEffect(store,playerStore,competitionStore,matchStore,worldStore) { onDispose { store.close(); playerStore.close(); competitionStore.close(); matchStore.close(); worldStore.close() } }
    var home by remember { mutableStateOf<CareerHome?>(null) }
    var organizations by remember { mutableStateOf(emptyList<CareerOrganizationOption>()) }
    var competitions by remember { mutableStateOf(emptyList<CareerCompetitionOption>()) }
    var countries by remember { mutableStateOf(emptyList<Pair<String,String>>()) }
    var languages by remember { mutableStateOf(emptyList<Pair<String,String>>()) }
    var slots by remember { mutableStateOf(emptyList<CareerSlotOption>()) }
    var offers by remember { mutableStateOf(emptyList<CareerJobOffer>()) }
    var boardDirectives by remember { mutableStateOf(emptyList<CareerBoardDirective>()) }
    var careerSaves by remember { mutableStateOf(emptyList<CareerSaveSummary>()) }
    var page by remember { mutableStateOf("CAREER") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun refresh(resumeMostRecent: Boolean = false) {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                val selectedHome = if (resumeMostRecent) store.resumeMostRecentCareer() else store.home()
                Pair(Triple(selectedHome,store.organizations(),store.competitions()),store.careerSaves()) to store.countries() to store.languages()
            } }.onSuccess { data ->
                val main=data.first.first; home=main.first.first; organizations=main.first.second; competitions=main.first.third; careerSaves=main.second; countries=data.first.second; languages=data.second
                offers=home?.let { selected -> withContext(Dispatchers.IO){store.pendingJobOffers(selected.careerId)} } ?: emptyList()
                boardDirectives=home?.let { selected -> withContext(Dispatchers.IO){store.boardDirectives(selected.careerId)} } ?: emptyList()
            }.onFailure { error=it.message ?: "Local career data could not be loaded." }
        }
    }
    LaunchedEffect(store) { refresh(resumeMostRecent = true) }

    CompositionLocalProvider(LocalUiLanguage provides if (home?.primaryLanguageName?.contains("Indones", ignoreCase = true) == true) "id" else "en") {
    Row(Modifier.fillMaxSize().background(Canvas)) {
        Column(Modifier.width(190.dp).fillMaxHeight().background(Panel).padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Image(painter = painterResource(R.drawable.mlbb_manager_logo), contentDescription = "MLBB Manager logo", modifier = Modifier.fillMaxWidth().height(112.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            UiText("MLBB",color=Accent,fontSize=14.sp,fontWeight=FontWeight.Black)
            UiText("MANAGER",color=White,fontSize=22.sp,fontWeight=FontWeight.Black)
            UiText("GENERAL MANAGER CAREER",color=Muted,fontSize=9.sp)
            HorizontalDivider(color=Raised)
            listOf("CAREER","SAVES","ORGANIZATION","BOARD","JOBS","PLAYERS","COMPETITIONS","MATCHES","WORLD & FINANCE","DATABASE EDITOR").forEach { item ->
                TextButton(onClick={page=item},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.textButtonColors(contentColor=if(page==item) White else Muted)) {
                    UiText((if(page==item) "▌ " else "   ")+item,modifier=Modifier.fillMaxWidth(),fontSize=11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            UiText("LOCAL DATABASE • OFFLINE",color=Muted,fontSize=9.sp)
        }
        Column(Modifier.fillMaxSize().padding(horizontal=22.dp, vertical=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    UiText(page,color=White,fontSize=23.sp,fontWeight=FontWeight.Bold,modifier=Modifier.testTag("page-heading"))
                    UiText("Your organization. Your decisions. Your legacy.",color=Muted,fontSize=11.sp)
                }
                if(busy) CircularProgressIndicator(color=Accent,modifier=Modifier.size(22.dp),strokeWidth=2.dp)
            }
            error?.let { MessageCard(it,true) }
            notice?.let { MessageCard(it,false) }
            Box(Modifier.fillMaxWidth().weight(1f)) {
            if(home==null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    CreateCareerScreen(
                    organizations=organizations, competitions=competitions, countries=countries, languages=languages, slots=slots,
                    onCompetition={id -> scope.launch {
                        slots=withContext(Dispatchers.IO){store.slots(id)}
                    } },
                    onCreate={options ->
                        busy=true; error=null; notice=null
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    store.startCareer(options).also { created -> worldStore.createSaveSnapshot(created.careerId, true) }
                                }
                            }.onSuccess { home=it; page="CAREER"; notice="Career berhasil dibuat dan disimpan secara lokal."; refresh() }
                                .onFailure { android.util.Log.e("MLBBManager", "Career creation failed", it); error=it.message ?: "Career gagal dibuat." }
                            busy=false
                        }
                    }
                    )
                }
            } else {
                val pageContent: @Composable () -> Unit = {
                    when(page) {
                    "SAVES" -> CareerSavesScreen(
                        saves=careerSaves,
                        activeCareerId=home!!.careerId,
                        onLoad={ id ->
                            busy=true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { store.loadCareer(id) } }
                                    .onSuccess { home=it; page="CAREER"; notice="Loaded career save: ${it.organizationName}." }
                                    .onFailure { error=it.message ?: "Career save could not be loaded." }
                                busy=false
                            }
                        },
                        onNewCareer={ home=null; page="CAREER" }
                    )
                    "CAREER" -> CareerOverview(home!!,onResign={
                        busy=true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO){store.resign(home!!.careerId)} }
                                .onSuccess { notice="GM mengundurkan diri. Status karier sekarang unemployed."; refresh() }
                                .onFailure { error=it.message }
                            busy=false
                        }
                    })
                    "ORGANIZATION" -> OrganizationOverview(home!!,onRefresh={refresh()})
                    "BOARD" -> BoardScreen(home!!,boardDirectives)
                    "PLAYERS" -> PlayerManagementScreen(home!!,playerStore)
                    "COMPETITIONS" -> CompetitionHubScreen(home!!.careerId,competitionStore,onMessage={notice=it},onError={error=it})
                    "MATCHES" -> MatchCenterScreen(home!!.careerId,matchStore,onMessage={notice=it},onError={error=it})
                    "WORLD & FINANCE" -> Stage7ManagementScreen(home!!.careerId,worldStore,onMessage={notice=it},onError={error=it})
                    "DATABASE EDITOR" -> DatabaseEditorScreen(worldStore,onMessage={notice=it},onError={error=it})
                    "JOBS" -> JobsScreen(home!!,organizations,offers,onApply={org ->
                        busy=true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO){store.applyForJob(home!!.careerId,org.id)} }
                                .onSuccess { notice="Lamaran ke ${org.name} berhasil dicatat."; refresh() }
                                .onFailure { error=it.message }
                            busy=false
                        }
                    },onAccept={offer ->
                        busy=true
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO){store.acceptJobOffer(home!!.careerId,offer.id)} }
                                .onSuccess { notice="Job offer dari ${offer.organizationName} diterima."; refresh() }
                                .onFailure { error=it.message }
                            busy=false
                        }
                    })
                    }
                }
                if (page == "COMPETITIONS" || page == "WORLD & FINANCE") {
                    Box(Modifier.fillMaxSize()) { pageContent() }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { pageContent() }
                }
            }
            }
        }
    }
    }
}

@Composable
private fun CreateCareerScreen(
    organizations: List<CareerOrganizationOption>,
    competitions: List<CareerCompetitionOption>,
    countries: List<Pair<String,String>>,
    languages: List<Pair<String,String>>,
    slots: List<CareerSlotOption>,
    onCompetition:(String)->Unit,
    onCreate:(CareerStartOptions)->Unit
) {
    var mode by remember { mutableStateOf("UNEMPLOYED") }
    var manager by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var country by remember { mutableStateOf(countries.firstOrNull()?.first.orEmpty()) }
    var language by remember { mutableStateOf("id") }
    var organizationCountry by remember { mutableStateOf(countries.firstOrNull()?.first.orEmpty()) }
    var background by remember { mutableStateOf("BEGINNER") }
    var difficulty by remember { mutableStateOf("Medium") }
    var initialSalary by remember { mutableStateOf("") }
    var contractSeasons by remember { mutableStateOf("1") }
    var signingBonus by remember { mutableStateOf("0") }
    var performanceBonus by remember { mutableStateOf("0") }
    var dismissalCompensation by remember { mutableStateOf("0") }
    var organization by remember { mutableStateOf<String?>(null) }
    var orgName by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }
    var organizationLogoUri by remember { mutableStateOf<String?>(null) }
    val context=LocalContext.current
    val logoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            organizationLogoUri=uri.toString()
        }
    }
    var ownerPersonality by remember { mutableStateOf("BALANCED") }
    var initialCapital by remember { mutableStateOf("") }
    var competition by remember { mutableStateOf<String?>(null) }
    var slot by remember { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf("TOP_HALF") }
    var creationStep by remember { mutableStateOf(1) }
    var firstRoster by remember { mutableStateOf(6) }
    var academyRoster by remember { mutableStateOf(6) }
    var firstStaffPlan by remember { mutableStateOf("Head coach and analyst to be appointed in Stage 4") }
    var academyStaffPlan by remember { mutableStateOf("Dedicated academy coach and support staff to be appointed in Stage 4") }
    LaunchedEffect(countries) {
        if(country.isBlank() && countries.isNotEmpty()) country=countries.first().first
        if(organizationCountry.isBlank() && countries.isNotEmpty()) organizationCountry=countries.first().first
    }
    LaunchedEffect(languages) { if(language.isBlank() && languages.isNotEmpty()) language=languages.first().first }

    CompositionLocalProvider(LocalUiLanguage provides language) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PanelCard {
        UiText("CREATE NEW CAREER",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        UiText("General Manager profile",color=White,fontSize=20.sp,fontWeight=FontWeight.Bold)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(manager,{manager=it},label={UiText("GM name")},singleLine=true,modifier=Modifier.weight(1f))
            OutlinedTextField(birthDate,{birthDate=it},label={UiText("Birth date (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.weight(1f))
        }
        UiText("Country",color=Muted,fontSize=11.sp)
        ChoiceRow(countries.map{it.second to it.first},country){country=it}
        UiText("Primary language",color=Muted,fontSize=11.sp)
        ChoiceRow(languages.filter { it.first == "id" || it.first == "en" }.map{it.second to it.first},language){language=it}
        UiText("Background",color=Muted,fontSize=11.sp)
        ChoiceRow(listOf("Beginner" to "BEGINNER","Former Pro" to "FORMER_PRO","Former Coach" to "FORMER_COACH","Analyst" to "ANALYST","Experienced Manager" to "EXPERIENCED_MANAGER"),background){background=it}
        UiText("Difficulty",color=Muted,fontSize=11.sp)
        ChoiceRow(listOf("Noob" to "Noob","Medium" to "Medium","Proplayer" to "Proplayer","God" to "God"),difficulty){difficulty=it}
        if(mode!="UNEMPLOYED") {
            HorizontalDivider(color=Raised)
            UiText("Initial GM contract • USD",color=White,fontWeight=FontWeight.SemiBold)
            OutlinedTextField(initialSalary,{initialSalary=it.filter(Char::isDigit)},label={UiText("Annual salary (required)")},singleLine=true,modifier=Modifier.fillMaxWidth())
            UiText("Contract duration",color=Muted,fontSize=11.sp)
            ChoiceRow((1..6).map { "$it season(s)" to it.toString() },contractSeasons){contractSeasons=it}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(signingBonus,{signingBonus=it.filter(Char::isDigit)},label={UiText("Signing bonus")},singleLine=true,modifier=Modifier.weight(1f))
                OutlinedTextField(performanceBonus,{performanceBonus=it.filter(Char::isDigit)},label={UiText("Performance bonus")},singleLine=true,modifier=Modifier.weight(1f))
                OutlinedTextField(dismissalCompensation,{dismissalCompensation=it.filter(Char::isDigit)},label={UiText("Dismissal compensation")},singleLine=true,modifier=Modifier.weight(1f))
            }
        }
    }
    PanelCard {
        UiText("CAREER START",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        ChoiceRow(listOf("Take a Job" to "TAKE_JOB","Create Organization" to "CREATE_ORGANIZATION","Unemployed" to "UNEMPLOYED"),mode){mode=it; creationStep=1; slot=null}
        when(mode) {
            "TAKE_JOB" -> {
                UiText("Pilih organisasi aktif",color=Muted,fontSize=11.sp)
                if(organizations.isEmpty()) UiText("Belum ada organisasi aktif dalam database yang terpasang. Gunakan mode Unemployed atau muat database resmi terlebih dahulu.",color=Muted,fontSize=12.sp)
                organizations.forEach { org ->
                    SelectableCard("${org.name} • ${org.countryName}",org.ownerName ?: "Owner belum tercatat",organization==org.id){organization=org.id}
                }
            }
            "CREATE_ORGANIZATION" -> {
                if(creationStep==1) {
                    UiText("Tahap 1 dari 2 • Identitas, liga, dan slot",color=White,fontWeight=FontWeight.SemiBold)
                    OutlinedTextField(orgName,{orgName=it; slot=null},label={UiText("Organization name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Button(onClick={logoPicker.launch(arrayOf("image/*"))}){UiText(if(organizationLogoUri==null) "CHOOSE LOGO" else "CHANGE LOGO")}
                        UiText(if(organizationLogoUri==null) "No custom logo selected" else "Custom logo selected",color=Muted,fontSize=11.sp)
                    }
                    UiText("Organization country",color=Muted,fontSize=11.sp)
                    ChoiceRow(countries.map{it.second to it.first},organizationCountry){organizationCountry=it; slot=null}
                    UiText("Competition",color=Muted,fontSize=11.sp)
                    ChoiceRow(competitions.map{it.name to it.id},competition ?: "") {
                        competition=it; slot=null
                        onCompetition(it)
                    }
                    if(competitions.isEmpty()) UiText("Belum ada kompetisi resmi aktif. Slot replacement hanya dapat berasal dari konfigurasi resmi game, bukan data komunitas.",color=Color(0xFFE7B96B),fontSize=12.sp)
                    UiText("Official slot replacement",color=White,fontWeight=FontWeight.SemiBold)
                    UiText("Pilih slot aktif yang berasal dari snapshot aturan kompetisi resmi. Slot dan organisasi pengganti baru disimpan bersama saat career dibuat, jadi belum ada team shell sementara yang diam-diam dibuat.",color=Muted,fontSize=11.sp)
                    if(competition==null) UiText("Pilih kompetisi terlebih dahulu.",color=Muted,fontSize=12.sp)
                    else if(slots.isEmpty()) UiText("Tidak ada slot resmi tersedia untuk kompetisi ini. Muat data slot resmi melalui update game.",color=Color(0xFFE7B96B),fontSize=12.sp)
                    slots.forEach { item -> SelectableCard(item.label,item.currentOrganization?.let{"Menggantikan: $it"} ?: "Slot kosong",slot==item.id){slot=item.id} }
                    Button(onClick={creationStep=2},enabled=orgName.length>=2 && organizationCountry.isNotBlank() && competition!=null && slot!=null,colors=ButtonDefaults.buttonColors(containerColor=Accent)){UiText("NEXT: ROSTER & STAFF")}
                } else {
                    UiText("Tahap 2 dari 2 • Rencana roster dan staf",color=White,fontWeight=FontWeight.SemiBold)
                    UiText("Tetapkan kapasitas roster awal untuk first team dan academy. Registrasi pemain aktual, kontrak pemain, perekrutan staf, dan atribut dikerjakan pada Tahap 4.",color=Muted,fontSize=11.sp)
                    UiText("First team roster target: ${firstRoster} pemain",color=White,fontWeight=FontWeight.SemiBold)
                    ChoiceRow((6..10).map { "$it pemain" to it.toString() },firstRoster.toString()){firstRoster=it.toInt()}
                    UiText("Academy roster target: ${academyRoster} pemain",color=White,fontWeight=FontWeight.SemiBold)
                    ChoiceRow((6..10).map { "$it pemain" to it.toString() },academyRoster.toString()){academyRoster=it.toInt()}
                    HorizontalDivider(color=Raised)
                    UiText("Staf tim utama dan akademi wajib terpisah",color=White,fontWeight=FontWeight.SemiBold)
                    OutlinedTextField(firstStaffPlan,{firstStaffPlan=it},label={UiText("First-team staff plan")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(academyStaffPlan,{academyStaffPlan=it},label={UiText("Academy staff plan")},modifier=Modifier.fillMaxWidth())
                    UiText("Owner dan target board",color=White,fontWeight=FontWeight.SemiBold)
                    OutlinedTextField(owner,{owner=it},label={UiText("Owner name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    UiText("Owner personality",color=Muted,fontSize=11.sp)
                    ChoiceRow(listOf("Balanced" to "BALANCED","Ambitious" to "AMBITIOUS","Patient" to "PATIENT","Strict" to "STRICT","Investor" to "INVESTOR","Development-focused" to "DEVELOPMENT_FOCUSED"),ownerPersonality){ownerPersonality=it}
                    OutlinedTextField(initialCapital,{initialCapital=it.filter(Char::isDigit)},label={UiText("Starting capital (USD)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    ChoiceRow(listOf("Survive" to "SURVIVE","Top half" to "TOP_HALF","Playoffs" to "PLAYOFFS","Championship" to "CHAMPIONSHIP","Player development" to "DEVELOPMENT"),target){target=it}
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={creationStep=1}){UiText("BACK")}
                        Button(onClick={
                            onCreate(CareerStartOptions(managerName=manager,birthDate=birthDate.takeIf{it.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))},
                                countryId=country.takeIf{it.isNotBlank()},background=background,difficulty=difficulty,mode=mode,primaryLanguageId=language,
                                organizationName=orgName,organizationCountryId=organizationCountry.takeIf{it.isNotBlank()},organizationLogoUri=organizationLogoUri,competitionId=competition,slotId=slot,ownerName=owner,ownerPersonality=ownerPersonality,initialCapitalUsd=initialCapital.toLongOrNull() ?: 0,
                                boardTargetType=target,boardTargetValue=target.replace('_',' ').lowercase().replaceFirstChar{it.uppercase()},
                                firstTeamRosterTarget=firstRoster,academyRosterTarget=academyRoster,
                                firstTeamStaffPlan=firstStaffPlan,academyStaffPlan=academyStaffPlan,
                                initialSalaryUsd=initialSalary.toLongOrNull() ?: 0,
                                initialContractSeasons=contractSeasons.toIntOrNull() ?: 1,
                                initialSigningBonusUsd=signingBonus.toLongOrNull() ?: 0,
                                initialPerformanceBonusUsd=performanceBonus.toLongOrNull() ?: 0,
                                initialDismissalCompensationUsd=dismissalCompensation.toLongOrNull() ?: 0))
                        },enabled=manager.isNotBlank() && birthDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && country.isNotBlank() && language.isNotBlank() && owner.isNotBlank() && firstStaffPlan.isNotBlank() && academyStaffPlan.isNotBlank() && (initialSalary.toLongOrNull() ?: 0)>0 && (initialCapital.toLongOrNull() ?: 0)>0,colors=ButtonDefaults.buttonColors(containerColor=Accent)){UiText("CREATE ORGANIZATION")}
                    }
                }
            }
            "UNEMPLOYED" -> UiText("Mulai tanpa pekerjaan. Kalender dan dunia akan tetap berjalan ketika sistem simulasi tersedia. GM dapat melamar lowongan organisasi.",color=Muted,fontSize=12.sp)
        }
        if(mode!="CREATE_ORGANIZATION") {
            Button(
                onClick={
                    onCreate(CareerStartOptions(
                        managerName=manager,birthDate=birthDate.takeIf{it.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))},
                        countryId=country.takeIf{it.isNotBlank()},background=background,difficulty=difficulty,mode=mode,primaryLanguageId=language,
                        organizationId=organization,
                        initialSalaryUsd=initialSalary.toLongOrNull() ?: 0,
                        initialContractSeasons=contractSeasons.toIntOrNull() ?: 1,
                        initialSigningBonusUsd=signingBonus.toLongOrNull() ?: 0,
                        initialPerformanceBonusUsd=performanceBonus.toLongOrNull() ?: 0,
                        initialDismissalCompensationUsd=dismissalCompensation.toLongOrNull() ?: 0
                    ))
                },
                enabled=manager.isNotBlank() && birthDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && country.isNotBlank() && language.isNotBlank() && (mode=="UNEMPLOYED" || (organization!=null && (initialSalary.toLongOrNull() ?: 0)>0)),
                colors=ButtonDefaults.buttonColors(containerColor=Accent)
            ) { UiText("CREATE CAREER",color=White) }
        }
    }
    }
    }
}

@Composable
private fun CareerSavesScreen(
    saves: List<CareerSaveSummary>,
    activeCareerId: Long,
    onLoad: (Long) -> Unit,
    onNewCareer: () -> Unit
) {
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                UiText("CAREER SAVE SLOTS", color=White, fontSize=18.sp, fontWeight=FontWeight.Bold)
                UiText("Every career keeps its own local history and financial ledger.", color=Muted, fontSize=11.sp)
            }
            Button(onClick=onNewCareer, colors=ButtonDefaults.buttonColors(containerColor=Accent)) { UiText("NEW CAREER") }
        }
        if (saves.isEmpty()) {
            MessageCard("No career saves found. Create a new career to begin.", false)
        } else {
            saves.forEach { save ->
                Card(colors=CardDefaults.cardColors(containerColor=Panel), modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            UiText("${save.displayName}", color=White, fontWeight=FontWeight.Bold, modifier=Modifier.weight(1f))
                            if (save.careerId==activeCareerId) UiText("CURRENT", color=Accent, fontSize=9.sp, fontWeight=FontWeight.Bold)
                        }
                        UiText("${save.managerName} • ${save.organizationName}", color=Muted, fontSize=11.sp)
                        UiText("Season ${save.seasonNumber}/60 • ${save.currentDate.ifBlank { "Date unavailable" }} • ${save.archiveStatus}", color=Muted, fontSize=10.sp)
                        UiText("Save ID: ${save.saveId}", color=Muted, fontSize=9.sp)
                        Button(onClick={onLoad(save.careerId)}, colors=ButtonDefaults.buttonColors(containerColor=Raised)) {
                            UiText(if(save.careerId==activeCareerId) "OPEN CURRENT SAVE" else "LOAD THIS SAVE")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerOverview(home: CareerHome,onResign:()->Unit) {
    val managerAge=home.birthDate?.let { runCatching { java.time.Period.between(java.time.LocalDate.parse(it),java.time.LocalDate.now()).years }.getOrNull() }
    Row(Modifier.testTag("career-overview"), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        InfoCard("GENERAL MANAGER",home.managerName,home.background.replace('_',' '),Modifier.weight(1f))
        InfoCard("DIFFICULTY",home.difficulty,"Board tolerance and AI challenge",Modifier.weight(1f))
        InfoCard("EMPLOYMENT",home.employmentStatus,home.organizationName ?: "No current organization",Modifier.weight(1f))
        InfoCard("REPUTATION",home.globalReputation.toString(),"Global • Regional ${home.regionalReputation} • Tier ${home.tierReputation}",Modifier.weight(1f))
    }
    PanelCard {
        UiText("CAREER STATUS",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        UiText(if(home.employmentStatus=="EMPLOYED") "GM aktif di ${home.organizationName}" else "GM sedang tidak memiliki pekerjaan",color=White,fontSize=18.sp,fontWeight=FontWeight.Bold)
        UiText("Mode: ${home.mode.replace('_',' ')} • Board confidence: ${home.boardConfidence}/100",color=Muted,fontSize=12.sp)
        UiText("Age: ${managerAge?.let { "$it years" } ?: "Not set"} • Country: ${home.countryName ?: "Not set"} • Language: ${home.primaryLanguageName}",color=Muted,fontSize=12.sp)
        UiText("Specialties • Roster ${home.rosterBuilding} | Finance ${home.financeKnowledge} | Youth ${home.youthDevelopment} | Performance ${home.performanceKnowledge}",color=Muted,fontSize=11.sp)
        if(home.activeSalaryUsd!=null) {
            HorizontalDivider(color=Raised)
            UiText("GM CONTRACT",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
            UiText("Salary: USD ${home.activeSalaryUsd}/year • Duration: ${home.activeContractSeasons ?: 1} season(s)",color=White,fontSize=12.sp)
            UiText("Signing bonus: USD ${home.activeSigningBonusUsd ?: 0} • Performance bonus: USD ${home.activePerformanceBonusUsd ?: 0}",color=Muted,fontSize=11.sp)
            UiText("Dismissal compensation: USD ${home.activeDismissalCompensationUsd ?: 0}",color=Muted,fontSize=11.sp)
        }
        if(home.employmentStatus=="EMPLOYED") Button(onClick=onResign,colors=ButtonDefaults.buttonColors(containerColor=Raised)){UiText("RESIGN")}
    }
    if(home.mode=="CREATE_ORGANIZATION") PanelCard {
        UiText("ORGANIZATION CREATION",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        UiText("Tahap identitas, slot, owner, dan target board selesai.",color=White,fontSize=14.sp)
        UiText("Roster capacity plans (6–10 each) and separate staff plans are saved. Stage 4 will register actual players, appoint staff, and manage development.",color=Muted,fontSize=12.sp)
    }
}

@Composable
private fun OrganizationOverview(home: CareerHome,onRefresh:()->Unit) {
    PanelCard {
        UiText("ORGANIZATION",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        UiText(home.organizationName ?: "No organization",color=White,fontSize=22.sp,fontWeight=FontWeight.Bold)
        UiText("Owner: ${home.ownerName ?: "Not recorded"}",color=Muted,fontSize=13.sp)
        UiText("Owner personality: ${home.ownerPersonality?.replace('_',' ') ?: "Not recorded"}",color=Muted,fontSize=12.sp)
        UiText("Starting capital: USD ${home.startingCapitalUsd ?: 0}",color=Muted,fontSize=12.sp)
        UiText(if(home.organizationLogoUri!=null) "Custom organization logo saved locally" else "No custom logo selected",color=Muted,fontSize=11.sp)
        UiText(if(home.employmentStatus=="EMPLOYED") "GM appointment: Active" else "GM appointment: Inactive",color=Muted,fontSize=12.sp)
        UiText("Organization identity, ownership history, first team and academy team are persisted locally.",color=Muted,fontSize=12.sp)
        UiText("Roster plan: first team ${home.firstTeamRosterTarget ?: 6}, academy ${home.academyRosterTarget ?: 6}.",color=Muted,fontSize=11.sp)
        UiText("First-team staff plan: ${home.firstTeamStaffPlan ?: "Pending Stage 4"}",color=Muted,fontSize=11.sp)
        UiText("Academy staff plan: ${home.academyStaffPlan ?: "Pending Stage 4"}",color=Muted,fontSize=11.sp)
        UiText("Actual player registrations and staff appointments are intentionally deferred to Stage 4.",color=Color(0xFFE7B96B),fontSize=11.sp)
        TextButton(onClick=onRefresh){UiText("REFRESH",color=White)}
    }
}

@Composable
private fun BoardScreen(home: CareerHome,directives: List<CareerBoardDirective>) {
    PanelCard {
        UiText("OWNER / BOARD",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        UiText("Board confidence",color=Muted,fontSize=11.sp)
        UiText("${home.boardConfidence}/100",color=White,fontSize=28.sp,fontWeight=FontWeight.Bold)
        UiText("Current board target",color=Muted,fontSize=11.sp)
        UiText(home.target ?: "No active target",color=White,fontSize=20.sp,fontWeight=FontWeight.Bold)
        UiText("The owner and board set organizational targets. The GM is accountable for delivery and cannot directly rewrite board instructions.",color=Muted,fontSize=12.sp)
        UiText("Any mid-season target change is recorded as a new board directive and the previous target remains in career history.",color=Muted,fontSize=12.sp)
        UiText("Owner: ${home.ownerName ?: "Not recorded"}",color=Muted,fontSize=11.sp)
        HorizontalDivider(color=Raised)
        UiText("BOARD DIRECTIVE HISTORY",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        if(directives.isEmpty()) UiText("No board directives recorded.",color=Muted,fontSize=12.sp)
        directives.forEach { directive ->
            Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                UiText("Season ${directive.seasonNumber} • ${directive.targetValue} • ${directive.status}",color=White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                UiText("${directive.targetType.replace('_',' ')} • ${directive.rationale}",color=Muted,fontSize=11.sp)
            }
        }
    }
}

@Composable
private fun JobsScreen(
    home: CareerHome,
    organizations: List<CareerOrganizationOption>,
    offers: List<CareerJobOffer>,
    onApply: (CareerOrganizationOption)->Unit,
    onAccept: (CareerJobOffer)->Unit
) {
    PanelCard {
        UiText("JOB MARKET",color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold)
        UiText("Employment status: ${home.employmentStatus}",color=White,fontSize=17.sp,fontWeight=FontWeight.Bold)
        if(home.employmentStatus=="EMPLOYED") UiText("GM must resign or be dismissed before applying for another organization.",color=Muted,fontSize=12.sp)
        else {
            UiText("Job offers",color=Muted,fontSize=11.sp)
            if(offers.isEmpty()) UiText("No active offer yet. Submit applications to active organizations.",color=Muted,fontSize=12.sp)
            offers.forEach { offer ->
                SelectableCard("${offer.organizationName} • USD ${offer.salaryUsd}/year","${offer.contractSeasons} season(s) • Signing ${offer.signingBonusUsd} • Performance ${offer.performanceBonusUsd} • Dismissal ${offer.dismissalCompensationUsd} • Expires ${java.text.DateFormat.getDateInstance().format(java.util.Date(offer.expiresAt))}",false){onAccept(offer)}
            }
            UiText("Available active organizations",color=Muted,fontSize=11.sp)
            if(organizations.isEmpty()) UiText("No active organization is available in the installed database.",color=Muted,fontSize=12.sp)
            organizations.forEach { org -> SelectableCard(org.name,org.countryName,false){onApply(org)} }
            UiText("Tap an organization to submit an application. Accepting an offer closes competing pending offers.",color=Muted,fontSize=11.sp)
        }
    }
}

@Composable
private fun PanelCard(content:@Composable ColumnScope.()->Unit) {
    Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)
    }
}
@Composable
private fun InfoCard(title:String,value:String,subtitle:String,modifier:Modifier=Modifier) {
    Card(modifier,colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            UiText(title,color=Muted,fontSize=9.sp,fontWeight=FontWeight.Bold)
            UiText(value,color=White,fontSize=17.sp,fontWeight=FontWeight.Bold)
            UiText(subtitle,color=Muted,fontSize=10.sp)
        }
    }
}
@Composable
private fun SelectableCard(title:String,subtitle:String,selected:Boolean,onClick:()->Unit) {
    Card(onClick=onClick,colors=CardDefaults.cardColors(containerColor=if(selected) Raised else Color(0xFF20232C)),shape=RoundedCornerShape(9.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            UiText(title,color=White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            UiText(subtitle,color=Muted,fontSize=10.sp)
        }
    }
}
@Composable
private fun ChoiceRow(options:List<Pair<String,String>>,selected:String,onSelect:(String)->Unit) {
    Row(horizontalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        options.forEach { (label,value) ->
            FilterChip(selected=selected==value,onClick={onSelect(value)},label={UiText(label,fontSize=10.sp)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Accent,selectedLabelColor=White))
        }
    }
}
@Composable
private fun MessageCard(message:String,isError:Boolean) {
    Card(colors=CardDefaults.cardColors(containerColor=if(isError) Color(0xFF3A2226) else Color(0xFF1C332A)),modifier=Modifier.fillMaxWidth()) {
        UiText(message,color=White,fontSize=12.sp,modifier=Modifier.padding(12.dp))
    }
}
