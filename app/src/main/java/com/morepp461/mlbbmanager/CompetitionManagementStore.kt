package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

data class Stage5Season(val seasonId:String,val competitionId:String,val competitionName:String,val seasonLabel:String,val startsAt:String?,val endsAt:String?,val formatKey:String,val verified:Boolean,val tier:String)
data class Stage5Standing(val teamId:String,val teamName:String,val played:Int,val wins:Int,val draws:Int,val losses:Int,val gameFor:Int,val gameAgainst:Int,val points:Int,val rank:Int)
data class Stage5Fixture(val id:String,val stageName:String,val homeTeam:String,val awayTeam:String,val scheduledAt:Long,val status:String,val homeGames:Int?,val awayGames:Int?,val bestOf:Int,val roundLabel:String)
data class Stage5CalendarEvent(val id:String,val title:String,val eventType:String,val startsAt:Long,val endsAt:Long?,val timezone:String,val status:String)
data class Stage5NationalPlayer(val id:String,val name:String,val role:String,val country:String,val club:String?,val age:Int?)
data class Stage5Callup(val id:String,val playerId:String,val playerName:String,val role:String,val status:String)
data class Stage5BracketNode(val id:String,val round:String,val order:Int,val homeTeam:String?,val awayTeam:String?,val winnerTeam:String?,val status:String,val bestOf:Int)

class CompetitionManagementStore(context:Context):GameDatabase(context) {
    private fun q(db:SQLiteDatabase,sql:String,args:Array<String> = emptyArray(),fallback:String?=null):String? =
        db.rawQuery(sql,args).use { c -> if(c.moveToFirst()) c.getString(0) else fallback }

    fun seasons():List<Stage5Season> {
        val rows=mutableListOf<Stage5Season>()
        readableDatabase.rawQuery("""SELECT s.id,c.id,c.name,s.season_label,s.starts_at,s.ends_at,
            COALESCE(p.format_key,'UNCONFIGURED'),COALESCE(p.verified,0),c.tier
            FROM competition_seasons s JOIN competitions c ON c.id=s.competition_id
            LEFT JOIN competition_format_profiles p ON p.competition_id=c.id
            WHERE c.is_active=1 ORDER BY COALESCE(s.starts_at,'9999-12-31'),c.name""",null).use { c ->
            while(c.moveToNext()) rows+=Stage5Season(c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                if(c.isNull(4)) null else c.getString(4),if(c.isNull(5)) null else c.getString(5),c.getString(6),c.getInt(7)==1,c.getString(8))
        }
        return rows
    }

