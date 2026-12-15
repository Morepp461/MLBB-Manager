package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import java.util.UUID

fun CompetitionManagementStore.nationalEvents(): List<Stage5NationalEvent> {
    val rows = mutableListOf<Stage5NationalEvent>()
    readableDatabase.rawQuery("SELECT id,event_name,scope_key,format_key,best_of,starts_at,ends_at FROM national_events ORDER BY starts_at DESC", null).use { c ->
        while (c.moveToNext()) rows += Stage5NationalEvent(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4),c.getLong(5),c.getLong(6))
    }
    return rows
}

fun CompetitionManagementStore.createNationalEvent(name:String,scope:String,format:String,bestOf:Int,startsAt:Long,endsAt:Long):String {
    require(name.trim().length in 3..100) { "Nama event harus 3-100 karakter." }
    require(scope in setOf("GLOBAL","CONTINENTAL","REGIONAL","INVITATIONAL")) { "Cakupan event tidak valid." }
    require(format in setOf("ROUND_ROBIN","GROUPS_KNOCKOUT","SINGLE_ELIMINATION","DOUBLE_ELIMINATION")) { "Format event tidak valid." }
    require(bestOf in setOf(1,2,3,5,7,9) && startsAt>0 && endsAt>=startsAt) { "Format atau tanggal event tidak valid." }
    val id="national-event:${UUID.randomUUID()}"
    val db=writableDatabase
    db.beginTransaction()
    try {
        db.insertOrThrow("national_events",null,ContentValues().apply {
            put("id",id);put("event_name",name.trim());put("scope_key",scope);put("format_key",format)
            put("best_of",bestOf);put("starts_at",startsAt);put("ends_at",endsAt)
            put("timezone_id","Asia/Jakarta");put("rules_json","{}");put("created_at",System.currentTimeMillis())
        })
        db.insertOrThrow("calendar_events",null,ContentValues().apply {
            put("id","cal:$id");put("event_type","NATIONAL_EVENT");put("title",name.trim())
            put("starts_at",startsAt);put("ends_at",endsAt);put("timezone_id","Asia/Jakarta")
            put("status","SCHEDULED");put("details","National-team competition: $scope / $format")
            put("created_at",System.currentTimeMillis())
        })
        db.setTransactionSuccessful()
    } finally { db.endTransaction() }
    return id
}

fun CompetitionManagementStore.registerNationalTeam(eventId:String,countryId:String,seed:Int=0) {
    require(seed>=0) { "Seed tidak boleh negatif." }
    val db=writableDatabase
    require(db.rawQuery("SELECT 1 FROM national_events WHERE id=?",arrayOf(eventId)).use{it.moveToFirst()}) { "Event nasional tidak ditemukan." }
    require(db.rawQuery("SELECT COUNT(*) FROM national_event_results WHERE event_id=?",arrayOf(eventId)).use{it.moveToFirst();it.getInt(0)}==0 &&
        db.rawQuery("SELECT COUNT(*) FROM national_event_bracket_nodes WHERE event_id=?",arrayOf(eventId)).use{it.moveToFirst();it.getInt(0)}==0) {
        "Peserta tidak dapat diubah setelah jadwal event dibuat."
    }
    val nationalId=ensureNationalTeam(countryId)
    val created=db.insertWithOnConflict("national_event_entries",null,ContentValues().apply {
        put("event_id",eventId);put("national_team_id",nationalId);put("seed",seed);put("status","ACTIVE")
    },SQLiteDatabase.CONFLICT_IGNORE)
    require(created!=-1L || db.rawQuery("SELECT 1 FROM national_event_entries WHERE event_id=? AND national_team_id=?",arrayOf(eventId,nationalId)).use{it.moveToFirst()}) { "Registrasi tim nasional gagal." }
}

