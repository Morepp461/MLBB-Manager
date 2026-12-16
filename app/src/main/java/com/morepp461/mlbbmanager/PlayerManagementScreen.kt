package com.morepp461.mlbbmanager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

@Composable
fun PlayerManagementScreen(home:CareerHome,store:PlayerManagementStore) {
 val scope=rememberCoroutineScope()
 var teams by remember{mutableStateOf(emptyList<SquadTeam>())};var team by remember{mutableStateOf<SquadTeam?>(null)}
 var players by remember{mutableStateOf(emptyList<SquadPlayer>())};var free by remember{mutableStateOf(emptyList<SquadPlayer>())}
 var staff by remember{mutableStateOf(emptyList<SquadStaff>())};var staffCandidates by remember{mutableStateOf(emptyList<SquadStaff>())};var reports by remember{mutableStateOf(emptyList<String>())};var offers by remember{mutableStateOf(emptyList<SquadContractOffer>())};var market by remember{mutableStateOf(emptyList<SquadPlayer>())};var loans by remember{mutableStateOf(emptyList<SquadLoan>())};var starters by remember{mutableStateOf(emptyMap<String,String>())};var substitutes by remember{mutableStateOf(emptyMap<String,String>())}
 var tab by remember{mutableStateOf("ROSTER")};var error by remember{mutableStateOf<String?>(null)};var note by remember{mutableStateOf<String?>(null)}
 var create by remember{mutableStateOf(false)};var hire by remember{mutableStateOf(false)};var scrim by remember{mutableStateOf(false)};var secondaryTarget by remember{mutableStateOf<SquadPlayer?>(null)};var secondaryRole by remember{mutableStateOf("jungle")}
 var retirementTarget by remember{mutableStateOf<SquadPlayer?>(null)};var retirementReason by remember{mutableStateOf("")};var retirementPath by remember{mutableStateOf("RETIRED")}
 var name by remember{mutableStateOf("")};var dob by remember{mutableStateOf("2005-01-01")};var role by remember{mutableStateOf("mid")};var country by remember{mutableStateOf("ID")}
 var salary by remember{mutableStateOf("1000")};var duration by remember{mutableStateOf("2")};var buyout by remember{mutableStateOf("0")};var loanOption by remember{mutableStateOf("0")};var staffSalary by remember{mutableStateOf("0")};var staffSeasons by remember{mutableStateOf("2")};var scrimGames by remember{mutableStateOf("5")};var scrimFocus by remember{mutableStateOf("GENERAL")};var transferFee by remember{mutableStateOf("0")};var loanFee by remember{mutableStateOf("0")};var wageShare by remember{mutableStateOf("50")};var loanDuration by remember{mutableStateOf("1")};var staffName by remember{mutableStateOf("")};var staffRole by remember{mutableStateOf("HEAD_COACH")};var opponent by remember{mutableStateOf("")}
 fun refresh(){scope.launch{runCatching{withContext(Dispatchers.IO){val t=store.teams(home.careerId);val chosen=t.firstOrNull{it.id==team?.id}?:t.firstOrNull();SquadScreenData(t,chosen,chosen?.let{store.roster(it.id)}?:emptyList(),store.availablePlayers(),store.staff(home.careerId),store.availableStaff(),store.reports(home.careerId),store.externalPlayers(home.careerId),store.activeLoans(home.careerId),chosen?.let{store.lineup(it.id)}?:emptyList(),store.contractOffers(home.careerId))}}.onSuccess{v->teams=v.teams;team=v.selected;players=v.roster;free=v.freeAgents;staff=v.staff;staffCandidates=v.staffCandidates;reports=v.reports;market=v.market;loans=v.loans;offers=v.contractOffers;starters=v.lineup.filter{it.type=="STARTER"}.associate{it.role to it.playerId};substitutes=v.lineup.filter{it.type=="SUBSTITUTE"}.associate{it.role to it.playerId}}.onFailure{error=it.message}}}
 LaunchedEffect(home.careerId){refresh()}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("PLAYER & SQUAD MANAGEMENT",color=Color(0xFFE34B4B),fontSize=12.sp,fontWeight=FontWeight.Bold)
  Text(home.organizationName?: "No active organization",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
  Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){teams.forEach{FilterChip(selected=team?.id==it.id,onClick={team=it;refresh()},label={Text(it.type+" "+it.count+"/10")})}}
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("ROSTER","LINEUP","FREE AGENTS","STAFF","DEVELOPMENT","SCOUTING","TRANSFER MARKET","SCRIMS").forEach{FilterChip(selected=tab==it,onClick={tab=it},label={Text(it,fontSize=9.sp)})}}
  error?.let{Text(it,color=Color.Red)};note?.let{Text(it,color=Color(0xFF8ED6A7))}
  when(tab){
   "ROSTER"->{
    team?.let{val warning=runCatching{store.warnings(it.id)}.getOrNull();Text("ROSTER "+players.size+"/10 • CHEMISTRY "+it.chemistry,color=Color.White)
     warning?.sizeWarning?.let{Text(it,color=Color(0xFFFFC36B))};warning?.missingRoles?.takeIf{it.isNotEmpty()}?.let{Text("Role coverage warning: "+it.joinToString(),color=Color(0xFFFFC36B))}
    }
    players.forEach{p->Card(Modifier.fillMaxWidth()){Row(Modifier.padding(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.Bold);Text(p.role+" • Age "+(p.age?.toString()?: "?")+" • OVR "+p.overall+" • POT "+p.potential+" • Fatigue "+p.fatigue,fontSize=10.sp)}
     TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.training(home.careerId,team!!.id,p.id)}}.onSuccess{note="Training completed; attribute gain +"+it;refresh()}.onFailure{error=it.message}}}){Text("TRAIN")}
     TextButton(onClick={scope.launch{withContext(Dispatchers.IO){store.recover(home.careerId,team!!.id,p.id)};note="Recovery applied.";refresh()}}){Text("RECOVER")}
     TextButton(onClick={secondaryTarget=p}){Text("SECONDARY ROLE")}
     TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.release(home.careerId,team!!.id,p.id)}}.onSuccess{note="Player released.";refresh()}.onFailure{error=it.message}}}){Text("RELEASE")}
     TextButton(onClick={retirementTarget=p;retirementReason="";retirementPath="RETIRED"}){Text("RETIRE")}
     TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.renewPlayerContract(home.careerId,p.id,salary.toLongOrNull()?:0,duration.toIntOrNull()?:1,buyout.toLongOrNull())}}.onSuccess{note="Contract renewed.";refresh()}.onFailure{error=it.message}}}){Text("RENEW")}
     if(team?.type=="ACADEMY")TextButton(onClick={scope.launch{val first=teams.firstOrNull{it.type=="FIRST"};runCatching{withContext(Dispatchers.IO){require(first!=null){"First team not found."};store.promote(home.careerId,p.id,first.id)}}.onSuccess{note="Player promoted.";refresh()}.onFailure{error=it.message}}}){Text("PROMOTE")}
    }}}
    if(players.isEmpty())Text("Roster masih kosong. Buat pemain atau rekrut pemain bebas.",color=Color.LightGray)
   }

   "LINEUP"->{
    Text("STARTING FIVE",color=Color(0xFFE34B4B),fontWeight=FontWeight.Bold)
    listOf("exp","jungle","mid","gold","roam").forEach{slot->LineupPicker(slot.uppercase(),players,starters[slot],{id->starters=id?.let{starters+(slot to it)}?: (starters-slot)})}
    Text("SUBSTITUTES (OPTIONAL)",color=Color(0xFFE34B4B),fontWeight=FontWeight.Bold)
    listOf("exp","jungle","mid","gold","roam").forEach{slot->LineupPicker(slot.uppercase()+" SUB",players,substitutes[slot],{id->substitutes=id?.let{substitutes+(slot to it)}?: (substitutes-slot)})}
    Button(enabled=starters.size==5,onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.saveLineup(home.careerId,team!!.id,starters,substitutes)}}.onSuccess{note="Starting five and substitutes saved.";refresh()}.onFailure{error=it.message}}}){Text("SAVE LINEUP")}
    Text("Pemain harus terdaftar di roster dan memiliki role utama/sekunder yang sesuai.",color=Color.LightGray,fontSize=10.sp)
   }
   "FREE AGENTS"->{
    Button(onClick={create=true}){Text("CREATE PLAYER")}
    free.forEach{p->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(p.name,color=Color.White);Text(p.role+" • "+(p.age?.toString()?: "Age unknown")+" • OVR "+p.overall,fontSize=10.sp,color=Color.LightGray)}
      TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.offerPlayerContract(home.careerId,p.id,salary.toLongOrNull()?:0,duration.toIntOrNull()?:1,buyout.toLongOrNull())}}.onSuccess{note="Contract offer submitted; awaiting decision.";refresh()}.onFailure{error=it.message}}}){Text("OFFER")}
      TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.scout(home.careerId,p.id)}}.onSuccess{note="Scouting report created.";refresh()}.onFailure{error=it.message}}}){Text("SCOUT")}
    }}
    if(offers.isNotEmpty()){
     Text("PENDING CONTRACT OFFERS",color=Color(0xFFE34B4B),fontWeight=FontWeight.Bold)
     offers.forEach{offer->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
      Column(Modifier.weight(1f)){Text(offer.player,color=Color.White);Text("USD "+offer.salary+" • "+offer.seasons+" seasons",fontSize=10.sp,color=Color.LightGray)}
      TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.acceptPlayerContractOffer(home.careerId,offer.id,team!!.id)}}.onSuccess{note="Contract accepted and player signed.";refresh()}.onFailure{error=it.message}}}){Text("ACCEPT")}
      TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.rejectPlayerContractOffer(home.careerId,offer.id)}}.onSuccess{note="Contract offer rejected.";refresh()}.onFailure{error=it.message}}}){Text("REJECT")}
     }}
    }
   }
   "STAFF"->{Button(onClick={hire=true}){Text("HIRE STAFF")};staff.forEach{member->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(member.name+" • "+member.specialization+" • "+member.team,color=Color.White,modifier=Modifier.weight(1f));TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.reassignStaff(home.careerId,member.id,team!!.id)}}.onSuccess{note="Staff reassigned.";refresh()}.onFailure{error=it.message}}}){Text("ASSIGN")};TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.releaseStaff(home.careerId,member.id)}}.onSuccess{note="Staff contract terminated.";refresh()}.onFailure{error=it.message}}}){Text("RELEASE")}}}}
   "DEVELOPMENT"->{players.forEach{p->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(p.name+" • OVR "+p.overall+" • POT "+p.potential,color=Color.White);TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.training(home.careerId,team!!.id,p.id,"decision_making","HIGH")}}.onSuccess{note="Development session gain +"+it;refresh()}.onFailure{error=it.message}}}){Text("HIGH INTENSITY")}}}}
   "SCOUTING"->{free.take(30).forEach{p->Row{Text(p.name,Modifier.weight(1f),color=Color.White);TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.scout(home.careerId,p.id)}}.onSuccess{note="Report created.";refresh()}.onFailure{error=it.message}}}){Text("SCOUT")}}};reports.forEach{Text(it,color=Color.LightGray,fontSize=10.sp)}}
      "TRANSFER MARKET"->{
    Text("Permanent transfer and loan market • USD",color=Color.LightGray,fontSize=10.sp)
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
     OutlinedTextField(transferFee,{transferFee=it},label={Text("Transfer fee")},modifier=Modifier.weight(1f))
     OutlinedTextField(salary,{salary=it},label={Text("Salary")},modifier=Modifier.weight(1f))
     OutlinedTextField(duration,{duration=it},label={Text("Contract seasons")},modifier=Modifier.weight(1f))
     OutlinedTextField(buyout,{buyout=it},label={Text("Buyout clause")},modifier=Modifier.weight(1f))
    }
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
     OutlinedTextField(loanFee,{loanFee=it},label={Text("Loan fee")},modifier=Modifier.weight(1f))
     OutlinedTextField(wageShare,{wageShare=it},label={Text("Wage share %")},modifier=Modifier.weight(1f))
     OutlinedTextField(loanDuration,{loanDuration=it},label={Text("Loan seasons")},modifier=Modifier.weight(1f))
     OutlinedTextField(loanOption,{loanOption=it},label={Text("Option to buy")},modifier=Modifier.weight(1f))
    }
    market.forEach{p->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
     Column(Modifier.weight(1f)){Text(p.name,color=Color.White);Text(p.role+" • OVR "+p.overall+" • POT "+p.potential+" • Salary USD "+(p.salary?:0),color=Color.LightGray,fontSize=10.sp)}
     TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.transferPlayer(home.careerId,p.id,team!!.id,transferFee.toLongOrNull()?:0,salary.toLongOrNull()?:0,duration.toIntOrNull()?:1,buyout.toLongOrNull())}}.onSuccess{note="Permanent transfer completed.";refresh()}.onFailure{error=it.message}}}){Text("TRANSFER")}
     TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.loanPlayer(home.careerId,p.id,team!!.id,loanFee.toLongOrNull()?:0,wageShare.toIntOrNull()?:50,loanDuration.toIntOrNull()?:1,loanOption.toLongOrNull())}}.onSuccess{note="Loan completed.";refresh()}.onFailure{error=it.message}}}){Text("LOAN")}
    }}
    Text("ACTIVE LOANS",color=Color(0xFFE34B4B),fontWeight=FontWeight.Bold)
    loans.forEach{loan->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(loan.player,color=Color.White);TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.returnLoan(home.careerId,loan.id)}}.onSuccess{note="Loan player returned.";refresh()}.onFailure{error=it.message}}}){Text("RETURN")}}}
    if(market.isEmpty())Text("Tidak ada pemain berkontrak dari organisasi lain.",color=Color.LightGray)
   }
   "SCRIMS"->{Button(onClick={scrim=true}){Text("SCHEDULE SCRIM")};val rows=runCatching{store.readableDatabase.rawQuery("SELECT id,opponent_name,game_count,status FROM scrim_sessions WHERE career_id=? ORDER BY scheduled_at DESC",arrayOf(home.careerId.toString())).use{c->buildList{while(c.moveToNext())add(arrayOf(c.getString(0),c.getString(1),c.getInt(2).toString(),c.getString(3)))}}}.getOrDefault(emptyList());rows.forEach{r->Row{Text(r[1]+" • "+r[2]+" games • "+r[3],Modifier.weight(1f),color=Color.White);if(r[3]=="PLANNED")TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.finishScrim(home.careerId,r[0])}}.onSuccess{note="Scrim completed; chemistry +1.";refresh()}.onFailure{error=it.message}}}){Text("MARK WIN")}}}}
  }
 }
 if(secondaryTarget!=null)AlertDialog(onDismissRequest={secondaryTarget=null},title={Text("Set secondary role")},text={Column{Text(secondaryTarget!!.name);OutlinedTextField(secondaryRole,{secondaryRole=it.lowercase()},label={Text("exp / jungle / mid / gold / roam")})}},confirmButton={TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.setSecondaryRole(home.careerId,team!!.id,secondaryTarget!!.id,secondaryRole)}}.onSuccess{note="Secondary role saved.";secondaryTarget=null;refresh()}.onFailure{error=it.message}}}){Text("SAVE")}},dismissButton={TextButton(onClick={secondaryTarget=null}){Text("CANCEL")}})
 if(create)AlertDialog(onDismissRequest={create=false},title={Text("Create original player")},text={Column{OutlinedTextField(name,{name=it},label={Text("Name")});OutlinedTextField(dob,{dob=it},label={Text("Birth date YYYY-MM-DD")});OutlinedTextField(role,{role=it},label={Text("Role id: exp/jungle/mid/gold/roam")});OutlinedTextField(country,{country=it},label={Text("Country code")});OutlinedTextField(buyout,{buyout=it},label={Text("Buyout clause USD")})}},confirmButton={TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){val id=store.createPlayer(name,dob,country,role);store.signPlayer(home.careerId,team!!.id,id,salary.toLongOrNull()?:0,duration.toIntOrNull()?:1,buyout.toLongOrNull())}}.onSuccess{create=false;name="";note="Player created and signed.";refresh()}.onFailure{error=it.message}}}){Text("CREATE & SIGN")}},dismissButton={TextButton(onClick={create=false}){Text("CANCEL")}})
 if(hire)AlertDialog(onDismissRequest={hire=false},title={Text("Hire staff")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){Text("Available fictional staff",color=Color(0xFFE34B4B),fontWeight=FontWeight.Bold);if(staffCandidates.isEmpty())Text("No free staff candidates available.",color=Color.LightGray);staffCandidates.forEach{candidate->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(candidate.name+" • "+candidate.specialization+" • "+(candidate.country?: "—"),color=Color.White,modifier=Modifier.weight(1f));TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.hireExistingStaff(home.careerId,candidate.id,team!!.id,staffSalary.toLongOrNull()?:0,staffSeasons.toIntOrNull()?:2)}}.onSuccess{hire=false;note=candidate.name+" hired.";refresh()}.onFailure{error=it.message}}}){Text("HIRE")}}};Divider();Text("Or create a new fictional staff member",color=Color.LightGray);OutlinedTextField(staffName,{staffName=it},label={Text("Name")});OutlinedTextField(staffRole,{staffRole=it},label={Text("HEAD_COACH / ASSISTANT_COACH / ANALYST / SCOUT / PERFORMANCE_COACH / TEAM_MANAGER")});OutlinedTextField(staffSalary,{staffSalary=it},label={Text("Annual salary USD")});OutlinedTextField(staffSeasons,{staffSeasons=it},label={Text("Contract seasons 1–6")})}},confirmButton={TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.hireStaff(home.careerId,staffName,staffRole,team!!.id,staffSalary.toLongOrNull()?:0,staffSeasons.toIntOrNull()?:2)}}.onSuccess{hire=false;staffName="";note="Staff hired.";refresh()}.onFailure{error=it.message}}}){Text("CREATE & HIRE")}},dismissButton={TextButton(onClick={hire=false}){Text("CANCEL")}})
 if(scrim)AlertDialog(onDismissRequest={scrim=false},title={Text("Schedule scrim")},text={Column{OutlinedTextField(opponent,{opponent=it},label={Text("Opponent")});OutlinedTextField(scrimGames,{scrimGames=it},label={Text("Games 1–10")});OutlinedTextField(scrimFocus,{scrimFocus=it},label={Text("Focus")})}},confirmButton={TextButton(onClick={scope.launch{runCatching{withContext(Dispatchers.IO){store.scrim(home.careerId,team!!.id,opponent,scrimGames.toIntOrNull()?:5,scrimFocus)}}.onSuccess{scrim=false;opponent="";note="Scrim scheduled.";refresh()}.onFailure{error=it.message}}}){Text("SCHEDULE")}},dismissButton={TextButton(onClick={scrim=false}){Text("CANCEL")}})
 if(retirementTarget!=null)AlertDialog(
  onDismissRequest={retirementTarget=null},
  title={Text("Retire player")},
  text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Retire ${retirementTarget!!.name} from this career. Age is calculated from the in-game date and verified birth date.")
   OutlinedTextField(retirementReason,{retirementReason=it},label={Text("Retirement reason")},modifier=Modifier.fillMaxWidth())
   Text("Post-retirement path",color=Color.LightGray)
   Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
    listOf("RETIRED","STAFF","MEDIA").forEach{path->FilterChip(selected=retirementPath==path,onClick={retirementPath=path},label={Text(path)})}
   }
  }},
  confirmButton={TextButton(enabled=retirementReason.isNotBlank(),onClick={
   val target=retirementTarget
   val teamId=team?.id
   if(target==null||teamId==null){error="Active team or player is unavailable."}
   else scope.launch{
    runCatching{withContext(Dispatchers.IO){store.retirePlayer(home.careerId,teamId,target.id,retirementReason.trim(),retirementPath)}}
     .onSuccess{note="${target.name} retired. Post-career path: $retirementPath.";retirementTarget=null;refresh()}
     .onFailure{error=it.message}
   }
  }){Text("CONFIRM RETIREMENT")}},
  dismissButton={TextButton(onClick={retirementTarget=null}){Text("CANCEL")}}
 )
}

@Composable
private fun LineupPicker(label:String,players:List<SquadPlayer>,selectedId:String?,onSelected:(String?)->Unit) {
 var expanded by remember(label){mutableStateOf(false)}
 val selected=players.firstOrNull{it.id==selectedId}
 Box(Modifier.fillMaxWidth()){
  OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){
   Text(label+" • "+(selected?.name?: "Select player"),modifier=Modifier.weight(1f))
  }
  DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
   players.forEach{player->
    DropdownMenuItem(text={Text(player.name+" • "+player.role)},onClick={onSelected(player.id);expanded=false})
   }
   if(selectedId!=null)DropdownMenuItem(text={Text("Clear selection")},onClick={onSelected(null);expanded=false})
  }
 }
}
