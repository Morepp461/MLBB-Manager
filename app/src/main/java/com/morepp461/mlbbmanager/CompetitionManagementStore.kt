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
data class Stage5TeamOption(val id:String,val name:String,val organization:String,val country:String,val rosterCount:Int)
data class Stage5Standing(val teamId:String,val teamName:String,val played:Int,val wins:Int,val draws:Int,val losses:Int,val gameFor:Int,val gameAgainst:Int,val points:Int,val rank:Int,val groupKey:String?=null)
data class Stage5Fixture(val id:String,val stageName:String,val homeTeam:String,val awayTeam:String,val scheduledAt:Long,val status:String,val homeGames:Int?,val awayGames:Int?,val bestOf:Int,val roundLabel:String)
data class Stage5CalendarEvent(val id:String,val title:String,val eventType:String,val startsAt:Long,val endsAt:Long?,val timezone:String,val status:String)
data class Stage5NationalPlayer(val id:String,val name:String,val role:String,val country:String,val club:String?,val age:Int?)
data class Stage5Callup(val id:String,val playerId:String,val playerName:String,val role:String,val status:String)
data class Stage5NationalJobOffer(val id:String,val countryName:String,val salaryUsd:Long,val seasons:Int,val expiresAt:Long,val status:String)
data class Stage5NationalStanding(val nationalTeamId:String,val countryName:String,val played:Int,val wins:Int,val losses:Int,val points:Int,val gameDiff:Int,val rank:Int)
data class Stage5NationalEvent(val id:String,val name:String,val scope:String,val format:String,val bestOf:Int,val startsAt:Long,val endsAt:Long)
data class Stage5NationalEventMatch(val id:String,val home:String,val away:String,val homeGames:Int,val awayGames:Int,val scheduledAt:Long,val status:String)
data class Stage5BracketNode(val id:String,val round:String,val order:Int,val homeTeam:String?,val awayTeam:String?,val winnerTeam:String?,val status:String,val bestOf:Int)

class CompetitionManagementStore(context:Context):GameDatabase(context) {
    private fun q(db:SQLiteDatabase,sql:String,args:Array<String> = emptyArray(),fallback:String?=null):String? =
        db.rawQuery(sql,args).use { c -> if(c.moveToFirst()) c.getString(0) else fallback }

    fun countries():List<Pair<String,String>> {
        val rows=mutableListOf<Pair<String,String>>()
        readableDatabase.rawQuery("SELECT id,name FROM countries ORDER BY name",null).use { c ->
            while(c.moveToNext()) rows+=c.getString(0) to c.getString(1)
        }
        return rows
    }