fun CompetitionManagementStore.generateNationalEventSchedule(eventId:String):Int {
    val db=writableDatabase
    val event=db.rawQuery("SELECT format_key,best_of,starts_at,ends_at FROM national_events WHERE id=?",arrayOf(eventId)).use{c->
        require(c.moveToFirst()) { "Event nasional tidak ditemukan." }
        arrayOf(c.getString(0),c.getInt(1).toString(),c.getLong(2).toString(),c.getLong(3).toString())
    }
    require(db.rawQuery("SELECT COUNT(*) FROM national_event_results WHERE event_id=?",arrayOf(eventId)).use{it.moveToFirst();it.getInt(0)}==0 &&
        db.rawQuery("SELECT COUNT(*) FROM national_event_bracket_nodes WHERE event_id=?",arrayOf(eventId)).use{it.moveToFirst();it.getInt(0)}==0) { "Jadwal event sudah pernah dibuat." }
    val teams=mutableListOf<String>()
    db.rawQuery("SELECT national_team_id FROM national_event_entries WHERE event_id=? AND status='ACTIVE' ORDER BY CASE WHEN seed=0 THEN 2147483647 ELSE seed END,national_team_id",arrayOf(eventId)).use{c->while(c.moveToNext())teams+=c.getString(0)}
    require(teams.size>=2) { "Minimal dua tim nasional harus terdaftar." }
    val start=event[2].toLong();val end=event[3].toLong();val bestOf=event[1].toInt()
    db.beginTransaction()
    try {
        val created=when(event[0]) {
            "ROUND_ROBIN","GROUPS_KNOCKOUT" -> {
                val pairs=mutableListOf<Pair<String,String>>()
                if(event[0]=="ROUND_ROBIN") {
                    for(i in teams.indices) for(j in i+1 until teams.size) pairs+=teams[i] to teams[j]
                } else {
                    require(teams.size>=4) { "Format grup membutuhkan minimal empat tim." }
                    val midpoint=(teams.size+1)/2
                    teams.forEachIndexed{index,team->db.execSQL("UPDATE national_event_entries SET group_key=? WHERE event_id=? AND national_team_id=?",arrayOf(if(index<midpoint)"A" else "B",eventId,team))}
                    val groups=teams.withIndex().groupBy({if(it.index<midpoint)"A" else "B"},{it.value})
                    groups.values.forEach{group->for(i in group.indices)for(j in i+1 until group.size)pairs+=group[i] to group[j]}
                }
                pairs.forEachIndexed{index,pair->
                    val scheduled=if(pairs.size<=1)start else start+((end-start).coerceAtLeast(0)*index/(pairs.size-1))
                    db.insertOrThrow("national_event_results",null,ContentValues().apply{
                        put("id","$eventId:match:$index");put("event_id",eventId);put("home_national_team_id",pair.first);put("away_national_team_id",pair.second)
                        put("home_games",0);put("away_games",0);put("scheduled_at",scheduled);put("status","SCHEDULED")
                    })
                    db.insertOrThrow("calendar_events",null,ContentValues().apply {
                        put("id","cal:$eventId:match:$index");put("event_type","NATIONAL_EVENT")
                        put("title","National match • $eventId");put("starts_at",scheduled);put("timezone_id","Asia/Jakarta")
                        put("status","SCHEDULED");put("details","National event match $index");put("created_at",System.currentTimeMillis())
                    })
                }
                pairs.size
            }
            "SINGLE_ELIMINATION" -> createNationalSingleElimination(db,eventId,teams,bestOf)
            "DOUBLE_ELIMINATION" -> createNationalDoubleElimination(db,eventId,teams,bestOf)
            else -> error("Format event tidak didukung.")
        }
        if(event[0] in setOf("SINGLE_ELIMINATION","DOUBLE_ELIMINATION")) {
            db.rawQuery("SELECT id,round_label,round_order FROM national_event_bracket_nodes WHERE event_id=? ORDER BY round_order,match_order",arrayOf(eventId)).use { c ->
                while(c.moveToNext()) {
                    val nodeId=c.getString(0)
                    val at=start+(c.getInt(2).toLong()*86400000L).coerceAtMost((end-start).coerceAtLeast(0))
                    db.insertOrThrow("calendar_events",null,ContentValues().apply {
                        put("id","cal:$nodeId");put("event_type","NATIONAL_EVENT");put("title","$eventId • ${c.getString(1)}")
                        put("starts_at",at);put("timezone_id","Asia/Jakarta");put("status","SCHEDULED")
                        put("details","National bracket match: $nodeId");put("created_at",System.currentTimeMillis())
                    })
                }
            }
        }
        db.setTransactionSuccessful()
        return created
    } finally { db.endTransaction() }
}