    fun initializeSeason(seasonId:String):Int {
        val db=writableDatabase
        val profile=db.rawQuery("""SELECT p.format_key,p.regular_legs,p.regular_best_of,p.group_count,p.verified,
            s.starts_at,s.ends_at,c.name,p.source_url
            FROM competition_seasons s JOIN competitions c ON c.id=s.competition_id
            JOIN competition_format_profiles p ON p.competition_id=c.id WHERE s.id=?""",arrayOf(seasonId)).use { c ->
            require(c.moveToFirst()) { "Format kompetisi belum tersedia. Rule snapshot harus diverifikasi dan dibundel lebih dulu." }
            arrayOf(c.getString(0),c.getInt(1).toString(),c.getInt(2).toString(),c.getInt(3).toString(),c.getInt(4).toString(),
                c.getString(5),c.getString(6),c.getString(7),c.getString(8))
        }
        require(profile[4]=="1") { "Format kompetisi ini belum terverifikasi. Pembuatan jadwal ditolak agar tidak membuat format palsu." }
        val stageId=q(db,"SELECT id FROM stages WHERE season_id=? ORDER BY stage_order LIMIT 1",arrayOf(seasonId))
            ?: error("Stage kompetisi belum dikonfigurasi.")
        val teams=mutableListOf<Pair<String,String>>()
        db.rawQuery("""SELECT DISTINCT t.id,t.name FROM roster_registrations rr JOIN teams t ON t.id=rr.team_id
            WHERE rr.competition_season_id=? AND rr.released_at IS NULL AND t.is_active=1 ORDER BY t.name""",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) teams+=c.getString(0) to c.getString(1)
        }
        require(teams.size>=2) { "Minimal dua tim dengan registrasi aktif diperlukan untuk membuat jadwal." }
        val existing=q(db,"SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id WHERE st.season_id=?",arrayOf(seasonId))?.toIntOrNull() ?: 0
        require(existing==0) { "Jadwal season ini sudah dibuat; jadwal tidak akan digandakan." }
        db.beginTransaction()
        try {
            teams.forEachIndexed { index,team ->
                db.insertOrThrow("competition_entries",null,ContentValues().apply {
                    put("season_id",seasonId);put("team_id",team.first);put("seed",index+1)
                    if(profile[3].toInt()>0) put("group_key",if(index < (teams.size+1)/2) "A" else "B")
                    put("registered_at",System.currentTimeMillis())
                })
            }
            val grouped=if(profile[3].toInt()>0) teams.chunked((teams.size+1)/2) else listOf(teams)
            val start=profile[5]?.let { runCatching{LocalDate.parse(it)}.getOrNull() } ?: LocalDate.now()
            val zone=ZoneId.of("Asia/Jakarta")
            var fixtureCount=0
            grouped.forEachIndexed { groupIndex,group ->
                val rounds=roundRobin(group.map{it.first},profile[1].toInt())
                rounds.forEachIndexed { roundIndex,round ->
                    val day=start.plusDays((roundIndex*7L)+(groupIndex*2L))
                    round.forEachIndexed { matchIndex,pair ->
                        val id="st5-${seasonId}-g${groupIndex+1}-r${roundIndex+1}-m${matchIndex+1}"
                        val scheduled=ZonedDateTime.of(day.year,day.monthValue,day.dayOfMonth,19,0,0,0,zone).toInstant().toEpochMilli()
                        db.insertOrThrow("fixtures",null,ContentValues().apply {
                            put("id",id);put("stage_id",stageId);put("home_team_id",pair.first);put("away_team_id",pair.second)
                            put("scheduled_at",scheduled);put("status","SCHEDULED")
                        })
                        val roundLabel=if(profile[3].toInt()>0) "Group ${if(groupIndex==0) "A" else "B"} • Round ${roundIndex+1}" else "Round ${roundIndex+1}"
                        db.insertOrThrow("fixture_metadata",null,ContentValues().apply {
                            put("fixture_id",id);put("round_label",roundLabel);put("timezone_id","Asia/Jakarta")
                            put("best_of",profile[2].toInt());put("event_type","MATCH")
                        })
                        db.insertOrThrow("calendar_events",null,ContentValues().apply {
                            put("id","cal:$id");put("event_type","MATCH");put("title","${pair.first} vs ${pair.second}")
                            put("starts_at",scheduled);put("timezone_id","Asia/Jakarta");put("competition_season_id",seasonId)
                            put("fixture_id",id);put("status","SCHEDULED");put("created_at",System.currentTimeMillis())
                        })
                        fixtureCount++
                    }
                }
            }
            val startMillis=start.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMillis=(profile[6]?.let { runCatching{LocalDate.parse(it)}.getOrNull() } ?: start.plusMonths(2)).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            db.insertOrThrow("calendar_events",null,ContentValues().apply {
                put("id","cal:season:$seasonId");put("event_type","COMPETITION");put("title",profile[7])
                put("starts_at",startMillis);put("ends_at",endMillis);put("timezone_id","Asia/Jakarta")
                put("competition_season_id",seasonId);put("status","SCHEDULED");put("created_at",System.currentTimeMillis())
            })
            db.setTransactionSuccessful()
            return fixtureCount
        } finally { db.endTransaction() }
    }

    private fun roundRobin(input:List<String>,legs:Int):List<List<Pair<String,String>>> {
        val teams=input.toMutableList()
        if(teams.size%2==1) teams.add("BYE")
        val n=teams.size
        val first=mutableListOf<List<Pair<String,String>>>()
        repeat(n-1) { round ->
            val matches=mutableListOf<Pair<String,String>>()
            for(i in 0 until n/2) {
                val a=teams[i];val b=teams[n-1-i]
                if(a!="BYE"&&b!="BYE") matches+=if((round+i)%2==0) a to b else b to a
            }
            first+=matches
            val last=teams.removeAt(n-1)
            teams.add(1,last)
        }
        return if(legs==2) first+first.map { r->r.map{it.second to it.first} } else first
    }

    fun fixtures(seasonId:String):List<Stage5Fixture> {
        val rows=mutableListOf<Stage5Fixture>()
        readableDatabase.rawQuery("""SELECT f.id,st.name,ht.name,at.name,COALESCE(f.scheduled_at,0),f.status,
            r.home_games,r.away_games,COALESCE(m.best_of,3),COALESCE(m.round_label,'')
            FROM fixtures f JOIN stages st ON st.id=f.stage_id JOIN teams ht ON ht.id=f.home_team_id
            JOIN teams at ON at.id=f.away_team_id LEFT JOIN fixture_results r ON r.fixture_id=f.id
            LEFT JOIN fixture_metadata m ON m.fixture_id=f.id WHERE st.season_id=?
            ORDER BY f.scheduled_at,f.id""",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) rows+=Stage5Fixture(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getLong(4),
                c.getString(5),if(c.isNull(6)) null else c.getInt(6),if(c.isNull(7)) null else c.getInt(7),c.getInt(8),c.getString(9))
        }
        return rows
    }

    fun recordResult(fixtureId:String,homeGames:Int,awayGames:Int,notes:String="") {
        val db=writableDatabase
        val data=db.rawQuery("""SELECT f.home_team_id,f.away_team_id,f.status,COALESCE(m.best_of,3),st.season_id
            FROM fixtures f JOIN stages st ON st.id=f.stage_id LEFT JOIN fixture_metadata m ON m.fixture_id=f.id
            WHERE f.id=?""",arrayOf(fixtureId)).use { c ->
            require(c.moveToFirst()){"Fixture tidak ditemukan."}
            arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getInt(3).toString(),c.getString(4))
        }
        require(data[2]!="COMPLETED" && data[2]!="CANCELLED") { "Fixture sudah ditutup." }
        val bestOf=data[3].toInt()
        require(homeGames in 0..bestOf && awayGames in 0..bestOf && homeGames!=awayGames) { "Skor game tidak valid untuk BO$bestOf." }
        require(maxOf(homeGames,awayGames)==(bestOf/2+1)) { "Skor harus berakhir saat salah satu tim mencapai kemenangan seri." }
        val winner=if(homeGames>awayGames) data[0] else data[1]
        db.beginTransaction()
        try {
            db.insertWithOnConflict("fixture_results",null,ContentValues().apply {
                put("fixture_id",fixtureId);put("home_games",homeGames);put("away_games",awayGames)
                put("winner_team_id",winner);put("result_status","FINAL");put("recorded_at",System.currentTimeMillis());put("notes",notes)
            },SQLiteDatabase.CONFLICT_REPLACE)
            db.execSQL("UPDATE fixtures SET status='COMPLETED' WHERE id=?",arrayOf(fixtureId))
            db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE fixture_id=?",arrayOf(fixtureId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun standings(seasonId:String):List<Stage5Standing> {
        val entries=mutableListOf<Stage5Standing>()
        val profile=readableDatabase.rawQuery("SELECT win_points,draw_points,loss_points FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?",arrayOf(seasonId)).use { c ->
            if(c.moveToFirst()) intArrayOf(c.getInt(0),c.getInt(1),c.getInt(2)) else intArrayOf(1,0,0)
        }
        val teams=mutableListOf<Pair<String,String>>()
        readableDatabase.rawQuery("""SELECT e.team_id,t.name FROM competition_entries e JOIN teams t ON t.id=e.team_id
            WHERE e.season_id=? AND e.entry_status NOT IN ('WITHDRAWN','DISQUALIFIED')""",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) teams+=c.getString(0) to c.getString(1)
        }
        teams.forEach { team ->
            var played=0;var wins=0;var draws=0;var losses=0;var gf=0;var ga=0;var points=0
            readableDatabase.rawQuery("""SELECT f.home_team_id,f.away_team_id,r.home_games,r.away_games,r.winner_team_id
                FROM fixtures f JOIN stages st ON st.id=f.stage_id JOIN fixture_results r ON r.fixture_id=f.id
                WHERE st.season_id=? AND (f.home_team_id=? OR f.away_team_id=?)""",arrayOf(seasonId,team.first,team.first)).use { c ->
                while(c.moveToNext()) {
                    val home=c.getString(0)==team.first
                    val own=if(home)c.getInt(2) else c.getInt(3)
                    val opp=if(home)c.getInt(3) else c.getInt(2)
                    played++;gf+=own;ga+=opp
                    if(c.isNull(4)) { draws++;points+=profile[1] }
                    else if(c.getString(4)==team.first) { wins++;points+=if(profile[0]==3) if(own-opp==2) 3 else 2 else profile[0] }
                    else { losses++;points+=if(profile[2]==1 && own==1 && opp==2) 1 else profile[2] }
                }
            }
            entries+=Stage5Standing(team.first,team.second,played,wins,draws,losses,gf,ga,points,0)
        }
        return entries.sortedWith(compareByDescending<Stage5Standing>{it.points}.thenByDescending{it.gameFor-it.gameAgainst}.thenByDescending{it.wins}.thenBy{it.teamName})
            .mapIndexed { i,s->s.copy(rank=i+1) }
    }

    fun buildPlayoffBracket(seasonId:String):Int {
        val db=writableDatabase
        val profile=db.rawQuery("""SELECT p.playoff_teams,p.playoff_format,p.verified,s.competition_id
            FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?""",arrayOf(seasonId)).use { c ->
            require(c.moveToFirst()){"Format playoff belum tersedia."};arrayOf(c.getInt(0).toString(),c.getString(1),c.getInt(2).toString(),c.getString(3))
        }
        require(profile[2]=="1" && profile[0].toInt()>=4) { "Format playoff belum diverifikasi atau tidak memiliki slot playoff." }
        val stageId=q(db,"SELECT id FROM stages WHERE season_id=? ORDER BY stage_order DESC LIMIT 1",arrayOf(seasonId)) ?: error("Stage playoff tidak ditemukan.")
        val standings=standings(seasonId)
        val qualifiers=standings.take(profile[0].toInt())
        require(qualifiers.size==profile[0].toInt() && qualifiers.all{it.played>0}) { "Regular season harus selesai sebelum bracket dibuat." }
        require(q(db,"SELECT COUNT(*) FROM competition_bracket_nodes WHERE season_id=?",arrayOf(seasonId))?.toIntOrNull()==0) { "Bracket season ini sudah dibuat." }
        val bestOf=5
        db.beginTransaction()
        try {
            if(profile[1]=="HYBRID_DOUBLE_ELIMINATION" && qualifiers.size==6) {
                val nodes=listOf(
                    arrayOf("R1","Round 1",1,1,qualifiers[2].teamId,qualifiers[5].teamId,null,null,5),
                    arrayOf("R1","Round 1",1,2,qualifiers[3].teamId,qualifiers[4].teamId,null,null,5),
                    arrayOf("U2","Upper Semifinal",2,1,qualifiers[0].teamId,null,"R1-2","WINNER",5),
                    arrayOf("U2","Upper Semifinal",2,2,qualifiers[1].teamId,null,"R1-1","WINNER",5),
                    arrayOf("UF","Upper Final",3,1,null,null,"U2-1","WINNER",5),
                    arrayOf("UF","Upper Final",3,2,null,null,"U2-2","WINNER",5),
                    arrayOf("LF","Lower Final",4,1,null,null,"UF-1","LOSER",7),
                    arrayOf("GF","Grand Final",5,1,null,null,"UF-1","WINNER",7)
                )
                // Stable node IDs make the graph inspectable and safe to resume after app restarts.
                nodes.forEachIndexed { i,n ->
                    val id="br:$seasonId:${n[0]}:${n[3]}"
                    val home=n[4] as? String
                    val away=n[5] as? String
                    db.insertOrThrow("competition_bracket_nodes",null,ContentValues().apply {
                        put("id",id);put("season_id",seasonId);put("stage_id",stageId);put("bracket_key",n[0] as String)
                        put("round_order",n[2] as Int);put("match_order",n[3] as Int);put("round_label",n[1] as String)
                        if(home!=null)put("home_team_id",home);if(away!=null)put("away_team_id",away)
                        val src=n[6] as? String;val outcome=n[7] as? String
                        if(src!=null)put("home_source_node","br:$seasonId:$src:1")
                        if(outcome!=null)put("home_source_outcome",outcome)
                        put("best_of",n[8] as Int);put("status",if(home!=null&&away!=null)"READY" else "PENDING")
                    })
                }
            } else {
                val ordered=qualifiers.toMutableList()
                var round=1
                while(ordered.size>1) {
                    val next=mutableListOf<Stage5Standing>()
                    var index=0
                    while(index<ordered.size) {
                        if(index+1<ordered.size) {
                            val id="br:$seasonId:single:$round:${index/2+1}"
                            db.insertOrThrow("competition_bracket_nodes",null,ContentValues().apply {
                                put("id",id);put("season_id",seasonId);put("stage_id",stageId);put("bracket_key","SINGLE")
                                put("round_order",round);put("match_order",index/2+1);put("round_label","Round $round")
                                put("home_team_id",ordered[index].teamId);put("away_team_id",ordered[index+1].teamId)
                                put("best_of",bestOf);put("status","READY")
                            })
                        }
                        index+=2
                    }
                    break
                }
            }
            db.setTransactionSuccessful()
            return q(db,"SELECT COUNT(*) FROM competition_bracket_nodes WHERE season_id=?",arrayOf(seasonId))?.toIntOrNull() ?: 0
        } finally { db.endTransaction() }
    }

    fun bracket(seasonId:String):List<Stage5BracketNode> {
        val rows=mutableListOf<Stage5BracketNode>()
        readableDatabase.rawQuery("""SELECT b.id,b.round_label,h.name,a.name,w.name,b.status,b.best_of
            FROM competition_bracket_nodes b LEFT JOIN teams h ON h.id=b.home_team_id
            LEFT JOIN teams a ON a.id=b.away_team_id LEFT JOIN teams w ON w.id=b.winner_team_id
            WHERE b.season_id=? ORDER BY b.round_order,b.match_order""",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) rows+=Stage5BracketNode(c.getString(0),c.getString(1),rows.size+1,
                if(c.isNull(2))null else c.getString(2),if(c.isNull(3))null else c.getString(3),
                if(c.isNull(4))null else c.getString(4),c.getString(5),c.getInt(6))
        }
        return rows
    }

    fun recordBracketResult(nodeId:String,homeGames:Int,awayGames:Int) {
        val db=writableDatabase
        val node=db.rawQuery("SELECT home_team_id,away_team_id,best_of,status FROM competition_bracket_nodes WHERE id=?",arrayOf(nodeId)).use { c ->
            require(c.moveToFirst()&&c.getString(3)=="READY"){"Bracket match belum siap."}
            arrayOf(c.getString(0),c.getString(1),c.getInt(2).toString())
        }
        val bo=node[2].toInt()
        require(homeGames in 0..bo && awayGames in 0..bo && homeGames!=awayGames && maxOf(homeGames,awayGames)==bo/2+1){"Skor bracket tidak valid."}
        val winner=if(homeGames>awayGames)node[0] else node[1]
        val loser=if(homeGames>awayGames)node[1] else node[0]
        db.beginTransaction()
        try {
            db.execSQL("UPDATE competition_bracket_nodes SET winner_team_id=?,loser_team_id=?,status='COMPLETED' WHERE id=?",arrayOf(winner,loser,nodeId))
            db.rawQuery("SELECT id,home_source_outcome,away_source_outcome FROM competition_bracket_nodes WHERE home_source_node=? OR away_source_node=?",arrayOf(nodeId,nodeId)).use { c ->
                while(c.moveToNext()) {
                    val target=c.getString(0)
                    val outcome=if(!c.isNull(1) && q(db,"SELECT home_source_node FROM competition_bracket_nodes WHERE id=?",arrayOf(target))==nodeId)c.getString(1) else c.getString(2)
                    val selected=if(outcome=="LOSER")loser else winner
                    db.execSQL("""UPDATE competition_bracket_nodes SET
                        home_team_id=CASE WHEN home_source_node=? THEN ? ELSE home_team_id END,
                        away_team_id=CASE WHEN away_source_node=? THEN ? ELSE away_team_id END,
                        status=CASE WHEN (home_team_id IS NOT NULL OR home_source_node IS NOT NULL) AND (away_team_id IS NOT NULL OR away_source_node IS NOT NULL) THEN 'READY' ELSE status END
                        WHERE id=?""",arrayOf(nodeId,selected,nodeId,selected,target))
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun calendar(from:Long=0,to:Long=Long.MAX_VALUE):List<Stage5CalendarEvent> {
        val rows=mutableListOf<Stage5CalendarEvent>()
        readableDatabase.rawQuery("""SELECT id,title,event_type,starts_at,ends_at,timezone_id,status FROM calendar_events
            WHERE starts_at BETWEEN ? AND ? ORDER BY starts_at""",arrayOf(from.toString(),to.toString())).use { c ->
            while(c.moveToNext()) rows+=Stage5CalendarEvent(c.getString(0),c.getString(1),c.getString(2),c.getLong(3),
                if(c.isNull(4))null else c.getLong(4),c.getString(5),c.getString(6))
        }
        return rows
    }

    fun ensureNationalTeam(countryId:String):String {
        val db=writableDatabase
        require(q(db,"SELECT 1 FROM countries WHERE id=?",arrayOf(countryId))!=null){"Negara tidak ditemukan."}
        val existing=q(db,"SELECT id FROM national_teams WHERE country_id=?",arrayOf(countryId))
        if(existing!=null)return existing
        val name=q(db,"SELECT name FROM countries WHERE id=?",arrayOf(countryId)) ?: countryId
        val id="nt:$countryId"
        db.insertOrThrow("national_teams",null,ContentValues().apply {
            put("id",id);put("country_id",countryId);put("display_name","$name National Team");put("created_at",System.currentTimeMillis())
        })
        return id
    }

    fun eligibleNationalPlayers(countryId:String):List<Stage5NationalPlayer> {
        val rows=mutableListOf<Stage5NationalPlayer>()
        readableDatabase.rawQuery("""SELECT p.id,p.display_name,COALESCE(r.name,'Unassigned'),c.name,
            (SELECT o.name FROM team_roster_memberships m JOIN teams t ON t.id=m.team_id JOIN organizations o ON o.id=t.organization_id
             WHERE m.player_id=p.id AND m.left_at IS NULL LIMIT 1),p.birth_date
            FROM players p JOIN countries c ON c.id=? LEFT JOIN game_roles r ON r.id=p.primary_role_id
            WHERE p.is_active=1 AND (p.nationality_country_id=? OR EXISTS(
                SELECT 1 FROM player_citizenships pc WHERE pc.player_id=p.id AND pc.country_id=?))
            ORDER BY p.display_name""",arrayOf(countryId,countryId,countryId)).use { c ->
            while(c.moveToNext()) {
                val dob=if(c.isNull(5))null else c.getString(5)
                val age=dob?.let { runCatching{java.time.Period.between(LocalDate.parse(it),LocalDate.now()).years}.getOrNull() }
                rows+=Stage5NationalPlayer(c.getString(0),c.getString(1),c.getString(2),c.getString(3),if(c.isNull(4))null else c.getString(4),age)
            }
        }
        return rows
    }

    fun callUp(careerId:Long,countryId:String,playerId:String,seasonId:String?=null):String {
        val db=writableDatabase
        val nationalId=ensureNationalTeam(countryId)
        val eligible=db.rawQuery("""SELECT 1 FROM players p WHERE p.id=? AND p.is_active=1 AND
            (p.nationality_country_id=? OR EXISTS(SELECT 1 FROM player_citizenships pc WHERE pc.player_id=p.id AND pc.country_id=?))""",
            arrayOf(playerId,countryId,countryId)).use{it.moveToFirst()}
        require(eligible){"Pemain tidak memenuhi eligibility kewarganegaraan tim nasional."}
        val id="callup:$careerId:$countryId:$playerId:${seasonId ?: "camp"}"
        db.insertOrThrow("national_team_callups",null,ContentValues().apply {
            put("id",id);put("career_id",careerId);put("national_team_id",nationalId);put("player_id",playerId)
            if(seasonId!=null)put("competition_season_id",seasonId)
            put("status","CALLED");put("called_at",System.currentTimeMillis())
        })
        return id
    }

    fun decideCallup(careerId:Long,callupId:String,accept:Boolean) {
        val changed=writableDatabase.execSQL("UPDATE national_team_callups SET status=?,decision_at=? WHERE id=? AND career_id=? AND status='CALLED'",
            arrayOf(if(accept)"ACCEPTED" else "DECLINED",System.currentTimeMillis(),callupId,careerId))
        require(q(readableDatabase,"SELECT status FROM national_team_callups WHERE id=? AND career_id=?",arrayOf(callupId,careerId.toString()))!=null){"Panggilan tim nasional tidak ditemukan."}
    }

    fun nationalCallups(careerId:Long,countryId:String):List<Stage5Callup> {
        val rows=mutableListOf<Stage5Callup>()
        readableDatabase.rawQuery("""SELECT c.id,p.id,p.display_name,COALESCE(r.name,'Unassigned'),c.status
            FROM national_team_callups c JOIN national_teams n ON n.id=c.national_team_id
            JOIN players p ON p.id=c.player_id LEFT JOIN game_roles r ON r.id=p.primary_role_id
            WHERE c.career_id=? AND n.country_id=? ORDER BY c.called_at DESC""",arrayOf(careerId.toString(),countryId)).use { c ->
            while(c.moveToNext())rows+=Stage5Callup(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4))
        }
        return rows
    }

    fun createNationalEvent(name:String,scope:String,format:String,bestOf:Int,startsAt:Long,endsAt:Long):String {
        require(name.isNotBlank() && scope in setOf("GLOBAL","CONTINENTAL","REGIONAL","INVITATIONAL")){"Nama atau cakupan event tidak valid."}
        require(format in setOf("ROUND_ROBIN","GROUPS_KNOCKOUT","SINGLE_ELIMINATION","DOUBLE_ELIMINATION")){"Format event tidak valid."}
        require(bestOf in setOf(1,2,3,5,7,9) && endsAt>=startsAt){"Jadwal atau BO tidak valid."}
        val id="nte:${UUID.randomUUID()}"
        writableDatabase.insertOrThrow("national_events",null,ContentValues().apply {
            put("id",id);put("event_name",name.trim());put("scope_key",scope);put("format_key",format)
            put("best_of",bestOf);put("starts_at",startsAt);put("ends_at",endsAt);put("created_at",System.currentTimeMillis())
        })
        return id
    }

    fun registerNationalTeam(eventId:String,countryId:String,seed:Int=0) {
        val nationalId=ensureNationalTeam(countryId)
        writableDatabase.insertOrThrow("national_event_entries",null,ContentValues().apply {
            put("event_id",eventId);put("national_team_id",nationalId);put("seed",seed);put("status","ACTIVE")
        })
    }

    fun generateNationalEventSchedule(eventId:String):Int {
        val db=writableDatabase
        val event=db.rawQuery("SELECT starts_at,best_of,format_key FROM national_events WHERE id=?",arrayOf(eventId)).use { c ->
            require(c.moveToFirst()){"National event tidak ditemukan."};longArrayOf(c.getLong(0),c.getInt(1).toLong())
        }
        val teams=mutableListOf<String>()
        db.rawQuery("SELECT national_team_id FROM national_event_entries WHERE event_id=? AND status='ACTIVE' ORDER BY seed,national_team_id",arrayOf(eventId)).use { c -> while(c.moveToNext())teams+=c.getString(0) }
        require(teams.size>=2){"Minimal dua tim nasional diperlukan."}
        require(q(db,"SELECT COUNT(*) FROM national_event_results WHERE event_id=?",arrayOf(eventId))?.toIntOrNull()==0){"Jadwal event sudah dibuat."}
        val rounds=roundRobin(teams,1);var count=0
        db.beginTransaction()
        try {
            rounds.forEachIndexed { round,fixtures -> fixtures.forEachIndexed { index,pair ->
                val id="ntef:$eventId:${round+1}:${index+1}"
                db.insertOrThrow("national_event_results",null,ContentValues().apply {
                    put("id",id);put("event_id",eventId);put("home_national_team_id",pair.first);put("away_national_team_id",pair.second)
                    put("home_games",0);put("away_games",0);put("scheduled_at",event[0]+(round*86400000L)+(index*10800000L));put("status","SCHEDULED")
                });count++
            } }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return count
    }

    override fun close() { super.close() }
}
