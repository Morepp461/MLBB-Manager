package com.morepp461.mlbbmanager
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.time.LocalDate
import java.time.Period
import java.util.UUID

data class SquadTeam(val id:String,val name:String,val type:String,val count:Int,val chemistry:Int)
data class SquadPlayer(val id:String,val name:String,val birthDate:String?,val age:Int?,val role:String,val overall:Int,val potential:Int,val fatigue:Int,val salary:Long?)
data class SquadStaff(val id:String,val name:String,val specialization:String,val team:String,val country:String?=null)
data class SquadLoan(val id:String,val player:String,val parentOrganization:String,val endsAt:Long)
data class SquadContractOffer(val id:String,val player:String,val salary:Long,val seasons:Int,val expiresAt:Long)
data class SquadLineupMember(val playerId:String,val playerName:String,val role:String,val type:String,val order:Int)
data class SquadScreenData(val teams:List<SquadTeam>,val selected:SquadTeam?,val roster:List<SquadPlayer>,val freeAgents:List<SquadPlayer>,val staff:List<SquadStaff>,val staffCandidates:List<SquadStaff>,val reports:List<String>,val market:List<SquadPlayer>,val loans:List<SquadLoan>,val lineup:List<SquadLineupMember>,val contractOffers:List<SquadContractOffer>)
data class SquadWarning(val count:Int,val missingRoles:List<String>,val sizeWarning:String?)