private fun createNationalSingleElimination(db:SQLiteDatabase,eventId:String,teams:List<String>,bestOf:Int):Int {
    require(teams.size>=2 && (teams.size and (teams.size-1))==0) { "Single elimination membutuhkan 2, 4, 8, atau 16 tim." }
    var previous=emptyList<String>();var size=teams.size;var round=1;var count=0
    while(size>1) {
        val matchCount=size/2
        val ids=(0 until matchCount).map{"$eventId:single:$round:$it"}
        ids.forEachIndexed{index,id->
            db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply{
                put("id",id);put("event_id",eventId);put("round_order",round);put("match_order",index)
                put("round_label",when(matchCount){1->"Grand Final";2->"Semifinal";4->"Quarterfinal";else->"Round $round"})
                put("best_of",bestOf)
                if(round==1){put("home_team_id",teams[index*2]);put("away_team_id",teams[index*2+1]);put("status","READY")}
                else {put("home_source_node",previous[index*2]);put("home_source_outcome","WINNER");put("away_source_node",previous[index*2+1]);put("away_source_outcome","WINNER");put("status","PENDING")}
            });count++
        }
        previous=ids;size=matchCount;round++
    }
    return count
}

private fun createNationalDoubleElimination(db:SQLiteDatabase,eventId:String,teams:List<String>,bestOf:Int):Int {
    require(teams.size==4 || teams.size==8 || teams.size==16) { "Double elimination membutuhkan 4, 8, atau 16 tim." }
    val upperRounds=Integer.numberOfTrailingZeros(teams.size)
    var count=0
    var previousUpper=emptyList<String>()
    var upperSize=teams.size
    for(round in 1..upperRounds) {
        val matchCount=upperSize/2
        val ids=(0 until matchCount).map{"$eventId:upper:$round:$it"}
        ids.forEachIndexed{index,id->
            db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply{
                put("id",id);put("event_id",eventId);put("round_order",round);put("match_order",index)
                put("round_label",if(matchCount==1)"Upper Final" else "Upper Round $round");put("best_of",bestOf)
                if(round==1){put("home_team_id",teams[index*2]);put("away_team_id",teams[index*2+1]);put("status","READY")}
                else{put("home_source_node",previousUpper[index*2]);put("home_source_outcome","WINNER");put("away_source_node",previousUpper[index*2+1]);put("away_source_outcome","WINNER");put("status","PENDING")}
            })
            count++
        }
        previousUpper=ids
        upperSize=matchCount
    }
    var lowerOrder=1
    val firstUpper=(0 until teams.size/2).map{"$eventId:upper:1:$it"}
    var previousLower=(0 until teams.size/4).map{"$eventId:lower:$lowerOrder:$it"}
    previousLower.forEachIndexed{index,id->
        db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply{
            put("id",id);put("event_id",eventId);put("round_order",upperRounds+lowerOrder);put("match_order",index)
            put("round_label","Lower Round $lowerOrder");put("best_of",bestOf)
            put("home_source_node",firstUpper[index*2]);put("home_source_outcome","LOSER")
            put("away_source_node",firstUpper[index*2+1]);put("away_source_outcome","LOSER");put("status","PENDING")
        })
        count++
    }
    for(upperRound in 2..upperRounds) {
        lowerOrder++
        val upperLosers=(0 until (teams.size shr upperRound)).map{"$eventId:upper:$upperRound:$it"}
        val dropIds=(upperLosers.indices).map{"$eventId:lower:$lowerOrder:$it"}
        dropIds.forEachIndexed{index,id->
            db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply{
                put("id",id);put("event_id",eventId);put("round_order",upperRounds+lowerOrder);put("match_order",index)
                put("round_label",if(upperLosers.size==1)"Lower Final" else "Lower Round $lowerOrder");put("best_of",bestOf)
                put("home_source_node",previousLower[index]);put("home_source_outcome","WINNER")
                put("away_source_node",upperLosers[index]);put("away_source_outcome","LOSER");put("status","PENDING")
            })
            count++
        }
        previousLower=dropIds
        if(upperRound<upperRounds && previousLower.size>1) {
            lowerOrder++
            val consolidateIds=(0 until previousLower.size/2).map{"$eventId:lower:$lowerOrder:$it"}
            consolidateIds.forEachIndexed{index,id->
                db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply{
                    put("id",id);put("event_id",eventId);put("round_order",upperRounds+lowerOrder);put("match_order",index)
                    put("round_label","Lower Round $lowerOrder");put("best_of",bestOf)
                    put("home_source_node",previousLower[index*2]);put("home_source_outcome","WINNER")
                    put("away_source_node",previousLower[index*2+1]);put("away_source_outcome","WINNER");put("status","PENDING")
                })
                count++
            }
            previousLower=consolidateIds
        }
    }
    val gf="$eventId:grand-final"
    db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply{
        put("id",gf);put("event_id",eventId);put("round_order",upperRounds+lowerOrder+1);put("match_order",0)
        put("round_label","Grand Final");put("best_of",maxOf(bestOf,5))
        put("home_source_node","$eventId:upper:$upperRounds:0");put("home_source_outcome","WINNER")
        put("away_source_node",previousLower.single());put("away_source_outcome","WINNER");put("status","PENDING")
    })
    return count+1
}