    fun seasons():List<Stage5Season> {
        val rows=mutableListOf<Stage5Season>()
        readableDatabase.rawQuery("""SELECT s.id,c.id,c.name,s.season_label,s.starts_at,s.ends_at,
            COALESCE(p.format_key,'UNCONFIGURED'),COALESCE(p.verified,0),c.tier
            FROM competition_seasons s JOIN competitions c ON c.id=s.competition_id
            LEFT JOIN competition_format_profiles p ON p.competition_id=c.id
            WHERE c.is_active=1 ORDER BY COALESCE(s.starts_at,'0000-00-00') DESC,c.name""",null).use { c ->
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
        if(profile[0].startsWith("SWISS")) require(teams.size==16) { "Swiss profile ini membutuhkan tepat 16 tim terdaftar." }
        val existing=q(db,"SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id WHERE st.season_id=?",arrayOf(seasonId))?.toIntOrNull() ?: 0
        require(existing==0) { "Jadwal season ini sudah dibuat; jadwal tidak akan digandakan." }
        db.beginTransaction()
        try {
            teams.forEachIndexed { index,team ->
                db.insertWithOnConflict("competition_entries",null,ContentValues().apply {
                    put("season_id",seasonId);put("team_id",team.first);put("seed",index+1)
                    if(profile[3].toInt()>0) put("group_key",if(index < (teams.size+1)/2) "A" else "B")
                    put("registered_at",System.currentTimeMillis())
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
            val start=profile[5]?.let { runCatching{LocalDate.parse(it)}.getOrNull() } ?: LocalDate.now()
            val zone=ZoneId.of("Asia/Jakarta")
            var fixtureCount=0
            if(profile[0].startsWith("SWISS")) {
                val pairs=teams.sortedBy { it.first }.chunked(2).map { it[0].first to it[1].first }
                pairs.forEachIndexed { index,pair ->
                    fixtureCount+=insertFixture(db,seasonId,stageId,pair,start,1,index+1,profile[2].toInt(),"Swiss Round 1 • 0-0")
                }
            } else {
                val grouped=if(profile[3].toInt()>0) teams.chunked((teams.size+1)/2) else listOf(teams)
                grouped.forEachIndexed { groupIndex,group ->
                    val rounds=roundRobin(group.map{it.first},profile[1].toInt())
                    rounds.forEachIndexed { roundIndex,round ->
                        val day=start.plusDays((roundIndex*7L)+(groupIndex*2L))
                        round.forEachIndexed { matchIndex,pair ->
                            val label=if(profile[3].toInt()>0) "Group ${if(groupIndex==0) "A" else "B"} • Round ${roundIndex+1}" else "Round ${roundIndex+1}"
                            fixtureCount+=insertFixture(db,seasonId,stageId,pair,day,roundIndex+1,matchIndex+1,profile[2].toInt(),label,groupIndex+1)
                        }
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

    private fun insertFixture(db:SQLiteDatabase,seasonId:String,stageId:String,pair:Pair<String,String>,day:LocalDate,
                              round:Int,index:Int,bestOf:Int,label:String,group:Int=1):Int {
        val id="st5:$seasonId:g$group:r$round:m$index"
        val zone=ZoneId.of("Asia/Jakarta")
        val scheduled=ZonedDateTime.of(day.year,day.monthValue,day.dayOfMonth,19,0,0,0,zone).toInstant().toEpochMilli()
        db.insertOrThrow("fixtures",null,ContentValues().apply {
            put("id",id);put("stage_id",stageId);put("home_team_id",pair.first);put("away_team_id",pair.second)
            put("scheduled_at",scheduled);put("status","SCHEDULED")
        })
        db.insertOrThrow("fixture_metadata",null,ContentValues().apply {
            put("fixture_id",id);put("round_label",label);put("round_number",round);put("timezone_id","Asia/Jakarta")
            put("best_of",bestOf);put("event_type","MATCH")
        })
        val home=q(db,"SELECT name FROM teams WHERE id=?",arrayOf(pair.first)) ?: pair.first
        val away=q(db,"SELECT name FROM teams WHERE id=?",arrayOf(pair.second)) ?: pair.second
        db.insertOrThrow("calendar_events",null,ContentValues().apply {
            put("id","cal:$id");put("event_type","MATCH");put("title","$home vs $away")
            put("starts_at",scheduled);put("timezone_id","Asia/Jakarta");put("competition_season_id",seasonId)
            put("fixture_id",id);put("status","SCHEDULED");put("created_at",System.currentTimeMillis())
        })
        return 1
    }

    fun generateNextSwissRound(seasonId:String):Int {
        val db=writableDatabase
        val format=q(db,"SELECT p.format_key FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?",arrayOf(seasonId))
        require(format?.startsWith("SWISS")==true) { "Season ini tidak menggunakan Swiss System." }
        val stageId=q(db,"SELECT id FROM stages WHERE season_id=? ORDER BY stage_order LIMIT 1",arrayOf(seasonId)) ?: error("Stage Swiss tidak ditemukan.")
        val currentRound=q(db,"SELECT COALESCE(MAX(m.round_number),0) FROM fixture_metadata m JOIN fixtures f ON f.id=m.fixture_id JOIN stages st ON st.id=f.stage_id WHERE st.season_id=?",arrayOf(seasonId))?.toIntOrNull() ?: 0
        require(currentRound in 1..4) { "Tidak ada ronde Swiss berikutnya atau seluruh lima ronde sudah dijadwalkan." }
        val pending=q(db,"SELECT COUNT(*) FROM fixtures f JOIN fixture_metadata m ON m.fixture_id=f.id JOIN stages st ON st.id=f.stage_id WHERE st.season_id=? AND m.round_number=? AND f.status<>'COMPLETED'",arrayOf(seasonId,currentRound.toString()))?.toIntOrNull() ?: 0
        require(pending==0) { "Semua pertandingan ronde Swiss saat ini harus selesai sebelum ronde berikutnya dibuat." }
        val records=mutableListOf<Triple<String,Int,Int>>()
        db.rawQuery("SELECT team_id FROM competition_entries WHERE season_id=? AND entry_status='ACTIVE' ORDER BY seed",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) {
                val id=c.getString(0)
                val wins=q(db,"SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id JOIN fixture_results r ON r.fixture_id=f.id WHERE st.season_id=? AND r.winner_team_id=?",arrayOf(seasonId,id))?.toIntOrNull() ?: 0
                val losses=q(db,"SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id JOIN fixture_results r ON r.fixture_id=f.id WHERE st.season_id=? AND r.winner_team_id IS NOT NULL AND ((f.home_team_id=? AND r.winner_team_id<>?) OR (f.away_team_id=? AND r.winner_team_id<>?))",arrayOf(seasonId,id,id,id,id))?.toIntOrNull() ?: 0
                if(wins>=3) db.execSQL("UPDATE competition_entries SET entry_status='QUALIFIED' WHERE season_id=? AND team_id=?",arrayOf(seasonId,id))
                else if(losses>=3) db.execSQL("UPDATE competition_entries SET entry_status='ELIMINATED' WHERE season_id=? AND team_id=?",arrayOf(seasonId,id))
                else records+=Triple(id,wins,losses)
            }
        }
        require(records.size>=2 && records.size%2==0) { "Swiss pairing tidak dapat dibentuk dari jumlah peserta yang masih aktif." }
        val opponents=mutableMapOf<String,MutableSet<String>>()
        db.rawQuery("SELECT f.home_team_id,f.away_team_id FROM fixtures f JOIN stages st ON st.id=f.stage_id WHERE st.season_id=?",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) { opponents.getOrPut(c.getString(0)){mutableSetOf()}+=c.getString(1);opponents.getOrPut(c.getString(1)){mutableSetOf()}+=c.getString(0) }
        }
        val remaining=records.sortedWith(compareByDescending<Triple<String,Int,Int>>{it.second}.thenBy{it.third}.thenBy{it.first}).map{it.first}.toMutableList()
        val pairs=mutableListOf<Pair<String,String>>()
        while(remaining.isNotEmpty()) {
            val home=remaining.removeAt(0)
            val index=remaining.indexOfFirst { it !in (opponents[home] ?: emptySet()) }
            require(index>=0) { "Tidak ditemukan pairing tanpa rematch untuk ronde Swiss." }
            pairs+=home to remaining.removeAt(index)
        }
        val start=q(db,"SELECT starts_at FROM competition_seasons WHERE id=?",arrayOf(seasonId))?.let{runCatching{LocalDate.parse(it)}.getOrNull()} ?: LocalDate.now()
        val day=start.plusDays(currentRound*7L)
        db.beginTransaction()
        try {
            pairs.forEachIndexed { index,pair -> insertFixture(db,seasonId,stageId,pair,day,currentRound+1,index+1,5,"Swiss Round ${currentRound+1}") }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return pairs.size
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
        val draw = bestOf==2 && homeGames==1 && awayGames==1
        require(homeGames in 0..bestOf && awayGames in 0..bestOf && (homeGames!=awayGames || draw)) { "Skor game tidak valid untuk BO$bestOf." }
        require(draw || maxOf(homeGames,awayGames)==(bestOf/2+1)) { "Skor harus berakhir saat salah satu tim mencapai kemenangan seri." }
        val winner=if(draw) null else if(homeGames>awayGames) data[0] else data[1]
        db.beginTransaction()
        try {
            db.insertWithOnConflict("fixture_results",null,ContentValues().apply {
                put("fixture_id",fixtureId);put("home_games",homeGames);put("away_games",awayGames)
                if(winner!=null) put("winner_team_id",winner);put("result_status",if(draw) "DRAW" else "FINAL");put("recorded_at",System.currentTimeMillis());put("notes",notes)
            },SQLiteDatabase.CONFLICT_REPLACE)
            db.execSQL("UPDATE fixtures SET status='COMPLETED' WHERE id=?",arrayOf(fixtureId))
            db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE fixture_id=?",arrayOf(fixtureId))
            val format=q(db,"SELECT p.format_key FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?",arrayOf(data[4]))
            if(format?.startsWith("SWISS")==true) {
                listOf(data[0],data[1]).forEach { teamId ->
                    val wins=q(db,"SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id JOIN fixture_results r ON r.fixture_id=f.id WHERE st.season_id=? AND r.winner_team_id=?",arrayOf(data[4],teamId))?.toIntOrNull() ?: 0
                    val losses=q(db,"SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id JOIN fixture_results r ON r.fixture_id=f.id WHERE st.season_id=? AND r.winner_team_id IS NOT NULL AND ((f.home_team_id=? AND r.winner_team_id<>?) OR (f.away_team_id=? AND r.winner_team_id<>?))",arrayOf(data[4],teamId,teamId,teamId,teamId))?.toIntOrNull() ?: 0
                    if(wins>=3) db.execSQL("UPDATE competition_entries SET entry_status='QUALIFIED' WHERE season_id=? AND team_id=?",arrayOf(data[4],teamId))
                    else if(losses>=3) db.execSQL("UPDATE competition_entries SET entry_status='ELIMINATED' WHERE season_id=? AND team_id=?",arrayOf(data[4],teamId))
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun standings(seasonId:String):List<Stage5Standing> {
        val entries=mutableListOf<Stage5Standing>()
        val profile=readableDatabase.rawQuery("""SELECT p.win_points,p.draw_points,p.loss_points,p.close_loss_points,p.group_count
            FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?""",arrayOf(seasonId)).use { c ->
            if(c.moveToFirst()) intArrayOf(c.getInt(0),c.getInt(1),c.getInt(2),c.getInt(3),c.getInt(4)) else intArrayOf(1,0,0,0,0)
        }
        val teams=mutableListOf<Triple<String,String,String?>>()
        readableDatabase.rawQuery("""SELECT e.team_id,t.name,e.group_key FROM competition_entries e JOIN teams t ON t.id=e.team_id
            WHERE e.season_id=? AND e.entry_status NOT IN ('WITHDRAWN','DISQUALIFIED')""",arrayOf(seasonId)).use { c ->
            while(c.moveToNext())teams+=Triple(c.getString(0),c.getString(1),if(c.isNull(2))null else c.getString(2))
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
                    else { losses++;points+=if(own==1 && opp==2) profile[3] else profile[2] }
                }
            }
            entries+=Stage5Standing(team.first,team.second,played,wins,draws,losses,gf,ga,points,0,team.third)
        }
        val sorted=entries.sortedWith(compareBy<Stage5Standing>{it.groupKey ?: ""}.thenByDescending{it.points}
            .thenByDescending{it.gameFor-it.gameAgainst}.thenByDescending{it.wins}.thenBy{it.teamName})
        val ranks=mutableMapOf<String,Int>()
        return sorted.map { row ->
            val key=row.groupKey ?: "__ALL__"
            val rank=(ranks[key] ?: 0)+1
            ranks[key]=rank
            row.copy(rank=rank)
        }
    }

    fun buildPlayoffBracket(seasonId:String):Int {
        val db=writableDatabase
        val profile=db.rawQuery("""SELECT p.playoff_teams,p.playoff_format,p.verified,p.group_count
            FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?""",arrayOf(seasonId)).use { c ->
            require(c.moveToFirst()){"Format playoff belum tersedia."};arrayOf(c.getInt(0).toString(),c.getString(1),c.getInt(2).toString(),c.getInt(3).toString(),c.getInt(4).toString())
        }
        require(profile[2]=="1" && profile[0].toInt()>=4) { "Format playoff belum diverifikasi atau tidak memiliki slot playoff." }
        val stageId=q(db,"SELECT id FROM stages WHERE season_id=? ORDER BY stage_order DESC LIMIT 1",arrayOf(seasonId)) ?: error("Stage playoff tidak ditemukan.")
        val standings=standings(seasonId)
        val swiss=q(db,"SELECT p.format_key FROM competition_format_profiles p JOIN competition_seasons s ON s.competition_id=p.competition_id WHERE s.id=?",arrayOf(seasonId))?.startsWith("SWISS")==true
        val qualifiers=if(swiss) {
            val qualified=mutableSetOf<String>()
            db.rawQuery("SELECT team_id FROM competition_entries WHERE season_id=? AND entry_status='QUALIFIED'",arrayOf(seasonId)).use { c -> while(c.moveToNext())qualified+=c.getString(0) }
            standings.filter{it.teamId in qualified}.take(profile[0].toInt())
        } else if(profile[3].toInt()==2 && profile[0].toInt()==6) {
            val grouped=standings.groupBy{it.groupKey}
            val a=grouped["A"].orEmpty().sortedBy{it.rank}
            val b=grouped["B"].orEmpty().sortedBy{it.rank}
            require(a.size>=3 && b.size>=3){"Kedua group harus memiliki minimal tiga peserta."}
            listOf(a[0],b[0],a[1],b[1],a[2],b[2])
        } else standings.take(profile[0].toInt())
        require(qualifiers.size==profile[0].toInt() && qualifiers.all{it.played>0}) { "Regular season harus selesai dan seluruh slot playoff harus terisi." }
        require(q(db,"SELECT COUNT(*) FROM competition_bracket_nodes WHERE season_id=?",arrayOf(seasonId))?.toIntOrNull()==0) { "Bracket season ini sudah dibuat." }
        fun addNode(key:String,round:Int,order:Int,label:String,home:String?=null,away:String?=null,
                    homeSource:String?=null,homeOutcome:String?=null,awaySource:String?=null,awayOutcome:String?=null,bo:Int=5) {
            val id="br:$seasonId:$key:$order"
            db.insertOrThrow("competition_bracket_nodes",null,ContentValues().apply {
                put("id",id);put("season_id",seasonId);put("stage_id",stageId);put("bracket_key",key)
                put("round_order",round);put("match_order",order);put("round_label",label)
                if(home!=null)put("home_team_id",home);if(away!=null)put("away_team_id",away)
                if(homeSource!=null)put("home_source_node",homeSource)
                if(homeOutcome!=null)put("home_source_outcome",homeOutcome)
                if(awaySource!=null)put("away_source_node",awaySource)
                if(awayOutcome!=null)put("away_source_outcome",awayOutcome)
                put("best_of",bo);put("status",if(home!=null&&away!=null)"READY" else "PENDING")
            })
        }
        db.beginTransaction()
        try {
            if(profile[1]=="SINGLE_ELIMINATION" && qualifiers.size==8) {
                val qf=listOf(qualifiers[0].teamId to qualifiers[7].teamId,qualifiers[3].teamId to qualifiers[4].teamId,
                    qualifiers[2].teamId to qualifiers[5].teamId,qualifiers[1].teamId to qualifiers[6].teamId)
                qf.forEachIndexed { i,p -> addNode("QF",1,i+1,"Quarterfinal",p.first,p.second,bo=5) }
                addNode("SF",2,1,"Semifinal",homeSource="br:$seasonId:QF:1",homeOutcome="WINNER",awaySource="br:$seasonId:QF:2",awayOutcome="WINNER",bo=5)
                addNode("SF",2,2,"Semifinal",homeSource="br:$seasonId:QF:3",homeOutcome="WINNER",awaySource="br:$seasonId:QF:4",awayOutcome="WINNER",bo=5)
                addNode("GF",3,1,"Grand Final",homeSource="br:$seasonId:SF:1",homeOutcome="WINNER",awaySource="br:$seasonId:SF:2",awayOutcome="WINNER",bo=7)
                db.setTransactionSuccessful()
                return 7
            }
            require(qualifiers.size==6 && profile[1] in setOf("HYBRID_DOUBLE_ELIMINATION","DOUBLE_ELIMINATION")) {
                "Format bracket belum didukung untuk jumlah peserta atau tipe bracket ini."
            }
            val earlyBo=profile[4].toInt()
            addNode("R1",1,1,"Upper Quarterfinal",qualifiers[2].teamId,qualifiers[5].teamId,bo=earlyBo)
            addNode("R1",1,2,"Upper Quarterfinal",qualifiers[3].teamId,qualifiers[4].teamId,bo=earlyBo)
            addNode("U2",2,1,"Upper Semifinal",home=qualifiers[0].teamId,awaySource="br:$seasonId:R1:2",awayOutcome="WINNER",bo=earlyBo)
            addNode("U2",2,2,"Upper Semifinal",home=qualifiers[1].teamId,awaySource="br:$seasonId:R1:1",awayOutcome="WINNER",bo=earlyBo)
            addNode("UF",3,1,"Upper Final",homeSource="br:$seasonId:U2:1",homeOutcome="WINNER",awaySource="br:$seasonId:U2:2",awayOutcome="WINNER",bo=5)
            addNode("L1",2,1,"Lower Quarterfinal",homeSource="br:$seasonId:R1:1",homeOutcome="LOSER",awaySource="br:$seasonId:R1:2",awayOutcome="LOSER",bo=earlyBo)
            addNode("L2",3,1,"Lower Semifinal",homeSource="br:$seasonId:L1:1",homeOutcome="WINNER",awaySource="br:$seasonId:U2:1",awayOutcome="LOSER",bo=5)
            addNode("L3",4,1,"Lower Semifinal",homeSource="br:$seasonId:L2:1",homeOutcome="WINNER",awaySource="br:$seasonId:U2:2",awayOutcome="LOSER",bo=5)
            addNode("LF",5,1,"Lower Final",homeSource="br:$seasonId:L3:1",homeOutcome="WINNER",awaySource="br:$seasonId:UF:1",awayOutcome="LOSER",bo=5)
            addNode("GF",6,1,"Grand Final",homeSource="br:$seasonId:UF:1",homeOutcome="WINNER",awaySource="br:$seasonId:LF:1",awayOutcome="WINNER",bo=7)
            db.setTransactionSuccessful()
            return 9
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
            db.rawQuery("""SELECT id,home_source_node,home_source_outcome,away_source_node,away_source_outcome
                FROM competition_bracket_nodes WHERE home_source_node=? OR away_source_node=?""",arrayOf(nodeId,nodeId)).use { c ->
                while(c.moveToNext()) {
                    val target=c.getString(0)
                    val homeSource=!c.isNull(1)&&c.getString(1)==nodeId
                    val outcome=if(homeSource)c.getString(2) else c.getString(4)
                    val selected=if(outcome=="LOSER")loser else winner
                    if(homeSource) db.execSQL("UPDATE competition_bracket_nodes SET home_team_id=?,status=CASE WHEN away_team_id IS NOT NULL THEN 'READY' ELSE 'PENDING' END WHERE id=?",arrayOf(selected,target))
                    else db.execSQL("UPDATE competition_bracket_nodes SET away_team_id=?,status=CASE WHEN home_team_id IS NOT NULL THEN 'READY' ELSE 'PENDING' END WHERE id=?",arrayOf(selected,target))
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

    fun assignNationalStaff(countryId:String,staffId:String,role:String) {
        require(role in setOf("HEAD_COACH","ASSISTANT_COACH","ANALYST","TEAM_MANAGER","PERFORMANCE_COACH")){"Role staf tim nasional tidak valid."}
        val db=writableDatabase
        val nationalId=ensureNationalTeam(countryId)
        require(q(db,"SELECT 1 FROM staff WHERE id=?",arrayOf(staffId))!=null){"Staf tidak ditemukan."}
        val now=System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.execSQL("UPDATE national_team_staff SET ends_at=? WHERE national_team_id=? AND role_key=? AND ends_at IS NULL",arrayOf(now,nationalId,role))
            db.insertOrThrow("national_team_staff",null,ContentValues().apply {
                put("national_team_id",nationalId);put("staff_id",staffId);put("role_key",role);put("starts_at",now)
            })
            if(role=="HEAD_COACH") db.execSQL("UPDATE national_teams SET head_coach_staff_id=? WHERE id=?",arrayOf(staffId,nationalId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun offerNationalTeamJob(careerId:Long,countryId:String,salaryUsd:Long,contractSeasons:Int,expiresAt:Long):String {
        require(salaryUsd>=0 && contractSeasons in 1..6 && expiresAt>System.currentTimeMillis()){"Ketentuan tawaran tim nasional tidak valid."}
        val nationalId=ensureNationalTeam(countryId)
        val id="ntjob:${UUID.randomUUID()}"
        writableDatabase.insertOrThrow("national_team_job_offers",null,ContentValues().apply {
            put("id",id);put("career_id",careerId);put("national_team_id",nationalId);put("salary_usd",salaryUsd)
            put("contract_seasons",contractSeasons);put("offered_at",System.currentTimeMillis());put("expires_at",expiresAt);put("status","PENDING")
        })
        return id
    }

    fun nationalTeamJobOffers(careerId:Long):List<Stage5NationalJobOffer> {
        val rows=mutableListOf<Stage5NationalJobOffer>()
        readableDatabase.rawQuery("""SELECT o.id,c.name,o.salary_usd,o.contract_seasons,o.expires_at,o.status
            FROM national_team_job_offers o JOIN national_teams n ON n.id=o.national_team_id
            JOIN countries c ON c.id=n.country_id WHERE o.career_id=? ORDER BY o.offered_at DESC""",arrayOf(careerId.toString())).use { c ->
            while(c.moveToNext())rows+=Stage5NationalJobOffer(c.getString(0),c.getString(1),c.getLong(2),c.getInt(3),c.getLong(4),c.getString(5))
        }
        return rows
    }

    fun acceptNationalTeamJob(careerId:Long,offerId:String):String {
        val db=writableDatabase
        val offer=db.rawQuery("""SELECT national_team_id,salary_usd,contract_seasons,expires_at,status
            FROM national_team_job_offers WHERE id=? AND career_id=?""",arrayOf(offerId,careerId.toString())).use { c ->
            require(c.moveToFirst() && c.getString(4)=="PENDING" && c.getLong(3)>System.currentTimeMillis()){"Tawaran tim nasional sudah tidak berlaku."}
            arrayOf(c.getString(0),c.getLong(1).toString(),c.getInt(2).toString())
        }
        val id="ntappointment:${UUID.randomUUID()}"
        db.beginTransaction()
        try {
            db.execSQL("UPDATE national_team_appointments SET status='ENDED',ends_at=? WHERE career_id=? AND status='ACTIVE'",
                arrayOf(System.currentTimeMillis(),careerId))
            db.insertOrThrow("national_team_appointments",null,ContentValues().apply {
                put("id",id);put("career_id",careerId);put("national_team_id",offer[0]);put("salary_usd",offer[1].toLong())
                put("contract_seasons",offer[2].toInt());put("starts_at",System.currentTimeMillis());put("status","ACTIVE")
            })
            db.execSQL("UPDATE national_team_job_offers SET status='ACCEPTED' WHERE id=?",arrayOf(offerId))
            db.execSQL("UPDATE national_team_job_offers SET status='DECLINED' WHERE career_id=? AND id<>? AND status='PENDING'",
                arrayOf(careerId,offerId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return id
    }

    fun setRegistrationWindow(seasonId:String,opensAt:Long,closesAt:Long,rosterLockAt:Long,eligibilityJson:String="{}"):String {
        require(opensAt<=closesAt && closesAt<=rosterLockAt){"Rentang registrasi tidak valid."}
        val db=writableDatabase
        require(q(db,"SELECT 1 FROM competition_seasons WHERE id=?",arrayOf(seasonId))!=null){"Season tidak ditemukan."}
        val id="reg:$seasonId"
        db.beginTransaction()
        try {
            db.insertWithOnConflict("competition_registration_windows",null,ContentValues().apply {
                put("id",id);put("season_id",seasonId);put("opens_at",opensAt);put("closes_at",closesAt)
                put("roster_lock_at",rosterLockAt);put("eligibility_json",eligibilityJson)
            },SQLiteDatabase.CONFLICT_REPLACE)
            db.insertWithOnConflict("calendar_events",null,ContentValues().apply {
                put("id","cal:$id");put("event_type","REGISTRATION");put("title","Registration window • $seasonId")
                put("starts_at",opensAt);put("ends_at",closesAt);put("timezone_id","Asia/Jakarta")
                put("competition_season_id",seasonId);put("status","SCHEDULED");put("created_at",System.currentTimeMillis())
            },SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return id
    }

    fun eligibleTeams(seasonId:String):List<Stage5TeamOption> {
        val db=readableDatabase
        val rule=db.rawQuery("""SELECT c.country_id,c.region_id,c.tier,p.verified FROM competition_seasons s
            JOIN competitions c ON c.id=s.competition_id JOIN competition_format_profiles p ON p.competition_id=c.id
            WHERE s.id=?""",arrayOf(seasonId)).use { c ->
            require(c.moveToFirst()&&c.getInt(3)==1){"Aturan eligibility season belum terverifikasi."}
            arrayOf(if(c.isNull(0))null else c.getString(0),if(c.isNull(1))null else c.getString(1),c.getString(2))
        }
        val rows=mutableListOf<Stage5TeamOption>()
        db.rawQuery("""SELECT t.id,t.name,o.name,COALESCE(t.country_id,o.country_id),COUNT(m.player_id)
            FROM teams t JOIN organizations o ON o.id=t.organization_id
            LEFT JOIN team_roster_memberships m ON m.team_id=t.id AND m.left_at IS NULL
            WHERE t.is_active=1 AND t.team_type IN ('FIRST','ACADEMY')
            AND NOT EXISTS(SELECT 1 FROM competition_entries e WHERE e.season_id=? AND e.team_id=t.id)
            GROUP BY t.id,t.name,o.name,COALESCE(t.country_id,o.country_id)
            HAVING COUNT(m.player_id)>=5 ORDER BY o.name,t.name""",arrayOf(seasonId)).use { c ->
            while(c.moveToNext()) {
                val country=if(c.isNull(3))"" else c.getString(3)
                val type=q(db,"SELECT team_type FROM teams WHERE id=?",arrayOf(c.getString(0))) ?: "FIRST"
                val eligibleType=rule[2]=="DEVELOPMENT" || type=="FIRST"
                val eligibleCountry=when {
                    rule[0]!=null -> country==rule[0]
                    rule[1]!=null -> q(db,"SELECT region_id FROM countries WHERE id=?",arrayOf(country))==rule[1]
                    else -> true
                }
                if(eligibleType&&eligibleCountry) rows+=Stage5TeamOption(c.getString(0),c.getString(1),c.getString(2),country,c.getInt(4))
            }
        }
        return rows
    }

    fun registerTeamForSeason(seasonId:String,teamId:String) {
        val db=writableDatabase
        val rule=db.rawQuery("""SELECT c.country_id,c.region_id,c.tier,p.verified,w.opens_at,w.closes_at
            FROM competition_seasons s JOIN competitions c ON c.id=s.competition_id
            JOIN competition_format_profiles p ON p.competition_id=c.id
            LEFT JOIN competition_registration_windows w ON w.season_id=s.id WHERE s.id=?""",arrayOf(seasonId)).use { c ->
            require(c.moveToFirst() && c.getInt(3)==1){"Season belum memiliki aturan eligibility terverifikasi."}
            arrayOf(if(c.isNull(0))null else c.getString(0),if(c.isNull(1))null else c.getString(1),c.getString(2),
                if(c.isNull(4))null else c.getLong(4).toString(),if(c.isNull(5))null else c.getLong(5).toString())
        }
        val team=db.rawQuery("""SELECT t.team_type,t.is_active,COALESCE(t.country_id,o.country_id) FROM teams t
            JOIN organizations o ON o.id=t.organization_id WHERE t.id=?""",arrayOf(teamId)).use { c ->
            require(c.moveToFirst() && c.getInt(1)==1){"Tim tidak aktif atau tidak ditemukan."}
            arrayOf(c.getString(0),c.getString(2))
        }
        require(rule[2]=="DEVELOPMENT" || team[0]=="FIRST"){"Tim akademi tidak eligible untuk kompetisi profesional."}
        val country=team[1]
        if(rule[0]!=null) require(country==rule[0]){"Tim tidak memenuhi eligibility negara kompetisi."}
        else if(rule[1]!=null && country!=null) {
            val region=q(db,"SELECT region_id FROM countries WHERE id=?",arrayOf(country))
            require(region==rule[1]){"Tim tidak memenuhi eligibility region kompetisi."}
        }
        val now=System.currentTimeMillis()
        if(rule[3]!=null) require(now>=rule[3]!!.toLong() && now<=rule[4]!!.toLong()){"Pendaftaran kompetisi sedang ditutup."}
        val roster=mutableListOf<String>()
        db.rawQuery("SELECT player_id FROM team_roster_memberships WHERE team_id=? AND left_at IS NULL ORDER BY joined_at,player_id",arrayOf(teamId)).use { c ->
            while(c.moveToNext())roster+=c.getString(0)
        }
        require(roster.size>=5){"Tim harus memiliki minimal lima pemain aktif sebelum mendaftar."}
        roster.forEach { playerId ->
            val already=q(db,"SELECT 1 FROM roster_registrations WHERE team_id=? AND player_id=? AND competition_season_id=? AND released_at IS NULL",
                arrayOf(teamId,playerId,seasonId))
            if(already==null) db.insertOrThrow("roster_registrations",null,ContentValues().apply {
                put("id","stage5:$seasonId:$teamId:$playerId");put("team_id",teamId);put("player_id",playerId)
                put("competition_season_id",seasonId);put("registered_at",now)
            })
        }
        val org=q(db,"SELECT organization_id FROM teams WHERE id=?",arrayOf(teamId))
        require(q(db,"SELECT 1 FROM competition_entries e JOIN teams t ON t.id=e.team_id WHERE e.season_id=? AND t.organization_id=? AND e.entry_status='ACTIVE'",arrayOf(seasonId,org ?: ""))==null){"Organisasi sudah memiliki tim aktif pada kompetisi ini."}
        db.insertOrThrow("competition_entries",null,ContentValues().apply {
            put("season_id",seasonId);put("team_id",teamId);put("seed",0);put("registered_at",now)
        })
    }

    fun nationalEvents():List<Stage5NationalEvent> {
        val rows=mutableListOf<Stage5NationalEvent>()
        readableDatabase.rawQuery("SELECT id,event_name,scope_key,format_key,best_of,starts_at,ends_at FROM national_events ORDER BY starts_at DESC",null).use { c ->
            while(c.moveToNext())rows+=Stage5NationalEvent(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4),c.getLong(5),c.getLong(6))
        }
        return rows
    }

    fun nationalEventMatches(eventId:String):List<Stage5NationalEventMatch> {
        val rows=mutableListOf<Stage5NationalEventMatch>()
        readableDatabase.rawQuery("""SELECT r.id,h.display_name,a.display_name,r.home_games,r.away_games,r.scheduled_at,r.status
            FROM national_event_results r JOIN national_teams h ON h.id=r.home_national_team_id
            JOIN national_teams a ON a.id=r.away_national_team_id WHERE r.event_id=? ORDER BY r.scheduled_at""",arrayOf(eventId)).use { c ->
            while(c.moveToNext())rows+=Stage5NationalEventMatch(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4),c.getLong(5),c.getString(6))
        }
        return rows
    }

    fun nationalEventBracket(eventId:String):List<Stage5BracketNode> {
        val rows=mutableListOf<Stage5BracketNode>()
        readableDatabase.rawQuery("""SELECT b.id,b.round_label,h.display_name,a.display_name,w.display_name,b.status,b.best_of
            FROM national_event_bracket_nodes b LEFT JOIN national_teams h ON h.id=b.home_team_id
            LEFT JOIN national_teams a ON a.id=b.away_team_id LEFT JOIN national_teams w ON w.id=b.winner_team_id
            WHERE b.event_id=? ORDER BY b.round_order,b.match_order""",arrayOf(eventId)).use { c ->
            while(c.moveToNext())rows+=Stage5BracketNode(c.getString(0),c.getString(1),rows.size+1,
                if(c.isNull(2))null else c.getString(2),if(c.isNull(3))null else c.getString(3),
                if(c.isNull(4))null else c.getString(4),c.getString(5),c.getInt(6))
        }
        return rows
    }

    fun createNationalEvent(name:String,scope:String,format:String,bestOf:Int,startsAt:Long,endsAt:Long):String {
        require(name.isNotBlank() && scope in setOf("GLOBAL","CONTINENTAL","REGIONAL","INVITATIONAL")){"Nama atau cakupan event tidak valid."}
        require(format in setOf("ROUND_ROBIN","SINGLE_ELIMINATION","DOUBLE_ELIMINATION")){"Format event belum didukung oleh generator jadwal."}
        require(bestOf in setOf(1,2,3,5,7,9) && endsAt>=startsAt){"Jadwal atau BO tidak valid."}
        val id="nte:${UUID.randomUUID()}"
        val db=writableDatabase
        db.insertOrThrow("national_events",null,ContentValues().apply {
            put("id",id);put("event_name",name.trim());put("scope_key",scope);put("format_key",format)
            put("best_of",bestOf);put("starts_at",startsAt);put("ends_at",endsAt);put("created_at",System.currentTimeMillis())
        })
        db.insertOrThrow("calendar_events",null,ContentValues().apply {
            put("id","cal:$id");put("event_type","NATIONAL_EVENT");put("title",name.trim())
            put("starts_at",startsAt);put("ends_at",endsAt);put("timezone_id","Asia/Jakarta")
            put("status","SCHEDULED");put("details",id);put("created_at",System.currentTimeMillis())
        })
        return id
    }

    fun registerNationalTeam(eventId:String,countryId:String,seed:Int=0) {
        val db=writableDatabase
        require(q(db,"SELECT 1 FROM national_events WHERE id=?",arrayOf(eventId))!=null){"National event tidak ditemukan."}
        val nationalId=ensureNationalTeam(countryId)
        db.insertOrThrow("national_event_entries",null,ContentValues().apply {
            put("event_id",eventId);put("national_team_id",nationalId);put("seed",seed);put("status","ACTIVE")
        })
    }

    fun generateNationalEventSchedule(eventId:String):Int {
        val db=writableDatabase
        val event=db.rawQuery("SELECT starts_at,best_of,format_key FROM national_events WHERE id=?",arrayOf(eventId)).use { c ->
            require(c.moveToFirst()){"National event tidak ditemukan."}
            arrayOf(c.getLong(0).toString(),c.getInt(1).toString(),c.getString(2))
        }
        val teams=mutableListOf<String>()
        db.rawQuery("SELECT national_team_id FROM national_event_entries WHERE event_id=? AND status='ACTIVE' ORDER BY seed,national_team_id",arrayOf(eventId)).use { c -> while(c.moveToNext())teams+=c.getString(0) }
        require(teams.size>=2){"Minimal dua tim nasional diperlukan."}
        require(q(db,"SELECT COUNT(*) FROM national_event_results WHERE event_id=?",arrayOf(eventId))?.toIntOrNull()==0 &&
            q(db,"SELECT COUNT(*) FROM national_event_bracket_nodes WHERE event_id=?",arrayOf(eventId))?.toIntOrNull()==0){"Jadwal event sudah dibuat."}
        if(event[2]=="ROUND_ROBIN") {
            val rounds=roundRobin(teams,1);var count=0
            db.beginTransaction()
            try {
                rounds.forEachIndexed { round,fixtures -> fixtures.forEachIndexed { index,pair ->
                    val id="ntef:$eventId:${round+1}:${index+1}"
                    db.insertOrThrow("national_event_results",null,ContentValues().apply {
                        put("id",id);put("event_id",eventId);put("home_national_team_id",pair.first);put("away_national_team_id",pair.second)
                        put("home_games",0);put("away_games",0);put("scheduled_at",event[0].toLong()+(round*86400000L)+(index*10800000L));put("status","SCHEDULED")
                    })
                    db.insertOrThrow("calendar_events",null,ContentValues().apply {
                        put("id","cal:$id");put("event_type","NATIONAL_EVENT");put("title","National match • $eventId")
                        put("starts_at",event[0].toLong()+(round*86400000L)+(index*10800000L));put("timezone_id","Asia/Jakarta")
                        put("status","SCHEDULED");put("details",id);put("created_at",System.currentTimeMillis())
                    })
                    count++
                } }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
            return count
        }
        require(teams.size in setOf(4,8) && event[2] in setOf("SINGLE_ELIMINATION","DOUBLE_ELIMINATION")) {
            "Bracket nasional saat ini mendukung empat atau delapan tim."
        }
        fun node(id:String,round:Int,index:Int,label:String,home:String?=null,away:String?=null,
                 hs:String?=null,ho:String?=null,asrc:String?=null,ao:String?=null) {
            db.insertOrThrow("national_event_bracket_nodes",null,ContentValues().apply {
                put("id",id);put("event_id",eventId);put("round_order",round);put("match_order",index);put("round_label",label)
                if(home!=null)put("home_team_id",home);if(away!=null)put("away_team_id",away)
                if(hs!=null)put("home_source_node",hs);if(ho!=null)put("home_source_outcome",ho)
                if(asrc!=null)put("away_source_node",asrc);if(ao!=null)put("away_source_outcome",ao)
                put("best_of",event[1].toInt());put("status",if(home!=null&&away!=null)"READY" else "PENDING")
            })
        }
        db.beginTransaction()
        try {
            val prefix="nteb:$eventId:"
            if(event[2]=="SINGLE_ELIMINATION") {
                val pairs=if(teams.size==4) listOf(teams[0] to teams[3],teams[1] to teams[2]) else
                    listOf(teams[0] to teams[7],teams[3] to teams[4],teams[2] to teams[5],teams[1] to teams[6])
                pairs.forEachIndexed { i,p -> node("$prefix:QF:${i+1}",1,i+1,if(teams.size==4)"Semifinal" else "Quarterfinal",p.first,p.second) }
                if(teams.size==4) node("$prefix:GF:1",2,1,"Grand Final",hs="$prefix:QF:1",ho="WINNER",asrc="$prefix:QF:2",ao="WINNER")
                else {
                    node("$prefix:SF:1",2,1,"Semifinal",hs="$prefix:QF:1",ho="WINNER",asrc="$prefix:QF:2",ao="WINNER")
                    node("$prefix:SF:2",2,2,"Semifinal",hs="$prefix:QF:3",ho="WINNER",asrc="$prefix:QF:4",ao="WINNER")
                    node("$prefix:GF:1",3,1,"Grand Final",hs="$prefix:SF:1",ho="WINNER",asrc="$prefix:SF:2",ao="WINNER")
                }
            } else {
                require(teams.size==4){"Double elimination nasional mendukung empat tim pada versi ini."}
                node("$prefix:WB:1",1,1,"Upper Semifinal",teams[0],teams[3])
                node("$prefix:WB:2",1,2,"Upper Semifinal",teams[1],teams[2])
                node("$prefix:UF:1",2,1,"Upper Final",hs="$prefix:WB:1",ho="WINNER",asrc="$prefix:WB:2",ao="WINNER")
                node("$prefix:LS:1",2,2,"Lower Semifinal",hs="$prefix:WB:1",ho="LOSER",asrc="$prefix:WB:2",ao="LOSER")
                node("$prefix:LF:1",3,1,"Lower Final",hs="$prefix:UF:1",ho="LOSER",asrc="$prefix:LS:1",ao="WINNER")
                node("$prefix:GF:1",4,1,"Grand Final",hs="$prefix:UF:1",ho="WINNER",asrc="$prefix:LF:1",ao="WINNER")
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return q(db,"SELECT COUNT(*) FROM national_event_bracket_nodes WHERE event_id=?",arrayOf(eventId))?.toIntOrNull() ?: 0
    }

    fun recordNationalEventResult(resultId:String,homeGames:Int,awayGames:Int) {
        val db=writableDatabase
        val data=db.rawQuery("SELECT event_id,home_national_team_id,away_national_team_id,status FROM national_event_results WHERE id=?",arrayOf(resultId)).use { c ->
            require(c.moveToFirst() && c.getString(3)=="SCHEDULED"){"Pertandingan tim nasional tidak tersedia."}
            arrayOf(c.getString(0),c.getString(1),c.getString(2))
        }
        val bo=q(db,"SELECT best_of FROM national_events WHERE id=?",arrayOf(data[0]))?.toIntOrNull() ?: 3
        require(homeGames in 0..bo && awayGames in 0..bo && homeGames!=awayGames && maxOf(homeGames,awayGames)==bo/2+1){"Skor pertandingan nasional tidak valid."}
        val winner=if(homeGames>awayGames)data[1] else data[2]
        db.execSQL("UPDATE national_event_results SET home_games=?,away_games=?,winner_national_team_id=?,status='COMPLETED' WHERE id=?",
            arrayOf(homeGames,awayGames,winner,resultId))
        db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE details=?",arrayOf(resultId))
    }

    fun nationalEventStandings(eventId:String):List<Stage5NationalStanding> {
        val rows=mutableListOf<Stage5NationalStanding>()
        val teams=mutableListOf<Pair<String,String>>()
        readableDatabase.rawQuery("""SELECT e.national_team_id,c.name FROM national_event_entries e
            JOIN national_teams n ON n.id=e.national_team_id JOIN countries c ON c.id=n.country_id
            WHERE e.event_id=? AND e.status='ACTIVE'""",arrayOf(eventId)).use { c -> while(c.moveToNext())teams+=c.getString(0) to c.getString(1) }
        teams.forEach { team ->
            var played=0;var wins=0;var losses=0;var points=0;var diff=0
            readableDatabase.rawQuery("""SELECT r.home_national_team_id,r.away_national_team_id,r.home_games,r.away_games,r.winner_national_team_id
                FROM national_event_results r WHERE r.event_id=? AND r.status='COMPLETED' AND (r.home_national_team_id=? OR r.away_national_team_id=?)""",
                arrayOf(eventId,team.first,team.first)).use { c ->
                while(c.moveToNext()) {
                    val home=c.getString(0)==team.first
                    val own=if(home)c.getInt(2) else c.getInt(3);val opp=if(home)c.getInt(3) else c.getInt(2)
                    played++;diff+=own-opp
                    if(c.getString(4)==team.first){wins++;points+=3}else{losses++}
                }
            }
            rows+=Stage5NationalStanding(team.first,team.second,played,wins,losses,points,diff,0)
        }
        return rows.sortedWith(compareByDescending<Stage5NationalStanding>{it.points}.thenByDescending{it.gameDiff}.thenByDescending{it.wins}.thenBy{it.countryName})
            .mapIndexed{i,r->r.copy(rank=i+1)}
    }

    fun recordNationalBracketResult(nodeId:String,homeGames:Int,awayGames:Int) {
        val db=writableDatabase
        val node=db.rawQuery("SELECT home_team_id,away_team_id,best_of,status FROM national_event_bracket_nodes WHERE id=?",arrayOf(nodeId)).use { c ->
            require(c.moveToFirst()&&c.getString(3)=="READY"){"Bracket nasional belum siap."}
            arrayOf(c.getString(0),c.getString(1),c.getInt(2).toString())
        }
        val bo=node[2].toInt()
        require(homeGames in 0..bo && awayGames in 0..bo && homeGames!=awayGames && maxOf(homeGames,awayGames)==bo/2+1){"Skor bracket nasional tidak valid."}
        val winner=if(homeGames>awayGames)node[0] else node[1]
        val loser=if(homeGames>awayGames)node[1] else node[0]
        db.beginTransaction()
        try {
            db.execSQL("UPDATE national_event_bracket_nodes SET winner_team_id=?,loser_team_id=?,status='COMPLETED' WHERE id=?",arrayOf(winner,loser,nodeId))
            db.rawQuery("""SELECT id,home_source_node,home_source_outcome,away_source_node,away_source_outcome
                FROM national_event_bracket_nodes WHERE home_source_node=? OR away_source_node=?""",arrayOf(nodeId,nodeId)).use { c ->
                while(c.moveToNext()) {
                    val target=c.getString(0);val home=!c.isNull(1)&&c.getString(1)==nodeId
                    val outcome=if(home)c.getString(2) else c.getString(4)
                    val selected=if(outcome=="LOSER")loser else winner
                    if(home)db.execSQL("UPDATE national_event_bracket_nodes SET home_team_id=?,status=CASE WHEN away_team_id IS NOT NULL THEN 'READY' ELSE 'PENDING' END WHERE id=?",arrayOf(selected,target))
                    else db.execSQL("UPDATE national_event_bracket_nodes SET away_team_id=?,status=CASE WHEN home_team_id IS NOT NULL THEN 'READY' ELSE 'PENDING' END WHERE id=?",arrayOf(selected,target))
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun close() { super.close() }
}