class PlayerManagementStore(context:Context):GameDatabase(context) {
 private val appContext=context.applicationContext
 init { Stage4Schema.ensure(writableDatabase) }
 private fun autosaveCareerIfRegistered(careerId:Long) {
  val registered=runCatching { readableDatabase.rawQuery("SELECT 1 FROM save_slots WHERE career_id=? AND archive_status='ACTIVE' LIMIT 1",arrayOf(careerId.toString())).use { it.moveToFirst() } }.getOrDefault(false)
  if(registered) runCatching { Stage7SystemsStore(appContext).use { it.createSaveSnapshot(careerId,true) } }
   .onFailure { android.util.Log.e("MLBBManager","Career autosave failed after a management transaction",it) }
 }
 private fun org(career:Long):String=readableDatabase.rawQuery("SELECT current_organization_id FROM career_context WHERE career_id=? AND employment_status='EMPLOYED'",arrayOf(career.toString())).use { c -> require(c.moveToFirst()&&!c.isNull(0)){"GM harus sedang bekerja di organisasi."};c.getString(0) }
 fun teams(career:Long):List<SquadTeam> {
  val result=mutableListOf<SquadTeam>();val orgId=org(career)
  readableDatabase.rawQuery("""SELECT t.id,t.name,t.team_type,(SELECT COUNT(*) FROM team_roster_memberships m WHERE m.team_id=t.id AND m.left_at IS NULL),COALESCE((SELECT score FROM team_chemistry ch WHERE ch.team_id=t.id),50) FROM teams t WHERE t.organization_id=? AND t.is_active=1 ORDER BY CASE t.team_type WHEN 'FIRST' THEN 0 ELSE 1 END""",arrayOf(orgId)).use { c -> while(c.moveToNext()) result+=SquadTeam(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4)) }
  return result
 }
 fun roster(team:String):List<SquadPlayer> {
  val result=mutableListOf<SquadPlayer>()
  readableDatabase.rawQuery("""SELECT p.id,p.display_name,p.birth_date,COALESCE(r.name,'Unassigned'),COALESCE((SELECT CAST(AVG(value) AS INTEGER) FROM player_attributes a WHERE a.player_id=p.id),50),COALESCE(dp.potential,70),COALESCE(dp.fatigue,0),(SELECT c.salary_usd FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' WHERE c.player_id=p.id AND c.ends_at>=? ORDER BY c.starts_at DESC LIMIT 1) FROM team_roster_memberships m JOIN players p ON p.id=m.player_id LEFT JOIN game_roles r ON r.id=p.primary_role_id LEFT JOIN player_development_profiles dp ON dp.player_id=p.id WHERE m.team_id=? AND m.left_at IS NULL ORDER BY p.display_name""",arrayOf(System.currentTimeMillis().toString(),team)).use { c -> while(c.moveToNext()) {
   val dob=if(c.isNull(2)) null else c.getString(2);val salary=if(c.isNull(7)) null else c.getLong(7)
   result+=SquadPlayer(c.getString(0),c.getString(1),dob,age(dob),c.getString(3),c.getInt(4),c.getInt(5),c.getInt(6),salary)
  } }
  return result
 }



 fun setSecondaryRole(career:Long,team:String,player:String,role:String,penalty:Int=15) {
  val orgId=org(career);val db=writableDatabase
  require(teamOrg(db,team,orgId)&&db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(team,player)).use{it.moveToFirst()}){"Pemain bukan anggota roster tim aktif."}
  require(role in listOf("exp","jungle","mid","gold","roam")&&penalty in 1..40){"Role sekunder atau penalti tidak valid."}
  val primary=db.rawQuery("SELECT primary_role_id FROM players WHERE id=?",arrayOf(player)).use{c->require(c.moveToFirst());if(c.isNull(0))null else c.getString(0)}
  require(primary!=role){"Role sekunder tidak boleh sama dengan role utama."}
  db.insertWithOnConflict("player_secondary_roles",null,ContentValues().apply{put("player_id",player);put("role_id",role);put("effectiveness_penalty",penalty)},SQLiteDatabase.CONFLICT_REPLACE)
  autosaveCareerIfRegistered(career)
 }
 fun secondaryRoles(player:String):List<String> {
  val result=mutableListOf<String>()
  readableDatabase.rawQuery("SELECT r.name FROM player_secondary_roles s JOIN game_roles r ON r.id=s.role_id WHERE s.player_id=? ORDER BY r.sort_order",arrayOf(player)).use{c->while(c.moveToNext())result+=c.getString(0)}
  return result
 }

 fun lineup(team:String):List<SquadLineupMember> {
  val result=mutableListOf<SquadLineupMember>()
  readableDatabase.rawQuery("""SELECT m.player_id,p.display_name,m.role_key,m.member_type,m.sort_order FROM team_lineup_members m JOIN players p ON p.id=m.player_id WHERE m.team_id=? ORDER BY CASE m.member_type WHEN 'STARTER' THEN 0 ELSE 1 END,m.sort_order""",arrayOf(team)).use{c->while(c.moveToNext())result+=SquadLineupMember(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4))}
  return result
 }
 fun saveLineup(career:Long,team:String,starters:Map<String,String>,substitutes:Map<String,String>) {
  val roles=listOf("exp","jungle","mid","gold","roam")
  require(teamOrg(writableDatabase,team,org(career))&&teamType(writableDatabase,team)=="FIRST"){"Lineup hanya dapat diatur untuk first team organisasi aktif."}
  require(starters.keys==roles.toSet()){"Starting five wajib mengisi kelima role."}
  require(substitutes.size<=5&&substitutes.keys.all{it in roles}){"Daftar substitute tidak valid."}
  val all=starters.values.toList()+substitutes.values.toList()
  require(all.size==all.toSet().size){"Satu pemain tidak boleh mengisi dua slot lineup."}
  val db=writableDatabase;val now=System.currentTimeMillis()
  all.forEach{player->
   require(db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(team,player)).use{it.moveToFirst()}){"Pemain lineup bukan anggota roster aktif."}
  }
  (starters+substitutes).forEach{(role,player)->
   val primary=db.rawQuery("SELECT primary_role_id FROM players WHERE id=?",arrayOf(player)).use{c->require(c.moveToFirst()){"Pemain lineup tidak ditemukan."};if(c.isNull(0))null else c.getString(0)}
   val allowed=primary==role||db.rawQuery("SELECT 1 FROM player_secondary_roles WHERE player_id=? AND role_id=?",arrayOf(player,role)).use{it.moveToFirst()}
   require(allowed){"Pemain tidak memiliki role $role sebagai role utama atau sekunder."}
  }
  db.beginTransaction()
  try{
   db.delete("team_lineup_members","team_id=?",arrayOf(team))
   starters.forEach{(role,player)->db.insertOrThrow("team_lineup_members",null,ContentValues().apply{put("team_id",team);put("player_id",player);put("role_key",role);put("member_type","STARTER");put("sort_order",roles.indexOf(role)+1);put("updated_at",now)})}
   substitutes.forEach{(role,player)->db.insertOrThrow("team_lineup_members",null,ContentValues().apply{put("team_id",team);put("player_id",player);put("role_key",role);put("member_type","SUBSTITUTE");put("sort_order",roles.indexOf(role)+1);put("updated_at",now)})}
   db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }

 fun externalPlayers(career:Long):List<SquadPlayer> {
  val orgId=org(career);val result=mutableListOf<SquadPlayer>();val now=System.currentTimeMillis()
  readableDatabase.rawQuery("""SELECT p.id,p.display_name,p.birth_date,COALESCE(r.name,'Unassigned'),COALESCE((SELECT CAST(AVG(value) AS INTEGER) FROM player_attributes a WHERE a.player_id=p.id),50),COALESCE(dp.potential,70),COALESCE(dp.fatigue,0),c.salary_usd FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' JOIN players p ON p.id=c.player_id LEFT JOIN game_roles r ON r.id=p.primary_role_id LEFT JOIN player_development_profiles dp ON dp.player_id=p.id WHERE c.organization_id<>? AND c.ends_at>=? AND EXISTS(SELECT 1 FROM team_roster_memberships m WHERE m.player_id=p.id AND m.left_at IS NULL) AND NOT EXISTS(SELECT 1 FROM loans l WHERE l.player_id=p.id AND l.returned_at IS NULL AND l.ends_at>=?) ORDER BY p.display_name LIMIT 200""",arrayOf(orgId,now.toString(),now.toString())).use{c->while(c.moveToNext()){val dob=if(c.isNull(2))null else c.getString(2);result+=SquadPlayer(c.getString(0),c.getString(1),dob,age(dob),c.getString(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getLong(7))}}
  return result
 }
 fun activeLoans(career:Long):List<SquadLoan> {
  val orgId=org(career);val result=mutableListOf<SquadLoan>()
  readableDatabase.rawQuery("""SELECT l.id,p.display_name,l.parent_organization_id,l.ends_at FROM loans l JOIN players p ON p.id=l.player_id WHERE l.loan_organization_id=? AND l.returned_at IS NULL AND EXISTS(SELECT 1 FROM team_roster_memberships m WHERE m.player_id=l.player_id AND m.left_at IS NULL AND m.membership_type='LOAN') ORDER BY l.ends_at""",arrayOf(orgId)).use{c->while(c.moveToNext())result+=SquadLoan(c.getString(0),c.getString(1),c.getString(2),c.getLong(3))}
  return result
 }
 fun renewPlayerContract(career:Long,player:String,salary:Long,seasons:Int,buyout:Long?=null) {
  require(salary>=0&&(if(NativeBridge.isAvailable) NativeBridge.validateContractSeasons(seasons) else seasons in 1..6)&&(buyout==null||buyout>=0)){"Term perpanjangan kontrak tidak valid."}
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis();db.beginTransaction()
  try {
   val old=db.rawQuery("""SELECT c.id FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' JOIN team_roster_memberships m ON m.player_id=c.player_id AND m.left_at IS NULL JOIN teams t ON t.id=m.team_id AND t.organization_id=c.organization_id WHERE c.player_id=? AND c.organization_id=? AND c.ends_at>=? LIMIT 1""",arrayOf(player,orgId,now.toString())).use{c->require(c.moveToFirst()){"Pemain tidak memiliki kontrak aktif pada roster organisasi ini."};c.getString(0)}
   db.execSQL("UPDATE player_contract_terms SET status='TERMINATED' WHERE contract_id=?",arrayOf(old))
   val id="contract:"+UUID.randomUUID()
   db.insertOrThrow("contracts",null,ContentValues().apply{put("id",id);put("player_id",player);put("organization_id",orgId);put("starts_at",now);put("ends_at",now+seasons*365L*86400000L);put("salary_usd",salary);if(buyout==null)putNull("buyout_usd")else put("buyout_usd",buyout)})
   db.insertOrThrow("player_contract_terms",null,ContentValues().apply{put("contract_id",id);put("contract_seasons",seasons);put("status","ACTIVE");put("signed_at",now)})
   db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun rejectPlayerContractOffer(career:Long,offer:String) {
  val orgId=org(career);val now=System.currentTimeMillis()
  require(writableDatabase.update("player_contract_negotiations",ContentValues().apply{put("status","REJECTED")},"id=? AND career_id=? AND organization_id=? AND status='PENDING' AND expires_at>=?",arrayOf(offer,career.toString(),orgId,now.toString()))==1){"Offer tidak ditemukan, kedaluwarsa, atau bukan milik career aktif."}
  autosaveCareerIfRegistered(career)
 }

 fun availablePlayers():List<SquadPlayer> {
  val result=mutableListOf<SquadPlayer>()
  readableDatabase.rawQuery("""SELECT p.id,p.display_name,p.birth_date,COALESCE(r.name,'Unassigned'),COALESCE((SELECT CAST(AVG(value) AS INTEGER) FROM player_attributes a WHERE a.player_id=p.id),50),COALESCE(dp.potential,70),COALESCE(dp.fatigue,0) FROM players p LEFT JOIN game_roles r ON r.id=p.primary_role_id LEFT JOIN player_development_profiles dp ON dp.player_id=p.id WHERE p.is_active=1 AND NOT EXISTS(SELECT 1 FROM team_roster_memberships m WHERE m.player_id=p.id AND m.left_at IS NULL) AND NOT EXISTS(SELECT 1 FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' WHERE c.player_id=p.id AND c.ends_at>=?) ORDER BY p.display_name LIMIT 300""",arrayOf(System.currentTimeMillis().toString())).use { c -> while(c.moveToNext()) {
   val dob=if(c.isNull(2)) null else c.getString(2)
   result+=SquadPlayer(c.getString(0),c.getString(1),dob,age(dob),c.getString(3),c.getInt(4),c.getInt(5),c.getInt(6),null)
  } }
  return result
 }
 fun createPlayer(name:String,dob:String,country:String,role:String,potential:Int=70):String {
  require(name.trim().length in 2..80 && potential in 1..100){"Nama atau potential tidak valid."}
  val date=runCatching{LocalDate.parse(dob)}.getOrElse{throw IllegalArgumentException("Tanggal lahir wajib YYYY-MM-DD.")}
  require(!date.isAfter(LocalDate.now())){"Tanggal lahir tidak boleh di masa depan."}
  val db=writableDatabase;val id="player:"+UUID.randomUUID();val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   db.insertOrThrow("players",null,ContentValues().apply{put("id",id);put("display_name",name.trim());put("birth_date",dob);put("nationality_country_id",country);put("primary_role_id",role);put("is_active",1);put("is_fictional",1)})
   listOf("micro","execution","reaction","precision","map_awareness","rotation","decision_making","objective_reading","communication","coordination","adaptability","composure","consistency","confidence","discipline").forEach { key -> db.insertOrThrow("player_attributes",null,ContentValues().apply{put("player_id",id);put("attribute_key",key);put("value",50)}) }
   db.insertOrThrow("player_development_profiles",null,ContentValues().apply{put("player_id",id);put("potential",potential);put("updated_at",now)})
   db.setTransactionSuccessful()
  } finally { db.endTransaction() }
  return id
 }
 fun signPlayer(career:Long,team:String,player:String,salary:Long,seasons:Int,buyout:Long?=null) {
  require(salary>=0&&seasons in 1..6&&(buyout==null||buyout>=0)){"Term kontrak tidak valid."}
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   require(teamOrg(db,team,orgId)){"Tim bukan milik organisasi aktif."};require(rosterCount(db,team)<10){"Roster maksimum 10 pemain."}
   val kind=db.rawQuery("SELECT team_type FROM teams WHERE id=?",arrayOf(team)).use{it.moveToFirst();it.getString(0)}
   val dob=db.rawQuery("SELECT birth_date FROM players WHERE id=? AND is_active=1",arrayOf(player)).use{c->require(c.moveToFirst()){"Pemain tidak ditemukan."};if(c.isNull(0)) null else c.getString(0)}
   if(kind=="ACADEMY") { val playerAge=age(dob); require(playerAge!=null && (if(NativeBridge.isAvailable) NativeBridge.validateAcademyAge(playerAge) else playerAge in 13..19)){"Pemain akademi wajib berusia 13–19 tahun."} }
   require(!activeMembership(db,player)){"Pemain sudah berada di roster lain."}
   require(!activeContract(db,player,now)){"Pemain masih terikat kontrak; gunakan transfer atau loan."}
   val cid="contract:"+UUID.randomUUID()
   db.insertOrThrow("contracts",null,ContentValues().apply{put("id",cid);put("player_id",player);put("organization_id",orgId);put("starts_at",now);put("ends_at",now+seasons*365L*86400000L);put("salary_usd",salary);if(buyout==null)putNull("buyout_usd")else put("buyout_usd",buyout)})
   db.insertOrThrow("player_contract_terms",null,ContentValues().apply{put("contract_id",cid);put("contract_seasons",seasons);put("status","ACTIVE");put("signed_at",now)})
   membership(db,team,player,now,"PERMANENT","SIGNING");db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun promote(career:Long,player:String,firstTeam:String) {
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   require(teamOrg(db,firstTeam,orgId)&&teamType(db,firstTeam)=="FIRST"){"First team tujuan tidak valid."}
   val source=db.rawQuery("""SELECT m.team_id,p.birth_date FROM team_roster_memberships m JOIN players p ON p.id=m.player_id WHERE m.player_id=? AND m.left_at IS NULL""",arrayOf(player)).use{c->require(c.moveToFirst()){"Pemain tidak ada di roster."};c.getString(0) to if(c.isNull(1)) null else c.getString(1)}
   require(teamType(db,source.first)=="ACADEMY"&&teamOrg(db,source.first,orgId)){"Pemain bukan anggota akademi organisasi."}
   require(age(source.second)!=null && (if(NativeBridge.isAvailable) NativeBridge.validatePromotionAge(age(source.second)!!) else age(source.second)!!>=16)){"Promosi hanya boleh mulai usia 16 tahun."}
   require(rosterCount(db,firstTeam)<10){"First team maksimum 10 pemain."}
   db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(now,source.first,player));db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND team_id=? AND is_active=1",arrayOf(now,player,source.first))
   membership(db,firstTeam,player,now,"PERMANENT","ACADEMY_PROMOTION");db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun release(career:Long,team:String,player:String) {
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  require(teamOrg(db,team,orgId)){"Tim tidak valid."}
  db.beginTransaction()
  try {
   require(db.rawQuery("SELECT membership_type FROM team_roster_memberships WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(team,player)).use{c->require(c.moveToFirst()){"Pemain tidak ada di roster."};c.getString(0)}=="PERMANENT"){"Pemain pinjaman harus dikembalikan ke parent club, bukan dilepas."}
   require(db.update("team_roster_memberships",ContentValues().apply{put("left_at",now)},"team_id=? AND player_id=? AND left_at IS NULL",arrayOf(team,player))==1){"Pemain tidak ada di roster."};db.delete("team_lineup_members","team_id=? AND player_id=?",arrayOf(team,player));db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND team_id=? AND is_active=1",arrayOf(now,player,team))
   db.execSQL("UPDATE player_contract_terms SET status='TERMINATED' WHERE contract_id IN (SELECT id FROM contracts WHERE player_id=? AND organization_id=? AND ends_at>=?)",arrayOf(player,orgId,now.toString()))
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }

 fun offerPlayerContract(career:Long,player:String,salary:Long,seasons:Int,buyout:Long?=null):String {
  require(salary>=0&&(if(NativeBridge.isAvailable) NativeBridge.validateContractSeasons(seasons) else seasons in 1..6)&&(buyout==null||buyout>=0)){"Offer kontrak tidak valid."}
  val orgId=org(career);val id="contract-offer:"+UUID.randomUUID();val now=System.currentTimeMillis()
  writableDatabase.insertOrThrow("player_contract_negotiations",null,ContentValues().apply{put("id",id);put("career_id",career);put("player_id",player);put("organization_id",orgId);put("salary_usd",salary);put("contract_seasons",seasons);if(buyout==null)putNull("buyout_usd")else put("buyout_usd",buyout);put("status","PENDING");put("created_at",now);put("expires_at",now+7L*86400000L)})
  autosaveCareerIfRegistered(career)
  return id
 }
 fun contractOffers(career:Long):List<SquadContractOffer> {
  val orgId=org(career);val now=System.currentTimeMillis();val db=writableDatabase
  db.execSQL("UPDATE player_contract_negotiations SET status='EXPIRED' WHERE career_id=? AND organization_id=? AND status='PENDING' AND expires_at<?",arrayOf(career,orgId,now))
  val result=mutableListOf<SquadContractOffer>()
  db.rawQuery("""SELECT n.id,p.display_name,n.salary_usd,n.contract_seasons,n.expires_at FROM player_contract_negotiations n JOIN players p ON p.id=n.player_id WHERE n.career_id=? AND n.organization_id=? AND n.status='PENDING' ORDER BY n.created_at DESC""",arrayOf(career.toString(),orgId)).use{c->while(c.moveToNext())result+=SquadContractOffer(c.getString(0),c.getString(1),c.getLong(2),c.getInt(3),c.getLong(4))}
  return result
 }
 fun acceptPlayerContractOffer(career:Long,offer:String,team:String) {
  val db=writableDatabase;val now=System.currentTimeMillis();db.beginTransaction()
  try {
   val row=db.rawQuery("SELECT career_id,player_id,organization_id,salary_usd,contract_seasons,buyout_usd,expires_at,status FROM player_contract_negotiations WHERE id=?",arrayOf(offer)).use{c->
    require(c.moveToFirst()&&c.getLong(6)>=now&&c.getString(7)=="PENDING"){"Offer tidak aktif atau kedaluwarsa."}
    arrayOf(c.getLong(0).toString(),c.getString(1),c.getString(2),c.getLong(3).toString(),c.getInt(4).toString(),if(c.isNull(5))"" else c.getLong(5).toString())
   }
   val offerCareer=row[0].toLong();require(offerCareer==career && org(career)==row[2]&&teamOrg(db,team,row[2])&&rosterCount(db,team)<10){"Tim atau organisasi kontrak tidak valid."}
   require(!activeMembership(db,row[1])&&!activeContract(db,row[1],now)){"Pemain masih terikat dengan tim atau kontrak lain."}
   if(teamType(db,team)=="ACADEMY"){val dob=db.rawQuery("SELECT birth_date FROM players WHERE id=?",arrayOf(row[1])).use{c->require(c.moveToFirst());if(c.isNull(0))null else c.getString(0)};require(age(dob)?.let{it in 13..19}==true){"Pemain akademi wajib berusia 13–19 tahun."}}
   val cid="contract:"+UUID.randomUUID()
   db.insertOrThrow("contracts",null,ContentValues().apply{put("id",cid);put("player_id",row[1]);put("organization_id",row[2]);put("starts_at",now);put("ends_at",now+row[4].toInt()*365L*86400000L);put("salary_usd",row[3].toLong());if(row[5].isBlank())putNull("buyout_usd")else put("buyout_usd",row[5].toLong())})
   db.insertOrThrow("player_contract_terms",null,ContentValues().apply{put("contract_id",cid);put("contract_seasons",row[4].toInt());put("status","ACTIVE");put("signed_at",now)})
   membership(db,team,row[1],now,"PERMANENT","CONTRACT_NEGOTIATION")
   db.update("player_contract_negotiations",ContentValues().apply{put("status","ACCEPTED")},"id=?",arrayOf(offer));db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun transferPlayer(career:Long,player:String,team:String,fee:Long,salary:Long,seasons:Int,buyout:Long?=null) {
  require(fee>=0&&salary>=0&&(if(NativeBridge.isAvailable) NativeBridge.validateContractSeasons(seasons) else seasons in 1..6)&&(buyout==null||buyout>=0)){"Term transfer tidak valid."}
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis();db.beginTransaction()
  try {
   require(teamOrg(db,team,orgId)&&teamType(db,team)=="FIRST"&&rosterCount(db,team)<10){"First team tidak valid atau roster penuh."}
   val source=db.rawQuery("""SELECT c.organization_id,m.team_id,m.membership_type FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' JOIN team_roster_memberships m ON m.player_id=c.player_id AND m.left_at IS NULL JOIN teams source_team ON source_team.id=m.team_id AND source_team.organization_id=c.organization_id WHERE c.player_id=? AND c.ends_at>=? ORDER BY c.starts_at DESC LIMIT 1""",arrayOf(player,now.toString())).use{c->require(c.moveToFirst()){"Pemain tidak memiliki kontrak aktif."};Triple(c.getString(0),c.getString(1),c.getString(2))}
   require(source.first!=orgId){"Pemain sudah menjadi bagian organisasi ini."}
   require(source.third=="PERMANENT"&&!db.rawQuery("SELECT 1 FROM loans WHERE player_id=? AND returned_at IS NULL AND ends_at>=?",arrayOf(player,now.toString())).use{it.moveToFirst()}){"Pemain masih berstatus loan; kembalikan ke parent club sebelum transfer."}
   db.execSQL("UPDATE player_contract_terms SET status='TERMINATED' WHERE contract_id IN (SELECT id FROM contracts WHERE player_id=? AND organization_id=?)",arrayOf(player,source.first))
   db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(now,source.second,player));db.delete("team_lineup_members","team_id=? AND player_id=?",arrayOf(source.second,player));db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND team_id=? AND is_active=1",arrayOf(now,player,source.second))
   db.insertOrThrow("transfers",null,ContentValues().apply{put("id","transfer:"+UUID.randomUUID());put("player_id",player);put("from_organization_id",source.first);put("to_organization_id",orgId);put("fee_usd",fee);put("completed_at",now)})
   val cid="contract:"+UUID.randomUUID()
   db.insertOrThrow("contracts",null,ContentValues().apply{put("id",cid);put("player_id",player);put("organization_id",orgId);put("starts_at",now);put("ends_at",now+seasons*365L*86400000L);put("salary_usd",salary);if(buyout==null)putNull("buyout_usd")else put("buyout_usd",buyout)})
   db.insertOrThrow("player_contract_terms",null,ContentValues().apply{put("contract_id",cid);put("contract_seasons",seasons);put("status","ACTIVE");put("signed_at",now)})
   membership(db,team,player,now,"PERMANENT","TRANSFER_IN");db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun loanPlayer(career:Long,player:String,team:String,fee:Long,wageShare:Int,seasons:Int,option:Long?=null) {
  require(fee>=0&&wageShare in 0..100&&(if(NativeBridge.isAvailable) NativeBridge.validateContractSeasons(seasons) else seasons in 1..6)&&(option==null||option>=0)){"Term loan tidak valid."}
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis();db.beginTransaction()
  try {
   require(teamOrg(db,team,orgId)&&teamType(db,team)=="FIRST"&&rosterCount(db,team)<10){"First team tidak valid atau roster penuh."}
   val source=db.rawQuery("""SELECT c.organization_id,m.team_id,c.ends_at,m.membership_type FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' JOIN team_roster_memberships m ON m.player_id=c.player_id AND m.left_at IS NULL JOIN teams source_team ON source_team.id=m.team_id AND source_team.organization_id=c.organization_id WHERE c.player_id=? AND c.ends_at>=? ORDER BY c.starts_at DESC LIMIT 1""",arrayOf(player,now.toString())).use{c->require(c.moveToFirst()){"Pemain tidak memiliki parent club aktif."};Triple(c.getString(0),c.getString(1),c.getLong(2)) to c.getString(3)}
   require(source.first.first!=orgId && source.second=="PERMANENT"){"Pemain sudah berada di organisasi ini."}
   require(now+seasons*365L*86400000L<=source.first.third){"Durasi loan tidak boleh melewati sisa kontrak parent club."}
   require(!db.rawQuery("SELECT 1 FROM loans WHERE player_id=? AND returned_at IS NULL AND ends_at>=?",arrayOf(player,now.toString())).use{it.moveToFirst()}){"Loan aktif sudah ada."}
   db.insertOrThrow("loans",null,ContentValues().apply{put("id","loan:"+UUID.randomUUID());put("player_id",player);put("parent_organization_id",source.first.first);put("loan_organization_id",orgId);put("starts_at",now);put("ends_at",now+seasons*365L*86400000L);put("fee_usd",fee);put("wage_share_percent",wageShare.toDouble());if(option==null)putNull("option_to_buy_usd")else put("option_to_buy_usd",option)})
   db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(now,source.first.second,player));db.delete("team_lineup_members","team_id=? AND player_id=?",arrayOf(source.first.second,player));db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND team_id=? AND is_active=1",arrayOf(now,player,source.first.second))
   membership(db,team,player,now,"LOAN","LOAN_IN");db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun returnLoan(career:Long,loanId:String) {
  val db=writableDatabase;val now=System.currentTimeMillis();db.beginTransaction()
  try {
   val row=db.rawQuery("SELECT player_id,parent_organization_id,loan_organization_id FROM loans WHERE id=? AND returned_at IS NULL",arrayOf(loanId)).use{c->require(c.moveToFirst()){"Loan tidak ditemukan atau sudah berakhir."};Triple(c.getString(0),c.getString(1),c.getString(2))};require(org(career)==row.third){"Loan bukan milik organisasi karier aktif."}
   val parentTeam=db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1 LIMIT 1",arrayOf(row.second)).use{c->require(c.moveToFirst()){"Parent club tidak memiliki first team."};c.getString(0)}
   require(rosterCount(db,parentTeam)<10){"Roster parent club penuh; loan belum dapat dikembalikan."}
   val loanTeam=db.rawQuery("SELECT m.team_id FROM team_roster_memberships m JOIN teams t ON t.id=m.team_id WHERE m.player_id=? AND m.membership_type='LOAN' AND m.left_at IS NULL AND t.organization_id=?",arrayOf(row.first,row.third)).use{c->require(c.moveToFirst()){"Pemain tidak berada pada roster loan aktif."};c.getString(0)}
   db.execSQL("UPDATE team_roster_memberships SET left_at=? WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(now,loanTeam,row.first));db.delete("team_lineup_members","team_id=? AND player_id=?",arrayOf(loanTeam,row.first));db.execSQL("UPDATE player_training_plans SET is_active=0,updated_at=? WHERE player_id=? AND team_id=? AND is_active=1",arrayOf(now,row.first,loanTeam))
   db.execSQL("UPDATE loans SET returned_at=? WHERE id=? AND returned_at IS NULL",arrayOf(now,loanId))
   membership(db,parentTeam,row.first,now,"PERMANENT","LOAN_RETURN");db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }


 fun availableStaff():List<SquadStaff> {
  val result=mutableListOf<SquadStaff>();val now=System.currentTimeMillis()
  readableDatabase.rawQuery("""SELECT s.id,s.display_name,s.specialization,s.country_id FROM staff s
   WHERE s.is_fictional=1
   AND NOT EXISTS(SELECT 1 FROM team_staff ts WHERE ts.staff_id=s.id AND ts.ends_at IS NULL)
   AND NOT EXISTS(SELECT 1 FROM staff_contract_terms ct WHERE ct.staff_id=s.id AND ct.terminated_at IS NULL AND ct.ends_at>=?)
   ORDER BY s.country_id,s.display_name LIMIT 300""",arrayOf(now.toString())).use{c->while(c.moveToNext())result+=SquadStaff(c.getString(0),c.getString(1),c.getString(2),"Free Agent",if(c.isNull(3))null else c.getString(3))}
  return result
 }
 fun hireExistingStaff(career:Long,staffId:String,team:String,salary:Long=0,seasons:Int=2) {
  require(salary>=0&&seasons in 1..6){"Term staf tidak valid."}
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   require(teamOrg(db,team,orgId)){"Tim tidak valid."}
   val specialization=db.rawQuery("""SELECT s.specialization FROM staff s WHERE s.id=? AND s.is_fictional=1
    AND NOT EXISTS(SELECT 1 FROM team_staff ts WHERE ts.staff_id=s.id AND ts.ends_at IS NULL)
    AND NOT EXISTS(SELECT 1 FROM staff_contract_terms ct WHERE ct.staff_id=s.id AND ct.terminated_at IS NULL AND ct.ends_at>=?)""",arrayOf(staffId,now.toString())).use{c->require(c.moveToFirst()){"Kandidat staf tidak tersedia atau sudah direkrut."};c.getString(0)}
   listOf("game_knowledge","communication","leadership","development","analysis").forEach{key->
    db.insertWithOnConflict("staff_attributes",null,ContentValues().apply{put("staff_id",staffId);put("attribute_key",key);put("value",50)},android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE)
   }
   db.insertOrThrow("staff_contract_terms",null,ContentValues().apply{put("id","staff-contract:"+UUID.randomUUID());put("staff_id",staffId);put("organization_id",orgId);put("salary_usd",salary);put("contract_seasons",seasons);put("workload",50);put("performance",50);put("starts_at",now);put("ends_at",now+seasons*365L*86400000L)})
   db.insertOrThrow("team_staff",null,ContentValues().apply{put("team_id",team);put("staff_id",staffId);put("role",specialization);put("starts_at",now)})
   db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun hireStaff(career:Long,name:String,specialization:String,team:String,salary:Long=0,seasons:Int=2) {
  require(name.trim().length in 2..80&&salary>=0&&seasons in 1..6){"Data staf tidak valid."}
  require(specialization in listOf("HEAD_COACH","ASSISTANT_COACH","ANALYST","SCOUT","PERFORMANCE_COACH","TEAM_MANAGER")){"Spesialisasi staf tidak dikenal."}
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   require(teamOrg(db,team,orgId)){"Tim tidak valid."}
   val id="staff:"+UUID.randomUUID()
   db.insertOrThrow("staff",null,ContentValues().apply{put("id",id);put("display_name",name.trim());put("specialization",specialization);put("is_fictional",1)})
   listOf("game_knowledge","communication","leadership","development","analysis").forEach{key->db.insertOrThrow("staff_attributes",null,ContentValues().apply{put("staff_id",id);put("attribute_key",key);put("value",50)})}
   db.insertOrThrow("staff_contract_terms",null,ContentValues().apply{put("id","staff-contract:"+UUID.randomUUID());put("staff_id",id);put("organization_id",orgId);put("salary_usd",salary);put("contract_seasons",seasons);put("workload",50);put("performance",50);put("starts_at",now);put("ends_at",now+seasons*365L*86400000L)})
   db.insertOrThrow("team_staff",null,ContentValues().apply{put("team_id",team);put("staff_id",id);put("role",specialization);put("starts_at",now)})
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun staff(career:Long):List<SquadStaff> {
  val result=mutableListOf<SquadStaff>();val orgId=org(career)
  readableDatabase.rawQuery("""SELECT s.id,s.display_name,s.specialization,t.name,s.country_id FROM staff s JOIN team_staff ts ON ts.staff_id=s.id AND ts.ends_at IS NULL JOIN teams t ON t.id=ts.team_id JOIN staff_contract_terms ct ON ct.staff_id=s.id AND ct.organization_id=t.organization_id AND ct.terminated_at IS NULL AND ct.ends_at>=? WHERE t.organization_id=? ORDER BY t.team_type,s.display_name""",arrayOf(System.currentTimeMillis().toString(),orgId)).use{c->while(c.moveToNext())result+=SquadStaff(c.getString(0),c.getString(1),c.getString(2),c.getString(3),if(c.isNull(4))null else c.getString(4))}
  return result
 }
 fun reassignStaff(career:Long,staffId:String,team:String) {
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   require(teamOrg(db,team,orgId)){"Tim tujuan bukan milik organisasi aktif."}
   val specialization=db.rawQuery("""SELECT s.specialization FROM staff s JOIN staff_contract_terms c ON c.staff_id=s.id AND c.organization_id=? AND c.terminated_at IS NULL AND c.ends_at>=? WHERE s.id=? ORDER BY c.starts_at DESC LIMIT 1""",arrayOf(orgId,now.toString(),staffId)).use{c->require(c.moveToFirst()){"Staf tidak memiliki kontrak aktif di organisasi ini."};c.getString(0)}
   db.execSQL("UPDATE team_staff SET ends_at=? WHERE staff_id=? AND ends_at IS NULL AND team_id IN (SELECT id FROM teams WHERE organization_id=?)",arrayOf(now,staffId,orgId))
   db.insertOrThrow("team_staff",null,ContentValues().apply{put("team_id",team);put("staff_id",staffId);put("role",specialization);put("starts_at",now)})
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun releaseStaff(career:Long,staffId:String) {
  val orgId=org(career);val db=writableDatabase;val now=System.currentTimeMillis()
  db.beginTransaction()
  try {
   val exists=db.rawQuery("SELECT 1 FROM staff_contract_terms WHERE staff_id=? AND organization_id=? AND terminated_at IS NULL AND ends_at>=? LIMIT 1",arrayOf(staffId,orgId,now.toString())).use{it.moveToFirst()}
   require(exists){"Staf tidak memiliki kontrak aktif di organisasi ini."}
   db.execSQL("UPDATE team_staff SET ends_at=? WHERE staff_id=? AND ends_at IS NULL AND team_id IN (SELECT id FROM teams WHERE organization_id=?)",arrayOf(now,staffId,orgId))
   db.execSQL("UPDATE staff_contract_terms SET terminated_at=? WHERE staff_id=? AND organization_id=? AND terminated_at IS NULL",arrayOf(now,staffId,orgId))
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun scout(career:Long,player:String):String {
  org(career);val db=writableDatabase
  val pot=db.rawQuery("SELECT potential FROM player_development_profiles WHERE player_id=?",arrayOf(player)).use{c->require(c.moveToFirst()){"Profil pemain tidak ditemukan."};c.getInt(0)}
  val id="scout:"+UUID.randomUUID();val margin=if(NativeBridge.isAvailable) NativeBridge.scoutingUncertainty(55) else 10
  db.insertOrThrow("scouting_reports",null,ContentValues().apply{put("id",id);put("career_id",career);put("player_id",player);putNull("scout_staff_id");put("potential_min",(pot-margin).coerceAtLeast(1));put("potential_max",(pot+margin).coerceAtMost(100));put("confidence",55);put("notes","Estimasi scouting; bukan potential pasti.");put("created_at",System.currentTimeMillis())})
  autosaveCareerIfRegistered(career)
  return id
 }
 fun training(career:Long,team:String,player:String,focus:String="micro",intensity:String="NORMAL"):Int {
  val orgId=org(career);val db=writableDatabase;require(teamOrg(db,team,orgId)){"Tim tidak valid."}
  require(focus in ATTRIBUTE_KEYS&&intensity in listOf("LOW","NORMAL","HIGH")){"Program latihan tidak valid."}
  require(db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(team,player)).use{it.moveToFirst()}){"Pemain bukan anggota tim."}
  val now=System.currentTimeMillis();val plan="plan:"+UUID.randomUUID()
  var gain=0
  db.beginTransaction()
  try {
   db.execSQL("UPDATE player_training_plans SET is_active=0 WHERE player_id=? AND is_active=1",arrayOf(player))
   db.insertOrThrow("player_training_plans",null,ContentValues().apply{put("id",plan);put("player_id",player);put("team_id",team);put("focus_key",focus);put("intensity",intensity);put("is_active",1);put("starts_at",now);put("updated_at",now)})
   val values=db.rawQuery("SELECT a.value,dp.potential,dp.fatigue FROM player_attributes a JOIN player_development_profiles dp ON dp.player_id=a.player_id WHERE a.player_id=? AND a.attribute_key=?",arrayOf(player,focus)).use{c->require(c.moveToFirst()){"Atribut pemain tidak ditemukan."};Triple(c.getInt(0),c.getInt(1),c.getInt(2))}
   gain=if(NativeBridge.isAvailable) NativeBridge.trainingGain(values.first,values.second,values.third) else if(values.first<values.second&&values.third<85)1 else 0
   val fatigue=if(NativeBridge.isAvailable) NativeBridge.trainingFatigueDelta(when(intensity){"LOW"->0;"HIGH"->2;else->1}) else when(intensity){"LOW"->3;"HIGH"->12;else->7}
   if(gain>0)db.execSQL("UPDATE player_attributes SET value=MIN(100,value+1) WHERE player_id=? AND attribute_key=?",arrayOf(player,focus))
   db.execSQL("UPDATE player_development_profiles SET fatigue=MIN(100,fatigue+?),updated_at=? WHERE player_id=?",arrayOf(fatigue,now,player))
   db.insertOrThrow("player_training_sessions",null,ContentValues().apply{put("id","session:"+UUID.randomUUID());put("plan_id",plan);put("player_id",player);put("focus_key",focus);put("intensity",intensity);put("attribute_delta",gain);put("fatigue_delta",fatigue);put("outcome",if(gain>0)"IMPROVED" else "MAINTAINED");put("occurred_at",now)})
   db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
  return gain
 }
 fun recover(career:Long,team:String,player:String){
  val orgId=org(career);val db=writableDatabase
  require(teamOrg(db,team,orgId) && db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE team_id=? AND player_id=? AND left_at IS NULL",arrayOf(team,player)).use{it.moveToFirst()}){"Pemain bukan anggota roster organisasi aktif."}
  val fatigue=if(NativeBridge.isAvailable) NativeBridge.recoveryFatigueDelta() else 15
  db.execSQL("UPDATE player_development_profiles SET fatigue=MAX(0,fatigue-?),burnout=MAX(0,burnout-2),updated_at=? WHERE player_id=?",arrayOf(fatigue,System.currentTimeMillis(),player))
  autosaveCareerIfRegistered(career)
 }
 fun cancelScrim(career:Long,id:String) {
  val orgId=org(career);val db=writableDatabase
  val changed=db.update("scrim_sessions",ContentValues().apply{put("status","CANCELLED")},"id=? AND career_id=? AND status='PLANNED' AND team_id IN (SELECT id FROM teams WHERE organization_id=?)",arrayOf(id,career.toString(),orgId))
  require(changed==1){"Scrim tidak ditemukan atau tidak dapat dibatalkan."}
  autosaveCareerIfRegistered(career)
 }
 fun scrim(career:Long,team:String,opponent:String,games:Int,focus:String="GENERAL") {
  val orgId=org(career);require(teamOrg(writableDatabase,team,orgId)){"Tim tidak valid."}
  require(opponent.trim().length in 2..100&&games in 1..10&&focus in listOf("GENERAL","MECHANICS","MACRO","TEAMFIGHT","OBJECTIVES")){"Detail scrim tidak valid."}
  writableDatabase.insertOrThrow("scrim_sessions",null,ContentValues().apply{put("id","scrim:"+UUID.randomUUID());put("career_id",career);put("team_id",team);put("opponent_name",opponent.trim());put("game_count",games);put("focus_key",focus);put("scheduled_at",System.currentTimeMillis()+86400000L);put("status","PLANNED");put("created_at",System.currentTimeMillis())})
  autosaveCareerIfRegistered(career)
 }
 fun finishScrim(career:Long,id:String,result:String="WIN") {
  require(result in listOf("WIN","DRAW","LOSS")){"Hasil scrim tidak valid."}
  val db=writableDatabase;val now=System.currentTimeMillis();db.beginTransaction()
  try{
   val orgId=org(career)
   val team=db.rawQuery("SELECT s.team_id FROM scrim_sessions s JOIN teams t ON t.id=s.team_id WHERE s.id=? AND s.career_id=? AND s.status='PLANNED' AND t.organization_id=?",arrayOf(id,career.toString(),orgId)).use{c->require(c.moveToFirst()){"Scrim tidak ditemukan atau bukan milik career aktif."};c.getString(0)}
   db.update("scrim_sessions",ContentValues().apply{put("status","COMPLETED");put("result",result)},"id=? AND status='PLANNED'",arrayOf(id))
   val chemistryDelta=if(NativeBridge.isAvailable) NativeBridge.scrimChemistryDelta(when(result){"WIN"->0;"DRAW"->1;else->2}) else 1
   db.execSQL("UPDATE team_chemistry SET score=MIN(100,score+?),updated_at=? WHERE team_id=?",arrayOf(chemistryDelta,now,team))
   db.insertOrThrow("chemistry_events",null,ContentValues().apply{put("id","chem:"+UUID.randomUUID());put("team_id",team);put("event_type","SCRIM_COMPLETED");put("delta",chemistryDelta);put("details","Scrim result "+result);put("occurred_at",now)})
   db.setTransactionSuccessful()
  }finally{db.endTransaction()}
  autosaveCareerIfRegistered(career)
 }
 fun retirePlayer(career:Long,team:String,player:String,reason:String,postRetirementPath:String="RETIRED") {
  val organizationId=org(career)
  val db=readableDatabase
  require(teamOrg(db,team,organizationId)){"Tim bukan bagian dari organisasi career aktif."}
  val birthDate=db.rawQuery("""SELECT p.birth_date FROM players p
      JOIN team_roster_memberships m ON m.player_id=p.id AND m.team_id=? AND m.left_at IS NULL
      WHERE p.id=? AND p.is_active=1""",arrayOf(team,player)).use { c ->
   require(c.moveToFirst()){"Pemain bukan anggota roster aktif career ini."}
   require(!c.isNull(0)){"Tanggal lahir pemain belum terverifikasi; pensiun tidak dapat diproses."}
   c.getString(0)
  }
  val gameDate=Stage7SystemsStore(appContext).use { LocalDate.parse(it.currentGameDate(career)) }
  val age=Period.between(LocalDate.parse(birthDate),gameDate).years
  require(age>=0){"Tanggal lahir pemain berada setelah tanggal game."}
  Stage7SystemsStore(appContext).use { it.retirePlayer(career,player,age,reason,postRetirementPath) }
 }
 fun warnings(team:String):SquadWarning {
  val count=roster(team).size
  val missing=mutableListOf<String>()
  readableDatabase.rawQuery("""SELECT r.name,COUNT(DISTINCT CASE WHEN p.primary_role_id=r.id OR sr.player_id IS NOT NULL THEN m.player_id END) FROM game_roles r LEFT JOIN team_roster_memberships m ON m.team_id=? AND m.left_at IS NULL LEFT JOIN players p ON p.id=m.player_id LEFT JOIN player_secondary_roles sr ON sr.player_id=p.id AND sr.role_id=r.id GROUP BY r.id,r.name ORDER BY r.sort_order""",arrayOf(team)).use{c->while(c.moveToNext())if(c.getInt(1)==0)missing+=c.getString(0)}
  return SquadWarning(count,missing,when{count<6->"Roster belum mencapai minimum 6 pemain.";count>10->"Roster melebihi batas 10 pemain.";else->null})
 }
 fun reports(career:Long):List<String>{
  val result=mutableListOf<String>()
  readableDatabase.rawQuery("SELECT p.display_name,s.potential_min,s.potential_max,s.confidence FROM scouting_reports s JOIN players p ON p.id=s.player_id WHERE s.career_id=? ORDER BY s.created_at DESC LIMIT 20",arrayOf(career.toString())).use{c->while(c.moveToNext())result.add(c.getString(0)+" • POT "+c.getInt(1)+"–"+c.getInt(2)+" • "+c.getInt(3)+"%")}
  return result
 }
 private fun age(dob:String?):Int?=dob?.let{runCatching{Period.between(LocalDate.parse(it),LocalDate.now()).years}.getOrNull()}
 private fun teamOrg(db:SQLiteDatabase,team:String,org:String)=db.rawQuery("SELECT 1 FROM teams WHERE id=? AND organization_id=? AND is_active=1",arrayOf(team,org)).use{it.moveToFirst()}
 private fun teamType(db:SQLiteDatabase,team:String)=db.rawQuery("SELECT team_type FROM teams WHERE id=?",arrayOf(team)).use{c->require(c.moveToFirst()){"Tim tidak ditemukan."};c.getString(0)}
 private fun rosterCount(db:SQLiteDatabase,team:String)=db.rawQuery("SELECT COUNT(*) FROM team_roster_memberships WHERE team_id=? AND left_at IS NULL",arrayOf(team)).use{it.moveToFirst();it.getInt(0)}
 private fun activeMembership(db:SQLiteDatabase,player:String)=db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE player_id=? AND left_at IS NULL",arrayOf(player)).use{it.moveToFirst()}
 private fun activeContract(db:SQLiteDatabase,player:String,now:Long)=db.rawQuery("SELECT 1 FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' WHERE c.player_id=? AND c.ends_at>=?",arrayOf(player,now.toString())).use{it.moveToFirst()}
 private fun membership(db:SQLiteDatabase,team:String,player:String,now:Long,type:String,source:String){db.insertOrThrow("team_roster_memberships",null,ContentValues().apply{put("id","membership:"+UUID.randomUUID());put("team_id",team);put("player_id",player);put("joined_at",now);put("membership_type",type);put("source",source)})}
 companion object { val ATTRIBUTE_KEYS=listOf("micro","execution","reaction","precision","map_awareness","rotation","decision_making","objective_reading","communication","coordination","adaptability","composure","consistency","confidence","discipline") }
}