fun CompetitionManagementStore.nationalEventMatches(eventId:String):List<Stage5NationalEventMatch>{
    val rows=mutableListOf<Stage5NationalEventMatch>()
    readableDatabase.rawQuery("""SELECT r.id,h.display_name,a.display_name,r.home_games,r.away_games,r.scheduled_at,r.status
        FROM national_event_results r JOIN national_teams h ON h.id=r.home_national_team_id JOIN national_teams a ON a.id=r.away_national_team_id
        WHERE r.event_id=? ORDER BY r.scheduled_at,r.id""",arrayOf(eventId)).use{c->while(c.moveToNext())rows+=Stage5NationalEventMatch(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4),c.getLong(5),c.getString(6))}
    return rows
}

fun CompetitionManagementStore.recordNationalEventResult(matchId:String,homeGames:Int,awayGames:Int){
    val db=writableDatabase
    val row=db.rawQuery("""SELECT r.home_national_team_id,r.away_national_team_id,e.best_of,r.status FROM national_event_results r JOIN national_events e ON e.id=r.event_id WHERE r.id=?""",arrayOf(matchId)).use{c->
        require(c.moveToFirst()&&c.getString(3)=="SCHEDULED"){"Pertandingan tidak tersedia untuk dicatat."}
        arrayOf(c.getString(0),c.getString(1),c.getInt(2).toString())
    }
    val needed=row[2].toInt()/2+1
    require(homeGames>=0&&awayGames>=0&&((homeGames==needed&&awayGames<needed)||(awayGames==needed&&homeGames<needed))){"Skor harus menghasilkan pemenang sesuai BO${row[2]}."}
    val winner=if(homeGames>awayGames)row[0] else row[1]
    db.beginTransaction()
    try{
        db.execSQL("UPDATE national_event_results SET home_games=?,away_games=?,winner_national_team_id=?,status='COMPLETED' WHERE id=? AND status='SCHEDULED'",arrayOf(homeGames,awayGames,winner,matchId))
        db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE id=?",arrayOf("cal:$matchId"))
        db.setTransactionSuccessful()
    }finally{db.endTransaction()}
}

fun CompetitionManagementStore.nationalEventStandings(eventId:String):List<Stage5NationalStanding>{
    val rows=mutableListOf<Stage5NationalStanding>()
    readableDatabase.rawQuery("""SELECT n.id,c.name,e.group_key,COUNT(r.id),
        SUM(CASE WHEN r.winner_national_team_id=n.id THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.winner_national_team_id IS NOT NULL AND r.winner_national_team_id<>n.id THEN 1 ELSE 0 END),
        SUM(CASE WHEN r.winner_national_team_id=n.id THEN 3 ELSE 0 END),
        SUM(CASE WHEN r.home_national_team_id=n.id THEN r.home_games-r.away_games WHEN r.away_national_team_id=n.id THEN r.away_games-r.home_games ELSE 0 END)
        FROM national_event_entries e JOIN national_teams n ON n.id=e.national_team_id JOIN countries c ON c.id=n.country_id
        LEFT JOIN national_event_results r ON r.event_id=e.event_id AND r.status='COMPLETED' AND (r.home_national_team_id=n.id OR r.away_national_team_id=n.id)
        WHERE e.event_id=? AND e.status='ACTIVE' GROUP BY n.id,c.name,e.group_key
        ORDER BY COALESCE(e.group_key,''),7 DESC,8 DESC,2""",arrayOf(eventId)).use{c->
        val groupRanks=mutableMapOf<String,Int>()
        while(c.moveToNext()){
            val group=if(c.isNull(2))null else c.getString(2)
            val key=group ?: "__ALL__"
            val rank=(groupRanks[key] ?: 0)+1
            groupRanks[key]=rank
            rows+=Stage5NationalStanding(c.getString(0),c.getString(1),c.getInt(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getInt(7),rank,group)
        }
    }
    return rows
}

fun CompetitionManagementStore.buildNationalEventPlayoffs(eventId:String):Int {
    val db=writableDatabase
    val event=db.rawQuery("SELECT format_key,best_of,starts_at,ends_at FROM national_events WHERE id=?",arrayOf(eventId)).use{c->
        require(c.moveToFirst()&&c.getString(0)=="GROUPS_KNOCKOUT"){"Event ini tidak menggunakan format groups knockout."}
        arrayOf(c.getInt(1).toString(),c.getLong(2).toString(),c.getLong(3).toString())
    }
    require(db.rawQuery("SELECT COUNT(*) FROM national_event_results WHERE event_id=? AND status<>'COMPLETED'",arrayOf(eventId)).use{it.moveToFirst();it.getInt(0)}==0) {
        "Seluruh pertandingan group stage harus selesai sebelum playoff."
    }
    require(db.rawQuery("SELECT COUNT(*) FROM national_event_bracket_nodes WHERE event_id=?",arrayOf(eventId)).use{it.moveToFirst();it.getInt(0)}==0) {
        "Bracket playoff event ini sudah dibuat."
    }
    val standings=nationalEventStandings(eventId)
    val a=standings.filter{it.groupKey=="A"}.sortedBy{it.rank}
    val b=standings.filter{it.groupKey=="B"}.sortedBy{it.rank}
    require(a.size>=2&&b.size>=2&&a.take(2).all{it.played>0}&&b.take(2).all{it.played>0}) {
        "Dua grup harus memiliki minimal dua tim yang telah menyelesaikan pertandingan."
    }
    val seeded=listOf(a[0].nationalTeamId,b[1].nationalTeamId,b[0].nationalTeamId,a[1].nationalTeamId)
    val dbNow=System.currentTimeMillis()
    db.beginTransaction()
    try {
        val count=createNationalSingleElimination(db,eventId,seeded,event[0].toInt())
        db.rawQuery("SELECT id,round_label,round_order FROM national_event_bracket_nodes WHERE event_id=? ORDER BY round_order,match_order",arrayOf(eventId)).use{c->
            while(c.moveToNext()){
                val nodeId=c.getString(0)
                val at=event[1].toLong()+(c.getInt(2).toLong()*86400000L).coerceAtMost((event[2].toLong()-event[1].toLong()).coerceAtLeast(0))
                db.insertOrThrow("calendar_events",null,ContentValues().apply{
                    put("id","cal:$nodeId");put("event_type","NATIONAL_EVENT");put("title","$eventId • ${c.getString(1)}")
                    put("starts_at",at);put("timezone_id","Asia/Jakarta");put("status","SCHEDULED")
                    put("details","National knockout match: $nodeId");put("created_at",dbNow)
                })
            }
        }
        db.setTransactionSuccessful()
        return count
    }finally{db.endTransaction()}
}

fun CompetitionManagementStore.nationalEventBracket(eventId:String):List<Stage5BracketNode>{
    val rows=mutableListOf<Stage5BracketNode>()
    readableDatabase.rawQuery("""SELECT b.id,b.round_label,b.match_order,h.display_name,a.display_name,w.display_name,b.status,b.best_of
        FROM national_event_bracket_nodes b LEFT JOIN national_teams h ON h.id=b.home_team_id LEFT JOIN national_teams a ON a.id=b.away_team_id
        LEFT JOIN national_teams w ON w.id=b.winner_team_id WHERE b.event_id=? ORDER BY b.round_order,b.match_order""",arrayOf(eventId)).use{c->
        while(c.moveToNext())rows+=Stage5BracketNode(c.getString(0),c.getString(1),c.getInt(2),if(c.isNull(3))null else c.getString(3),if(c.isNull(4))null else c.getString(4),if(c.isNull(5))null else c.getString(5),c.getString(6),c.getInt(7))
    }
    return rows
}

fun CompetitionManagementStore.recordNationalBracketResult(nodeId:String,homeGames:Int,awayGames:Int){
    val db=writableDatabase
    val row=db.rawQuery("SELECT event_id,home_team_id,away_team_id,best_of,status,round_label FROM national_event_bracket_nodes WHERE id=?",arrayOf(nodeId)).use{c->
        require(c.moveToFirst()&&c.getString(4)=="READY"&&!c.isNull(1)&&!c.isNull(2)){"Pertandingan bracket belum siap."}
        arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getInt(3).toString(),c.getString(5))
    }
    val needed=row[3].toInt()/2+1
    require(homeGames>=0&&awayGames>=0&&((homeGames==needed&&awayGames<needed)||(awayGames==needed&&homeGames<needed))){"Skor harus menghasilkan pemenang sesuai BO${row[3]}."}
    val winner=if(homeGames>awayGames)row[1] else row[2];val loser=if(winner==row[1])row[2] else row[1]
    db.beginTransaction()
    try{
        db.execSQL("UPDATE national_event_bracket_nodes SET winner_team_id=?,loser_team_id=?,status='COMPLETED' WHERE id=?",arrayOf(winner,loser,nodeId))
        db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE id=?",arrayOf("cal:$nodeId"))
        val format=db.rawQuery("SELECT format_key FROM national_events WHERE id=?",arrayOf(row[0])).use{if(it.moveToFirst())it.getString(0) else null}
        if(format=="DOUBLE_ELIMINATION" && row[4]=="Grand Final" && winner==row[2]) {
            val resetId="${row[0]}:grand-final-reset"
            val nextRound=db.rawQuery("SELECT COALESCE(MAX(round_order),0)+1 FROM national_event_bracket_nodes WHERE event_id=?",arrayOf(row[0])).use{it.moveToFirst();it.getInt(0)}
            db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply {
                put("id",resetId);put("event_id",row[0]);put("round_order",nextRound);put("match_order",0)
                put("round_label","Grand Final Reset");put("home_team_id",row[1]);put("away_team_id",row[2])
                put("best_of",maxOf(row[3].toInt(),5));put("status","READY")
            })
            db.insertOrThrow("calendar_events",null,ContentValues().apply {
                put("id","cal:$resetId");put("event_type","NATIONAL_EVENT");put("title","${row[0]} • Grand Final Reset")
                put("starts_at",System.currentTimeMillis());put("timezone_id","Asia/Jakarta");put("status","SCHEDULED")
                put("details","Double-elimination bracket reset");put("created_at",System.currentTimeMillis())
            })
        }
        val children=mutableListOf<String>()
        db.rawQuery("SELECT id FROM national_event_bracket_nodes WHERE event_id=? AND (home_source_node=? OR away_source_node=?)",arrayOf(row[0],nodeId,nodeId)).use{c->while(c.moveToNext())children+=c.getString(0)}
        children.forEach{child->
            val refs=db.rawQuery("SELECT home_source_node,home_source_outcome,away_source_node,away_source_outcome FROM national_event_bracket_nodes WHERE id=?",arrayOf(child)).use{c->c.moveToFirst();arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3))}
            val values=arrayOfNulls<String>(2)
            for(side in 0..1){
                val source=refs[side*2]?:continue;val outcome=refs[side*2+1]
                values[side]=db.rawQuery("SELECT ${if(outcome=="LOSER")"loser_team_id" else "winner_team_id"} FROM national_event_bracket_nodes WHERE id=? AND status='COMPLETED'",arrayOf(source)).use{c->if(c.moveToFirst()&&!c.isNull(0))c.getString(0)else null}
            }
            if(values[0]!=null&&values[1]!=null)db.execSQL("UPDATE national_event_bracket_nodes SET home_team_id=?,away_team_id=?,status='READY' WHERE id=?",arrayOf(values[0],values[1],child))
        }
        db.setTransactionSuccessful()
    }finally{db.endTransaction()}
}
