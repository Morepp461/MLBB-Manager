package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class MatchPlayerOption(val id:String,val name:String)
data class MatchHeroOption(val id:String,val name:String,val role:String)
data class MatchNationalOption(
    val id:String,val eventId:String,val eventName:String,val homeTeamId:String,val homeTeamName:String,
    val awayTeamId:String,val awayTeamName:String,val bestOf:Int,val status:String
)
data class MatchNationalBracketOption(
    val id:String,val eventId:String,val eventName:String,val roundLabel:String,val homeTeamId:String,
    val homeTeamName:String,val awayTeamId:String,val awayTeamName:String,val bestOf:Int,val status:String
)
data class MatchBracketOption(
    val id:String,val seasonId:String,val competitionName:String,val roundLabel:String,
    val homeTeamId:String,val homeTeamName:String,val awayTeamId:String,val awayTeamName:String,
    val bestOf:Int,val status:String
)
data class MatchFixtureOption(
    val id:String,val seasonId:String,val competitionName:String,val roundLabel:String,
    val homeTeamId:String,val homeTeamName:String,val awayTeamId:String,val awayTeamName:String,
    val scheduledAt:Long,val status:String,val bestOf:Int,val homeWins:Int?,val awayWins:Int?
)
data class MatchTimelineItem(val game:Int,val minute:Int,val lane:String,val kind:String,val description:String)
data class MatchTeamSummary(
    val kills:Int,val deaths:Int,val assists:Int,val gold:Int,val turrets:Int,
    val turtles:Int,val lords:Int,val baseHealth:Int,val damage:Int
)
data class MatchDraftAction(val game:Int,val teamName:String,val action:String,val heroName:String)
data class MatchPlayerSummary(
    val playerName:String,val heroName:String,val kills:Int,val deaths:Int,val assists:Int,
    val gold:Int,val damage:Int,val rating:Int
)
data class MatchSimulationSummary(
    val fixtureId:String,val homeName:String,val awayName:String,val winnerName:String,
    val homeWins:Int,val awayWins:Int,val isDraw:Boolean,val engineVersion:String,
    val homeStats:MatchTeamSummary,val awayStats:MatchTeamSummary,
    val homePlayers:List<MatchPlayerSummary>,val awayPlayers:List<MatchPlayerSummary>,
    val draft:List<MatchDraftAction>,val events:List<MatchTimelineItem>
)

private data class MatchHero(
    val id:String,val name:String,val role:String,val power:Int,val early:Int,val late:Int,
    val engage:Int,val pickoff:Int,val objective:Int
)
private data class MatchPlayer(
    val id:String,val name:String,val primaryRole:String,val secondaryRoles:Set<String>,
    val attributes:Map<String,Int>,val fatigue:Int,val morale:Int,val confidence:Int,
    val proficiency:Map<String,Int>
)
private data class MatchTeamInput(
    val id:String,val name:String,val players:List<MatchPlayer>,val playerData:IntArray,
    val heroSkills:IntArray,val meta:IntArray
)

class MatchEngineStore(context:Context):GameDatabase(context) {
    private val appContext=context.applicationContext
    private val roleOrder=listOf("exp","jungle","mid","gold","roam")
    private val roleCode=mapOf("exp" to 0,"jungle" to 1,"mid" to 2,"gold" to 3,"roam" to 4)
    private val philosophyCode=mapOf(
        "EARLY_AGGRESSION" to 0,"LATE_SCALING" to 1,"PICK_OFF" to 2,
        "TEAMFIGHT" to 3,"SPLIT_PUSH" to 4,"OBJECTIVE_CONTROL" to 5
    )
    private val philosophyNames=mapOf(
        "EARLY_AGGRESSION" to "Early aggression","LATE_SCALING" to "Late scaling",
        "PICK_OFF" to "Pick-off","TEAMFIGHT" to "Teamfight",
        "SPLIT_PUSH" to "Split push","OBJECTIVE_CONTROL" to "Objective control"
    )

    fun fixtures():List<MatchFixtureOption> {
        val rows=mutableListOf<MatchFixtureOption>()
        readableDatabase.rawQuery("""SELECT f.id,st.season_id,c.name,COALESCE(m.round_label,st.name),
            f.home_team_id,ht.name,f.away_team_id,at.name,COALESCE(f.scheduled_at,0),f.status,
            COALESCE(m.best_of,3),r.home_games,r.away_games
            FROM fixtures f JOIN stages st ON st.id=f.stage_id
            JOIN competition_seasons s ON s.id=st.season_id
            JOIN competitions c ON c.id=s.competition_id
            JOIN teams ht ON ht.id=f.home_team_id JOIN teams at ON at.id=f.away_team_id
            LEFT JOIN fixture_metadata m ON m.fixture_id=f.id
            LEFT JOIN fixture_results r ON r.fixture_id=f.id
            ORDER BY CASE f.status WHEN 'SCHEDULED' THEN 0 ELSE 1 END,f.scheduled_at,f.id
            LIMIT 100""",null).use { c ->
            while(c.moveToNext()) rows+=MatchFixtureOption(
                c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                c.getString(4),c.getString(5),c.getString(6),c.getString(7),
                c.getLong(8),c.getString(9),c.getInt(10),
                if(c.isNull(11)) null else c.getInt(11),
                if(c.isNull(12)) null else c.getInt(12)
            )
        }
        return rows
    }

    fun bracketMatches():List<MatchBracketOption> {
        val rows=mutableListOf<MatchBracketOption>()
        readableDatabase.rawQuery("""SELECT b.id,b.season_id,c.name,b.round_label,b.home_team_id,ht.name,
            b.away_team_id,at.name,b.best_of,b.status
            FROM competition_bracket_nodes b JOIN competition_seasons s ON s.id=b.season_id
            JOIN competitions c ON c.id=s.competition_id
            JOIN teams ht ON ht.id=b.home_team_id JOIN teams at ON at.id=b.away_team_id
            WHERE b.home_team_id IS NOT NULL AND b.away_team_id IS NOT NULL
            ORDER BY b.round_order,b.match_order""",null).use { c->
            while(c.moveToNext())rows+=MatchBracketOption(c.getString(0),c.getString(1),c.getString(2),
                c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getString(7),c.getInt(8),c.getString(9))
        }
        return rows
    }

    fun nationalMatches():List<MatchNationalOption> {
        val rows=mutableListOf<MatchNationalOption>()
        readableDatabase.rawQuery("""SELECT r.id,r.event_id,e.event_name,h.id,h.display_name,a.id,a.display_name,e.best_of,r.status
            FROM national_event_results r JOIN national_events e ON e.id=r.event_id
            JOIN national_teams h ON h.id=r.home_national_team_id JOIN national_teams a ON a.id=r.away_national_team_id
            ORDER BY CASE r.status WHEN 'SCHEDULED' THEN 0 ELSE 1 END,r.scheduled_at,r.id LIMIT 100""",null).use { c->
            while(c.moveToNext())rows+=MatchNationalOption(c.getString(0),c.getString(1),c.getString(2),
                c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getInt(7),c.getString(8))
        }
        return rows
    }

    fun nationalBracketMatches():List<MatchNationalBracketOption> {
        val rows=mutableListOf<MatchNationalBracketOption>()
        readableDatabase.rawQuery("""SELECT b.id,b.event_id,e.event_name,b.round_label,b.home_team_id,h.display_name,
            b.away_team_id,a.display_name,b.best_of,b.status
            FROM national_event_bracket_nodes b JOIN national_events e ON e.id=b.event_id
            LEFT JOIN national_teams h ON h.id=b.home_team_id LEFT JOIN national_teams a ON a.id=b.away_team_id
            WHERE b.home_team_id IS NOT NULL AND b.away_team_id IS NOT NULL
            ORDER BY b.round_order,b.match_order""",null).use { c->
            while(c.moveToNext())rows+=MatchNationalBracketOption(c.getString(0),c.getString(1),c.getString(2),
                c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getString(7),c.getInt(8),c.getString(9))
        }
        return rows
    }

    fun simulateNationalMatch(matchId:String,careerId:Long,seed:Long,speedMode:Int):MatchSimulationSummary {
        val db=writableDatabase
        val row=db.rawQuery("""SELECT r.event_id,r.home_national_team_id,h.display_name,
            r.away_national_team_id,a.display_name,e.best_of,r.status
            FROM national_event_results r JOIN national_events e ON e.id=r.event_id
            JOIN national_teams h ON h.id=r.home_national_team_id
            JOIN national_teams a ON a.id=r.away_national_team_id WHERE r.id=?""",arrayOf(matchId)).use { c->
            require(c.moveToFirst()) { "National event match tidak ditemukan." }
            arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),
                c.getInt(5).toString(),c.getString(6))
        }
        require(row[6]=="SCHEDULED") { "National event match ini bukan jadwal aktif." }
        return simulateNationalSource("national_event_match_id",matchId,row[0],row[1],row[2],row[3],row[4],
            row[5].toInt(),careerId,seed,speedMode,false)
    }

    fun simulateNationalBracketNode(nodeId:String,careerId:Long,seed:Long,speedMode:Int):MatchSimulationSummary {
        val db=writableDatabase
        val row=db.rawQuery("""SELECT b.event_id,b.home_team_id,h.display_name,b.away_team_id,a.display_name,
            b.best_of,b.status FROM national_event_bracket_nodes b
            JOIN national_teams h ON h.id=b.home_team_id JOIN national_teams a ON a.id=b.away_team_id
            WHERE b.id=?""",arrayOf(nodeId)).use { c->
            require(c.moveToFirst()) { "National playoff node tidak ditemukan." }
            arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),
                c.getInt(5).toString(),c.getString(6))
        }
        require(row[6]=="READY") { "National playoff match belum siap." }
        return simulateNationalSource("national_bracket_node_id",nodeId,row[0],row[1],row[2],row[3],row[4],
            row[5].toInt(),careerId,seed,speedMode,true)
    }

    private fun simulateNationalSource(
        sourceColumn:String,sourceId:String,eventId:String,homeId:String,homeName:String,
        awayId:String,awayName:String,bestOf:Int,careerId:Long,seed:Long,speedMode:Int,isBracket:Boolean
    ):MatchSimulationSummary {
        require(NativeBridge.isAvailable) { "Rust match engine tidak tersedia pada perangkat ini." }
        require(sourceColumn in setOf("national_event_match_id","national_bracket_node_id"))
        require(bestOf in 1..9 && (bestOf%2==1 || bestOf==2) && (!isBracket || bestOf%2==1)) { "National event BO format belum didukung." }
        autosaveCareer(careerId)
        val db=writableDatabase
        val heroes=loadHeroes(db)
        require(heroes.size>=20) { "Hero pool belum cukup untuk national draft." }
        val home=loadNationalTeam(db,homeId,careerId,heroes)
        val away=loadNationalTeam(db,awayId,careerId,heroes)
        val result=JSONObject(NativeBridge.simulateSeries(
            home.name,away.name,home.playerData,away.playerData,home.heroSkills,away.heroSkills,
            heroSpecs(heroes),home.meta,away.meta,seed,bestOf,speedMode
        ))
        require(!result.has("error")) { result.optString("error","National match simulation failed.") }
        val homeWins=result.getInt("homeWins")
        val awayWins=result.getInt("awayWins")
        val winnerKey=result.getString("winnerId")
        val isDraw=winnerKey=="DRAW"
        val winnerName=if(isDraw)"Draw" else if(winnerKey=="HOME")home.name else away.name
        val seriesId="match-series:"+UUID.randomUUID()
        val now=System.currentTimeMillis()
        val games=result.getJSONArray("games")
        val gameViews=(0 until games.length()).map{games.getJSONObject(it)}
        val events=mutableListOf<MatchTimelineItem>()
        gameViews.forEachIndexed { index,game->
            val timeline=game.getJSONArray("events")
            for(i in 0 until timeline.length()) {
                val event=timeline.getJSONObject(i)
                events+=MatchTimelineItem(index+1,event.getInt("minute"),event.getString("lane"),
                    event.getString("kind"),event.getString("description"))
            }
        }
        val last=gameViews.last()
        val snapshot=JSONObject().apply {
            put("sourceType",sourceColumn);put("sourceId",sourceId);put("eventId",eventId);put("seed",seed)
            put("bestOf",bestOf);put("homeTeamId",home.id);put("awayTeamId",away.id)
            put("homePlayers",JSONArray(home.players.map{it.id}));put("awayPlayers",JSONArray(away.players.map{it.id}))
            put("heroCatalog",JSONArray(heroes.map{it.id}))
            put("homePlayerData",JSONArray(home.playerData.toList()));put("awayPlayerData",JSONArray(away.playerData.toList()))
            put("homeHeroSkills",JSONArray(home.heroSkills.toList()));put("awayHeroSkills",JSONArray(away.heroSkills.toList()))
            put("heroSpecs",JSONArray(heroSpecs(heroes).toList()))
            put("homeMeta",JSONArray(home.meta.toList()));put("awayMeta",JSONArray(away.meta.toList()))
        }.toString()
        db.beginTransaction()
        try {
            db.insertOrThrow("match_series",null,ContentValues().apply {
                put("id",seriesId);put(sourceColumn,sourceId);put("career_id",careerId)
                put("home_team_id",home.id);put("away_team_id",away.id)
                if(!isDraw)put("winner_team_id",if(winnerKey=="HOME")home.id else away.id)
                put("best_of",bestOf);put("home_wins",homeWins);put("away_wins",awayWins)
                put("seed",seed);put("engine_version",result.optString("engineVersion","stage6-engine"))
                put("ruleset_version","national-event-v1");put("input_snapshot_json",snapshot);put("created_at",now)
            })
            persistGames(db,games,seriesId,home,away,heroes,now)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        val competitionStore=CompetitionManagementStore(appContext)
        try {
            if(isBracket) competitionStore.recordNationalBracketResult(sourceId,homeWins,awayWins)
            else if(isDraw) {
                db.execSQL("""UPDATE national_event_results SET home_games=?,away_games=?,
                    winner_national_team_id=NULL,status='COMPLETED' WHERE id=? AND status='SCHEDULED'""",
                    arrayOf(homeWins,awayWins,sourceId))
                db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE id=?",arrayOf("cal:"+sourceId))
            } else competitionStore.recordNationalEventResult(sourceId,homeWins,awayWins)
        } catch(error:Throwable) {
            db.delete("match_series","id=?",arrayOf(seriesId))
            throw error
        } finally { competitionStore.close() }
        autosaveCareer(careerId)
        return MatchSimulationSummary(
            (if(isBracket)"national-bracket:" else "national:")+sourceId,home.name,away.name,winnerName,
            homeWins,awayWins,isDraw,result.optString("engineVersion","stage6-engine"),
            teamSummary(last.getJSONObject("home")),teamSummary(last.getJSONObject("away")),
            playerSummaries(last.getJSONArray("homePlayers"),home,heroes),
            playerSummaries(last.getJSONArray("awayPlayers"),away,heroes),draftActions(games,home.name,away.name,heroes),events
        )
    }

    private fun autosaveCareer(careerId: Long) {
        val hasSave = readableDatabase.rawQuery("SELECT 1 FROM save_slots WHERE career_id=?", arrayOf(careerId.toString())).use { it.moveToFirst() }
        if (hasSave) Stage7SystemsStore(appContext).use { it.createSaveSnapshot(careerId, true) }
    }

    fun userTeam(careerId:Long):String? =
        readableDatabase.rawQuery("""SELECT t.id FROM career_context cc
            JOIN teams t ON t.organization_id=cc.current_organization_id AND t.team_type='FIRST' AND t.is_active=1
            WHERE cc.career_id=? AND cc.employment_status='EMPLOYED' LIMIT 1""",arrayOf(careerId.toString()))
            .use { c->if(c.moveToFirst()) c.getString(0) else null }

    fun userTeamPlayers(teamId:String):List<MatchPlayerOption> {
        val rows=mutableListOf<MatchPlayerOption>()
        readableDatabase.rawQuery("""SELECT p.id,p.display_name FROM team_roster_memberships m
            JOIN players p ON p.id=m.player_id WHERE m.team_id=? AND m.left_at IS NULL
            ORDER BY p.display_name""",arrayOf(teamId)).use{c->
            while(c.moveToNext())rows+=MatchPlayerOption(c.getString(0),c.getString(1))
        }
        return rows
    }

    fun heroOptions():List<MatchHeroOption> {
        val rows=mutableListOf<MatchHeroOption>()
        readableDatabase.rawQuery("""SELECT h.id,h.display_name,p.role_key FROM heroes h
            JOIN hero_role_profiles p ON p.hero_id=h.id WHERE h.is_active=1
            ORDER BY p.role_key,h.display_name""",null).use{c->
            while(c.moveToNext())rows+=MatchHeroOption(c.getString(0),c.getString(1),c.getString(2))
        }
        return rows
    }

    fun heroProficiency(playerId:String,heroId:String):Int =
        readableDatabase.rawQuery("SELECT proficiency FROM player_hero_proficiency WHERE player_id=? AND hero_id=?",
            arrayOf(playerId,heroId)).use{c->if(c.moveToFirst())c.getInt(0) else 25}

    fun setHeroProficiency(playerId:String,heroId:String,value:Int) {
        require(value in 1..100) { "Hero proficiency harus 1-100." }
        writableDatabase.insertWithOnConflict("player_hero_proficiency",null,ContentValues().apply {
            put("player_id",playerId);put("hero_id",heroId);put("proficiency",value);put("updated_at",System.currentTimeMillis())
        },SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun teamPhilosophy(teamId:String):String =
        readableDatabase.rawQuery("SELECT philosophy_key FROM team_tactics_profiles WHERE team_id=?",arrayOf(teamId))
            .use { c->if(c.moveToFirst()) c.getString(0) else "OBJECTIVE_CONTROL" }

    fun setTeamPhilosophy(teamId:String,philosophy:String) {
        require(philosophy in philosophyCode.keys) { "Filosofi permainan tidak valid." }
        val db=writableDatabase
        db.insertWithOnConflict("team_tactics_profiles",null,ContentValues().apply {
            put("team_id",teamId);put("philosophy_key",philosophy);put("updated_at",System.currentTimeMillis())
        },SQLiteDatabase.CONFLICT_IGNORE)
        db.execSQL("UPDATE team_tactics_profiles SET philosophy_key=?,updated_at=? WHERE team_id=?",
            arrayOf(philosophy,System.currentTimeMillis(),teamId))
    }

    fun philosophyLabel(key:String)=philosophyNames[key] ?: "Objective control"

    fun simulateFixture(fixtureId:String,careerId:Long,seed:Long,speedMode:Int):MatchSimulationSummary {
        require(NativeBridge.isAvailable) { "Rust match engine tidak tersedia pada perangkat ini." }
        val db=writableDatabase
        val fixture=db.rawQuery("""SELECT f.home_team_id,ht.name,f.away_team_id,at.name,
            COALESCE(m.best_of,3),f.status,st.season_id
            FROM fixtures f JOIN teams ht ON ht.id=f.home_team_id JOIN teams at ON at.id=f.away_team_id
            JOIN stages st ON st.id=f.stage_id LEFT JOIN fixture_metadata m ON m.fixture_id=f.id
            WHERE f.id=?""",arrayOf(fixtureId)).use { c->
            require(c.moveToFirst()) { "Fixture tidak ditemukan." }
            arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                c.getInt(4).toString(),c.getString(5),c.getString(6))
        }
        require(fixture[5]=="SCHEDULED") { "Fixture ini bukan jadwal yang menunggu simulasi." }
        autosaveCareer(careerId)
        val bestOf=fixture[4].toInt()
        require(bestOf in 1..9 && (bestOf%2==1 || bestOf==2)) { "Format BO" + bestOf + " belum didukung engine." }
        val heroes=loadHeroes(db)
        require(heroes.size>=20) { "Hero pool belum cukup untuk draft. Perbarui database game terlebih dahulu." }
        val managerTeam=userTeam(careerId)
        val home=loadTeam(db,fixture[0],fixture[1],heroes,managerTeam==fixture[0])
        val away=loadTeam(db,fixture[2],fixture[3],heroes,managerTeam==fixture[2])
        val resultText=NativeBridge.simulateSeries(
            home.name,away.name,home.playerData,away.playerData,
            home.heroSkills,away.heroSkills,heroSpecs(heroes),home.meta,away.meta,
            seed,bestOf,speedMode
        )
        val result=JSONObject(resultText)
        require(!result.has("error")) { result.optString("error","Simulasi pertandingan gagal.") }
        val homeWins=result.getInt("homeWins")
        val awayWins=result.getInt("awayWins")
        val winnerKey=result.getString("winnerId")
        val isDraw=winnerKey=="DRAW"
        val winnerName=if(isDraw) "Draw" else if(winnerKey=="HOME") home.name else away.name
        val seriesId="match-series:"+UUID.randomUUID()
        val now=System.currentTimeMillis()
        val gameViews=mutableListOf<JSONObject>()
        val timeline=mutableListOf<MatchTimelineItem>()
        val gameArray=result.getJSONArray("games")
        for(i in 0 until gameArray.length()) {
            val game=gameArray.getJSONObject(i)
            gameViews+=game
            val events=game.getJSONArray("events")
            for(e in 0 until events.length()) {
                val event=events.getJSONObject(e)
                timeline+=MatchTimelineItem(i+1,event.getInt("minute"),event.getString("lane"),
                    event.getString("kind"),event.getString("description"))
            }
        }
        val lastGame=gameViews.last()
        val homeFinal=teamSummary(lastGame.getJSONObject("home"))
        val awayFinal=teamSummary(lastGame.getJSONObject("away"))
        val homePlayerFinal=playerSummaries(lastGame.getJSONArray("homePlayers"),home,heroes)
        val awayPlayerFinal=playerSummaries(lastGame.getJSONArray("awayPlayers"),away,heroes)
        val inputSnapshot=JSONObject().apply {
            put("fixtureId",fixtureId);put("seasonId",fixture[6]);put("seed",seed)
            put("bestOf",bestOf);put("homeTeamId",home.id);put("awayTeamId",away.id)
            put("homePlayers",JSONArray(home.players.map{it.id}))
            put("awayPlayers",JSONArray(away.players.map{it.id}))
            put("heroCatalog",JSONArray(heroes.map{it.id}))
            put("homePlayerData",JSONArray(home.playerData.toList()));put("awayPlayerData",JSONArray(away.playerData.toList()))
            put("homeHeroSkills",JSONArray(home.heroSkills.toList()));put("awayHeroSkills",JSONArray(away.heroSkills.toList()))
            put("heroSpecs",JSONArray(heroSpecs(heroes).toList()))
            put("homeMeta",JSONArray(home.meta.toList()));put("awayMeta",JSONArray(away.meta.toList()))
            put("homePhilosophy",home.meta[0]);put("awayPhilosophy",away.meta[0])
        }.toString()

        db.beginTransaction()
        try {
            db.insertOrThrow("match_series",null,ContentValues().apply {
                put("id",seriesId);put("fixture_id",fixtureId);put("career_id",careerId)
                put("home_team_id",home.id);put("away_team_id",away.id)
                if(!isDraw) put("winner_team_id",if(winnerKey=="HOME") home.id else away.id)
                put("best_of",bestOf);put("home_wins",homeWins);put("away_wins",awayWins)
                put("seed",seed);put("engine_version",result.optString("engineVersion","stage6-engine"))
                put("ruleset_version",rulesVersion(db,fixture[6]));put("input_snapshot_json",inputSnapshot)
                put("created_at",now)
            })
            persistGames(db,gameArray,seriesId,home,away,heroes,now)
            recordFixtureResult(db,fixtureId,fixture[0],fixture[2],fixture[6],bestOf,homeWins,awayWins,isDraw,seriesId,now)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        autosaveCareer(careerId)
        return MatchSimulationSummary(
            fixtureId,home.name,away.name,winnerName,homeWins,awayWins,isDraw,
            result.optString("engineVersion","stage6-engine"),homeFinal,awayFinal,
            homePlayerFinal,awayPlayerFinal,draftActions(gameArray,home.name,away.name,heroes),timeline
        )
    }

    fun simulateBracketNode(nodeId:String,careerId:Long,seed:Long,speedMode:Int):MatchSimulationSummary {
        require(NativeBridge.isAvailable) { "Rust match engine tidak tersedia pada perangkat ini." }
        val db=writableDatabase
        val node=db.rawQuery("""SELECT b.season_id,b.home_team_id,ht.name,b.away_team_id,at.name,b.best_of,b.status
            FROM competition_bracket_nodes b JOIN teams ht ON ht.id=b.home_team_id
            JOIN teams at ON at.id=b.away_team_id WHERE b.id=?""",arrayOf(nodeId)).use { c->
            require(c.moveToFirst()) { "Bracket match tidak ditemukan." }
            arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),
                c.getInt(5).toString(),c.getString(6))
        }
        require(node[6]=="READY") { "Playoff match ini belum siap disimulasikan." }
        autosaveCareer(careerId)
        val bestOf=node[5].toInt()
        require(bestOf in setOf(1,3,5,7,9)) { "Format playoff BO" + bestOf + " belum didukung." }
        val heroes=loadHeroes(db)
        require(heroes.size>=20) { "Hero pool belum cukup untuk draft kompetitif." }
        val managerTeam=userTeam(careerId)
        val home=loadTeam(db,node[1],node[2],heroes,managerTeam==node[1])
        val away=loadTeam(db,node[3],node[4],heroes,managerTeam==node[3])
        val result=JSONObject(NativeBridge.simulateSeries(
            home.name,away.name,home.playerData,away.playerData,home.heroSkills,away.heroSkills,
            heroSpecs(heroes),home.meta,away.meta,seed,bestOf,speedMode
        ))
        require(!result.has("error")) { result.optString("error","Playoff simulation failed.") }
        val homeWins=result.getInt("homeWins")
        val awayWins=result.getInt("awayWins")
        val winnerKey=result.getString("winnerId")
        require(winnerKey!="DRAW") { "Playoff series tidak boleh berakhir draw." }
        val winnerName=if(winnerKey=="HOME")home.name else away.name
        val seriesId="match-series:"+UUID.randomUUID()
        val now=System.currentTimeMillis()
        val gameArray=result.getJSONArray("games")
        val timeline=mutableListOf<MatchTimelineItem>()
        val gameViews=mutableListOf<JSONObject>()
        for(i in 0 until gameArray.length()) {
            val game=gameArray.getJSONObject(i)
            gameViews+=game
            val events=game.getJSONArray("events")
            for(e in 0 until events.length()) {
                val event=events.getJSONObject(e)
                timeline+=MatchTimelineItem(i+1,event.getInt("minute"),event.getString("lane"),
                    event.getString("kind"),event.getString("description"))
            }
        }
        val last=gameViews.last()
        val summary=MatchSimulationSummary(
            "bracket:"+nodeId,home.name,away.name,winnerName,homeWins,awayWins,false,
            result.optString("engineVersion","stage6-engine"),teamSummary(last.getJSONObject("home")),
            teamSummary(last.getJSONObject("away")),
            playerSummaries(last.getJSONArray("homePlayers"),home,heroes),
            playerSummaries(last.getJSONArray("awayPlayers"),away,heroes),draftActions(gameArray,home.name,away.name,heroes),timeline
        )
        val snapshot=JSONObject().apply {
            put("bracketNodeId",nodeId);put("seasonId",node[0]);put("seed",seed);put("bestOf",bestOf)
            put("homeTeamId",home.id);put("awayTeamId",away.id)
            put("homePlayers",JSONArray(home.players.map{it.id}));put("awayPlayers",JSONArray(away.players.map{it.id}))
            put("heroCatalog",JSONArray(heroes.map{it.id}))
            put("homePlayerData",JSONArray(home.playerData.toList()));put("awayPlayerData",JSONArray(away.playerData.toList()))
            put("homeHeroSkills",JSONArray(home.heroSkills.toList()));put("awayHeroSkills",JSONArray(away.heroSkills.toList()))
            put("heroSpecs",JSONArray(heroSpecs(heroes).toList()))
            put("homeMeta",JSONArray(home.meta.toList()));put("awayMeta",JSONArray(away.meta.toList()))
            put("homePhilosophy",home.meta[0]);put("awayPhilosophy",away.meta[0])
        }.toString()
        db.beginTransaction()
        try {
            db.insertOrThrow("match_series",null,ContentValues().apply {
                put("id",seriesId);put("bracket_node_id",nodeId);put("career_id",careerId)
                put("home_team_id",home.id);put("away_team_id",away.id)
                put("winner_team_id",if(winnerKey=="HOME")home.id else away.id)
                put("best_of",bestOf);put("home_wins",homeWins);put("away_wins",awayWins)
                put("seed",seed);put("engine_version",result.optString("engineVersion","stage6-engine"))
                put("ruleset_version",rulesVersion(db,node[0]));put("input_snapshot_json",snapshot)
                put("created_at",now)
            })
            persistGames(db,gameArray,seriesId,home,away,heroes,now)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        val competitionStore=CompetitionManagementStore(appContext)
        try {
            competitionStore.recordBracketResult(nodeId,homeWins,awayWins)
        } catch(error:Throwable) {
            db.delete("match_series","id=?",arrayOf(seriesId))
            throw error
        } finally { competitionStore.close() }
        autosaveCareer(careerId)
        return summary
    }

    fun loadResult(fixtureId:String):MatchSimulationSummary? = loadSavedResult("fixture_id",fixtureId,fixtureId)

    fun loadBracketResult(nodeId:String):MatchSimulationSummary? = loadSavedResult("bracket_node_id",nodeId,"bracket:"+nodeId)
    fun loadNationalResult(matchId:String):MatchSimulationSummary? = loadSavedResult("national_event_match_id",matchId,"national:"+matchId)
    fun loadNationalBracketResult(nodeId:String):MatchSimulationSummary? = loadSavedResult("national_bracket_node_id",nodeId,"national-bracket:"+nodeId)

    private fun loadSavedResult(sourceColumn:String,sourceId:String,displayId:String):MatchSimulationSummary? {
        require(sourceColumn in setOf("fixture_id","bracket_node_id","national_event_match_id","national_bracket_node_id"))
        val db=readableDatabase
        val series=db.rawQuery("""SELECT s.id,s.home_team_id,COALESCE(ht.name,hn.display_name),s.away_team_id,
            COALESCE(at.name,an.display_name),s.winner_team_id,s.home_wins,s.away_wins,s.engine_version
            FROM match_series s
            LEFT JOIN teams ht ON ht.id=s.home_team_id LEFT JOIN national_teams hn ON hn.id=s.home_team_id
            LEFT JOIN teams at ON at.id=s.away_team_id LEFT JOIN national_teams an ON an.id=s.away_team_id
            WHERE s.$sourceColumn=?""",arrayOf(sourceId)).use { c->
            if(!c.moveToFirst())return null
            arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),
                if(c.isNull(5))null else c.getString(5),c.getInt(6).toString(),c.getInt(7).toString(),c.getString(8))
        }
        val lastGame=db.rawQuery("SELECT id FROM match_games WHERE series_id=? ORDER BY game_number DESC LIMIT 1",arrayOf(series[0]!!))
            .use{c->if(c.moveToFirst())c.getString(0) else return null}
        fun loadTeamStats(teamId:String):MatchTeamSummary? =
            db.rawQuery("""SELECT kills,deaths,assists,gold,turrets,turtles,lords,base_health,damage
                FROM match_team_stats WHERE game_id=? AND team_id=?""",arrayOf(lastGame,teamId)).use { c->
                if(c.moveToFirst())MatchTeamSummary(c.getInt(0),c.getInt(1),c.getInt(2),c.getInt(3),
                    c.getInt(4),c.getInt(5),c.getInt(6),c.getInt(7),c.getInt(8)) else null
            }
        val homeStats=loadTeamStats(series[1]!!) ?: return null
        val awayStats=loadTeamStats(series[3]!!) ?: return null
        fun loadPlayers(teamId:String):List<MatchPlayerSummary> {
            val rows=mutableListOf<MatchPlayerSummary>()
            db.rawQuery("""SELECT p.display_name,h.display_name,m.kills,m.deaths,m.assists,m.gold,m.damage,m.rating
                FROM match_player_stats m JOIN players p ON p.id=m.player_id
                JOIN heroes h ON h.id=m.hero_id WHERE m.game_id=? AND m.team_id=?
                ORDER BY p.display_name""",arrayOf(lastGame,teamId)).use { c->
                while(c.moveToNext())rows+=MatchPlayerSummary(c.getString(0),c.getString(1),c.getInt(2),
                    c.getInt(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getInt(7))
            }
            return rows
        }
        val draft=mutableListOf<MatchDraftAction>()
        db.rawQuery("""SELECT g.game_number,COALESCE(t.name,n.display_name),d.action_type,h.display_name
            FROM match_draft_actions d JOIN match_games g ON g.id=d.game_id
            LEFT JOIN teams t ON t.id=d.team_id LEFT JOIN national_teams n ON n.id=d.team_id
            JOIN heroes h ON h.id=d.hero_id WHERE g.series_id=? ORDER BY g.game_number,d.action_order""",
            arrayOf(series[0]!!)).use { c->
            while(c.moveToNext())draft+=MatchDraftAction(c.getInt(0),c.getString(1),c.getString(2),c.getString(3))
        }
        val timeline=mutableListOf<MatchTimelineItem>()
        db.rawQuery("""SELECT g.game_number,e.minute,e.lane_key,e.event_type,e.description
            FROM match_events e JOIN match_games g ON g.id=e.game_id
            WHERE g.series_id=? ORDER BY g.game_number,e.event_order""",arrayOf(series[0]!!)).use { c->
            while(c.moveToNext())timeline+=MatchTimelineItem(c.getInt(0),c.getInt(1),c.getString(2),c.getString(3),c.getString(4))
        }
        val isDraw=series[5]==null
        val winner=if(isDraw)"Draw" else if(series[5]==series[1])series[2]!! else series[4]!!
        return MatchSimulationSummary(displayId,series[2]!!,series[4]!!,winner,series[6]!!.toInt(),series[7]!!.toInt(),
            isDraw,series[8]!!,homeStats,awayStats,loadPlayers(series[1]!!),loadPlayers(series[3]!!),draft,timeline)
    }

    private fun persistGames(
        db:SQLiteDatabase,gameArray:JSONArray,seriesId:String,home:MatchTeamInput,away:MatchTeamInput,
        heroes:List<MatchHero>,now:Long
    ) {
        for(i in 0 until gameArray.length()) {
            val game=gameArray.getJSONObject(i)
            val gameId="match-game:"+UUID.randomUUID()
            val gameWinner=game.getString("winnerId")
            val homeStats=game.getJSONObject("home")
            val awayStats=game.getJSONObject("away")
            db.insertOrThrow("match_games",null,ContentValues().apply {
                put("id",gameId);put("series_id",seriesId);put("game_number",i+1)
                put("seed",game.getLong("seed"))
                put("winner_team_id",if(gameWinner=="HOME") home.id else away.id)
                put("duration_minutes",game.getInt("durationMinutes"))
                put("home_score",homeStats.getInt("kills")+homeStats.getInt("turrets")*2)
                put("away_score",awayStats.getInt("kills")+awayStats.getInt("turrets")*2)
                put("created_at",now)
            })
            insertTeamStats(db,gameId,home.id,"HOME",homeStats)
            insertTeamStats(db,gameId,away.id,"AWAY",awayStats)
            insertPlayerStats(db,gameId,home,game.getJSONArray("homePlayers"),heroes)
            insertPlayerStats(db,gameId,away,game.getJSONArray("awayPlayers"),heroes)
            insertDraft(db,gameId,game.getJSONArray("draft"),home.id,away.id,heroes)
            insertEvents(db,gameId,game.getJSONArray("events"))
        }
    }

    private fun loadHeroes(db:SQLiteDatabase):List<MatchHero> {
        val rows=mutableListOf<MatchHero>()
        db.rawQuery("""SELECT h.id,h.display_name,p.role_key,p.power,p.early,p.late,p.engage,p.pickoff,p.objective
            FROM heroes h JOIN hero_role_profiles p ON p.hero_id=h.id
            WHERE h.is_active=1 ORDER BY CASE p.role_key WHEN 'exp' THEN 0 WHEN 'jungle' THEN 1
            WHEN 'mid' THEN 2 WHEN 'gold' THEN 3 ELSE 4 END,h.display_name""",null).use { c->
            while(c.moveToNext()) rows+=MatchHero(c.getString(0),c.getString(1),c.getString(2),
                c.getInt(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getInt(7),c.getInt(8))
        }
        return rows
    }

    private fun loadTeam(db:SQLiteDatabase,teamId:String,teamName:String,heroes:List<MatchHero>,isUserControlled:Boolean):MatchTeamInput {
        val candidates=mutableListOf<MatchPlayer>()
        db.rawQuery("""SELECT p.id,p.display_name,COALESCE(p.primary_role_id,''),
            COALESCE(dp.fatigue,0),COALESCE(dp.morale,50),COALESCE(dp.confidence,50)
            FROM team_roster_memberships m JOIN players p ON p.id=m.player_id
            LEFT JOIN player_development_profiles dp ON dp.player_id=p.id
            WHERE m.team_id=? AND m.left_at IS NULL ORDER BY p.display_name""",arrayOf(teamId)).use { c->
            while(c.moveToNext()) {
                val id=c.getString(0)
                val attrs=mutableMapOf<String,Int>()
                db.rawQuery("SELECT attribute_key,value FROM player_attributes WHERE player_id=?",arrayOf(id)).use { a->
                    while(a.moveToNext()) attrs[a.getString(0)]=a.getInt(1)
                }
                val secondary=mutableSetOf<String>()
                db.rawQuery("""SELECT r.id FROM player_secondary_roles sr JOIN game_roles r ON r.id=sr.role_id
                    WHERE sr.player_id=?""",arrayOf(id)).use { a->while(a.moveToNext()) secondary+=a.getString(0) }
                val proficiency=mutableMapOf<String,Int>()
                db.rawQuery("SELECT hero_id,proficiency FROM player_hero_proficiency WHERE player_id=?",arrayOf(id)).use { a->
                    while(a.moveToNext()) proficiency[a.getString(0)]=a.getInt(1)
                }
                candidates+=MatchPlayer(id,c.getString(1),c.getString(2),secondary,attrs,
                    c.getInt(3),c.getInt(4),c.getInt(5),proficiency)
            }
        }
        require(candidates.size>=5) { "Tim " + teamName + " belum memiliki lima pemain roster." }
        val selected=mutableMapOf<String,MatchPlayer>()
        db.rawQuery("""SELECT m.role_key,m.player_id FROM team_lineup_members m
            JOIN team_roster_memberships r ON r.team_id=m.team_id AND r.player_id=m.player_id AND r.left_at IS NULL
            WHERE m.team_id=? AND m.member_type='STARTER' ORDER BY m.sort_order""",arrayOf(teamId)).use { c->
            while(c.moveToNext()) {
                val player=candidates.firstOrNull{it.id==c.getString(1)}
                if(player!=null) selected[c.getString(0)]=player
            }
        }
        if(!roleOrder.all{selected[it]!=null}) {
            selected.clear()
            val used=mutableSetOf<String>()
            roleOrder.forEach { role->
                val pick=candidates.filter{it.id !in used && (it.primaryRole==role || role in it.secondaryRoles)}
                    .maxByOrNull{overall(it)}
                    ?: candidates.filter{it.id !in used}.maxByOrNull{overall(it)}
                if(pick!=null) { selected[role]=pick;used+=pick.id }
            }
        }
        require(roleOrder.all{selected[it]!=null}) { "Lineup " + teamName + " tidak dapat memenuhi lima role." }
        val ordered=roleOrder.map{selected[it]!!}
        val playerData=IntArray(35)
        val skills=IntArray(5*heroes.size)
        ordered.forEachIndexed { index,p->
            val role=roleOrder[index]
            val mismatch=if(p.primaryRole==role || role in p.secondaryRoles) 0 else 15
            val offset=index*7
            playerData[offset]=roleCode.getValue(role)
            playerData[offset+1]=(average(p.attributes,listOf("micro","execution","reaction","precision"))-mismatch).coerceIn(1,100)
            playerData[offset+2]=(average(p.attributes,listOf("map_awareness","rotation","decision_making","objective_reading"))-mismatch).coerceIn(1,100)
            playerData[offset+3]=average(p.attributes,listOf("communication","coordination"))
            playerData[offset+4]=average(p.attributes,listOf("composure","confidence","discipline"))
            playerData[offset+5]=p.fatigue.coerceIn(0,100)
            playerData[offset+6]=((p.morale+p.confidence)/2).coerceIn(0,100)
            heroes.forEachIndexed { heroIndex,hero->
                skills[index*heroes.size+heroIndex]=p.proficiency[hero.id] ?: 0
            }
        }
        val storedPhilosophy=db.rawQuery("SELECT philosophy_key FROM team_tactics_profiles WHERE team_id=?",arrayOf(teamId)).use{c->
            if(c.moveToFirst())c.getString(0) else "OBJECTIVE_CONTROL"
        }
        val philosophy=if(isUserControlled) storedPhilosophy else {
            val teamplay=ordered.map{average(it.attributes,listOf("communication","coordination"))}.average().toInt()
            val mechanics=ordered.map{average(it.attributes,listOf("micro","execution","reaction","precision"))}.average().toInt()
            val tactics=ordered.map{average(it.attributes,listOf("map_awareness","rotation","decision_making","objective_reading"))}.average().toInt()
            when {
                teamplay>=75 -> "TEAMFIGHT"
                mechanics>=75 -> "PICK_OFF"
                tactics>=72 -> "OBJECTIVE_CONTROL"
                ordered.map{it.attributes["consistency"] ?: 50}.average()>=70 -> "LATE_SCALING"
                else -> "EARLY_AGGRESSION"
            }
        }
        val chemistry=db.rawQuery("SELECT score FROM team_chemistry WHERE team_id=?",arrayOf(teamId)).use{c->
            if(c.moveToFirst())c.getInt(0) else 50
        }
        val coachId=db.rawQuery("""SELECT staff_id FROM team_staff WHERE team_id=? AND ends_at IS NULL
            AND role IN ('HEAD_COACH','COACH') ORDER BY starts_at DESC LIMIT 1""",arrayOf(teamId)).use{c->
            if(c.moveToFirst())c.getString(0) else null
        }
        fun coachValue(key:String):Int {
            if(coachId==null)return 40
            return db.rawQuery("SELECT value FROM staff_attributes WHERE staff_id=? AND attribute_key=?",arrayOf(coachId,key)).use{c->
                if(c.moveToFirst())c.getInt(0).coerceIn(0,100) else 40
            }
        }
        val meta=intArrayOf(
            philosophyCode[philosophy] ?: 5,chemistry,
            coachValue("game_knowledge"),coachValue("analysis"),
            coachValue("leadership"),coachValue("development")
        )
        return MatchTeamInput(teamId,teamName,ordered,playerData,skills,meta)
    }

    private fun loadNationalTeam(
        db:SQLiteDatabase,teamId:String,careerId:Long,heroes:List<MatchHero>
    ):MatchTeamInput {
        val info=db.rawQuery("SELECT country_id,display_name,head_coach_staff_id FROM national_teams WHERE id=?",arrayOf(teamId)).use { c->
            require(c.moveToFirst()) { "National team tidak ditemukan." }
            arrayOf(c.getString(0),c.getString(1),if(c.isNull(2))null else c.getString(2))
        }
        val accepted=mutableSetOf<String>()
        db.rawQuery("""SELECT player_id FROM national_team_callups
            WHERE career_id=? AND national_team_id=? AND status='ACCEPTED'""",arrayOf(careerId.toString(),teamId)).use { c->
            while(c.moveToNext())accepted+=c.getString(0)
        }
        val candidates=mutableListOf<MatchPlayer>()
        db.rawQuery("""SELECT p.id,p.display_name,COALESCE(p.primary_role_id,''),
            COALESCE(dp.fatigue,0),COALESCE(dp.morale,50),COALESCE(dp.confidence,50)
            FROM players p LEFT JOIN player_development_profiles dp ON dp.player_id=p.id
            WHERE p.is_active=1 AND p.nationality_country_id=?
            ORDER BY p.display_name""",arrayOf(info[0]!!)).use { c->
            while(c.moveToNext()) {
                val id=c.getString(0)
                candidates+=loadMatchPlayer(db,id,c.getString(1),c.getString(2),c.getInt(3),c.getInt(4),c.getInt(5))
            }
        }
        val selectedPool=if(accepted.size>=5)candidates.filter{it.id in accepted}
            else candidates.sortedByDescending{if(it.id in accepted)1 else 0}
        require(selectedPool.size>=5) { "National team "+info[1]!!+" belum memiliki lima pemain berkewarganegaraan yang memenuhi syarat." }
        val selected=mutableMapOf<String,MatchPlayer>()
        val used=mutableSetOf<String>()
        roleOrder.forEach { role->
            val pick=selectedPool.filter{it.id !in used && (it.primaryRole==role || role in it.secondaryRoles)}
                .maxByOrNull{overall(it)}
                ?: selectedPool.filter{it.id !in used}.maxByOrNull{overall(it)}
            if(pick!=null){selected[role]=pick;used+=pick.id}
        }
        require(roleOrder.all{selected[it]!=null}) { "National team "+info[1]!!+" belum dapat memenuhi lima role." }
        val ordered=roleOrder.map{selected[it]!!}
        val playerData=IntArray(35)
        val skills=IntArray(5*heroes.size)
        ordered.forEachIndexed { index,p->
            val role=roleOrder[index]
            val mismatch=if(p.primaryRole==role || role in p.secondaryRoles)0 else 15
            val offset=index*7
            playerData[offset]=roleCode.getValue(role)
            playerData[offset+1]=(average(p.attributes,listOf("micro","execution","reaction","precision"))-mismatch).coerceIn(1,100)
            playerData[offset+2]=(average(p.attributes,listOf("map_awareness","rotation","decision_making","objective_reading"))-mismatch).coerceIn(1,100)
            playerData[offset+3]=average(p.attributes,listOf("communication","coordination"))
            playerData[offset+4]=average(p.attributes,listOf("composure","confidence","discipline"))
            playerData[offset+5]=p.fatigue.coerceIn(0,100)
            playerData[offset+6]=((p.morale+p.confidence)/2).coerceIn(0,100)
            heroes.forEachIndexed { heroIndex,hero->skills[index*heroes.size+heroIndex]=p.proficiency[hero.id] ?: 0 }
        }
        val teamplay=ordered.map{average(it.attributes,listOf("communication","coordination"))}.average().toInt()
        val mechanics=ordered.map{average(it.attributes,listOf("micro","execution","reaction","precision"))}.average().toInt()
        val tactics=ordered.map{average(it.attributes,listOf("map_awareness","rotation","decision_making","objective_reading"))}.average().toInt()
        val philosophy=when {
            teamplay>=75 -> "TEAMFIGHT"
            mechanics>=75 -> "PICK_OFF"
            tactics>=72 -> "OBJECTIVE_CONTROL"
            ordered.map{it.attributes["consistency"] ?: 50}.average()>=70 -> "LATE_SCALING"
            else -> "EARLY_AGGRESSION"
        }
        val coachId=db.rawQuery("""SELECT staff_id FROM national_team_staff
            WHERE national_team_id=? AND role_key='HEAD_COACH' AND ends_at IS NULL
            ORDER BY starts_at DESC LIMIT 1""",arrayOf(teamId)).use{c->
            if(c.moveToFirst())c.getString(0) else info[2]
        }
        fun coachValue(key:String):Int {
            if(coachId==null)return 40
            return db.rawQuery("SELECT value FROM staff_attributes WHERE staff_id=? AND attribute_key=?",arrayOf(coachId,key)).use{c->
                if(c.moveToFirst())c.getInt(0).coerceIn(0,100) else 40
            }
        }
        val meta=intArrayOf(philosophyCode[philosophy] ?: 5,50,coachValue("game_knowledge"),
            coachValue("analysis"),coachValue("leadership"),coachValue("development"))
        return MatchTeamInput(teamId,info[1]!!,ordered,playerData,skills,meta)
    }

    private fun loadMatchPlayer(
        db:SQLiteDatabase,id:String,name:String,primaryRole:String,fatigue:Int,morale:Int,confidence:Int
    ):MatchPlayer {
        val attrs=mutableMapOf<String,Int>()
        db.rawQuery("SELECT attribute_key,value FROM player_attributes WHERE player_id=?",arrayOf(id)).use { c->
            while(c.moveToNext())attrs[c.getString(0)]=c.getInt(1)
        }
        val secondary=mutableSetOf<String>()
        db.rawQuery("""SELECT r.id FROM player_secondary_roles sr JOIN game_roles r ON r.id=sr.role_id
            WHERE sr.player_id=?""",arrayOf(id)).use { c->while(c.moveToNext())secondary+=c.getString(0) }
        val proficiency=mutableMapOf<String,Int>()
        db.rawQuery("SELECT hero_id,proficiency FROM player_hero_proficiency WHERE player_id=?",arrayOf(id)).use { c->
            while(c.moveToNext())proficiency[c.getString(0)]=c.getInt(1)
        }
        return MatchPlayer(id,name,primaryRole,secondary,attrs,fatigue,morale,confidence,proficiency)
    }

    private fun overall(player:MatchPlayer)=player.attributes.values.average().toInt()
    private fun average(attrs:Map<String,Int>,keys:List<String>):Int {
        val values=keys.mapNotNull{attrs[it]}
        return if(values.isEmpty())50 else values.average().toInt().coerceIn(1,100)
    }
    private fun heroSpecs(heroes:List<MatchHero>):IntArray {
        val values=mutableListOf<Int>()
        heroes.forEach { h->values+=listOf(roleCode.getValue(h.role),h.power,h.early,h.late,h.engage,h.pickoff,h.objective) }
        return values.toIntArray()
    }
    private fun rulesVersion(db:SQLiteDatabase,seasonId:String):String =
        db.rawQuery("""SELECT r.rules_version FROM competition_seasons s
            JOIN competition_rules r ON r.id=s.rule_snapshot_id WHERE s.id=?""",arrayOf(seasonId))
            .use{c->if(c.moveToFirst())c.getString(0) else "unversioned"}

    private fun draftActions(games:JSONArray,homeName:String,awayName:String,heroes:List<MatchHero>):List<MatchDraftAction> {
        val rows=mutableListOf<MatchDraftAction>()
        for(gameIndex in 0 until games.length()) {
            val actions=games.getJSONObject(gameIndex).getJSONArray("draft")
            for(i in 0 until actions.length()) {
                val action=actions.getJSONObject(i)
                val heroIndex=action.getString("heroId").substringAfterLast('-').toIntOrNull() ?: 0
                val hero=heroes.getOrNull(heroIndex) ?: continue
                val team=if(action.getString("teamId")=="HOME")homeName else awayName
                rows+=MatchDraftAction(gameIndex+1,team,action.getString("action"),hero.name)
            }
        }
        return rows
    }

    private fun teamSummary(o:JSONObject)=MatchTeamSummary(
        o.getInt("kills"),o.getInt("deaths"),o.getInt("assists"),o.getInt("gold"),
        o.getInt("turrets"),o.getInt("turtles"),o.getInt("lords"),o.getInt("baseHealth"),o.getInt("damage")
    )
    private fun playerSummaries(a:JSONArray,team:MatchTeamInput,heroes:List<MatchHero>):List<MatchPlayerSummary> {
        val rows=mutableListOf<MatchPlayerSummary>()
        for(i in 0 until a.length()) {
            val p=a.getJSONObject(i)
            val heroIndex=p.getString("heroId").substringAfterLast('-').toIntOrNull() ?: 0
            rows+=MatchPlayerSummary(
                team.players.getOrNull(i)?.name ?: ("Player " + (i+1)),
                heroes.getOrNull(heroIndex)?.name ?: "Unknown hero",
                p.getInt("kills"),p.getInt("deaths"),p.getInt("assists"),p.getInt("gold"),p.getInt("damage"),p.getInt("rating")
            )
        }
        return rows
    }
    private fun insertTeamStats(db:SQLiteDatabase,gameId:String,teamId:String,side:String,o:JSONObject) {
        db.insertOrThrow("match_team_stats",null,ContentValues().apply {
            put("game_id",gameId);put("team_id",teamId);put("side_key",side)
            put("kills",o.getInt("kills"));put("deaths",o.getInt("deaths"));put("assists",o.getInt("assists"))
            put("gold",o.getInt("gold"));put("turrets",o.getInt("turrets"));put("turtles",o.getInt("turtles"))
            put("lords",o.getInt("lords"));put("base_health",o.getInt("baseHealth"));put("damage",o.getInt("damage"))
        })
    }
    private fun insertPlayerStats(db:SQLiteDatabase,gameId:String,team:MatchTeamInput,a:JSONArray,heroes:List<MatchHero>) {
        for(i in 0 until a.length()) {
            val p=a.getJSONObject(i)
            val heroIndex=p.getString("heroId").substringAfterLast('-').toIntOrNull() ?: 0
            val player=team.players.getOrNull(i) ?: continue
            val hero=heroes.getOrNull(heroIndex) ?: continue
            db.insertOrThrow("match_player_stats",null,ContentValues().apply {
                put("game_id",gameId);put("player_id",player.id);put("team_id",team.id);put("hero_id",hero.id)
                put("kills",p.getInt("kills"));put("deaths",p.getInt("deaths"));put("assists",p.getInt("assists"))
                put("gold",p.getInt("gold"));put("damage",p.getInt("damage"));put("rating",p.getInt("rating"))
            })
        }
    }
    private fun insertDraft(db:SQLiteDatabase,gameId:String,a:JSONArray,homeId:String,awayId:String,heroes:List<MatchHero>) {
        for(i in 0 until a.length()) {
            val action=a.getJSONObject(i)
            val heroIndex=action.getString("heroId").substringAfterLast('-').toIntOrNull() ?: 0
            val hero=heroes.getOrNull(heroIndex) ?: continue
            val team=if(action.getString("teamId")=="HOME")homeId else awayId
            db.insertOrThrow("match_draft_actions",null,ContentValues().apply {
                put("id","draft:"+UUID.randomUUID());put("game_id",gameId);put("action_order",i+1)
                put("team_id",team);put("action_type",action.getString("action"));put("hero_id",hero.id)
            })
        }
    }
    private fun insertEvents(db:SQLiteDatabase,gameId:String,a:JSONArray) {
        for(i in 0 until a.length()) {
            val event=a.getJSONObject(i)
            db.insertOrThrow("match_events",null,ContentValues().apply {
                put("id","match-event:"+UUID.randomUUID());put("game_id",gameId);put("event_order",i+1)
                put("minute",event.getInt("minute"));put("lane_key",event.getString("lane"))
                put("event_type",event.getString("kind"));put("description",event.getString("description"))
            })
        }
    }
    private fun recordFixtureResult(
        db:SQLiteDatabase,fixtureId:String,homeId:String,awayId:String,seasonId:String,bestOf:Int,
        homeWins:Int,awayWins:Int,isDraw:Boolean,seriesId:String,now:Long
    ) {
        val target=if(bestOf==2)1 else bestOf/2+1
        require(homeWins in 0..bestOf && awayWins in 0..bestOf) { "Skor seri tidak valid." }
        require(if(bestOf==2) homeWins+awayWins==2 else maxOf(homeWins,awayWins)==target) { "Simulasi belum mencapai hasil akhir BO" + bestOf + "." }
        require(isDraw==(bestOf==2 && homeWins==awayWins)) { "Status draw tidak konsisten dengan format." }
        val winner=if(isDraw)null else if(homeWins>awayWins)homeId else awayId
        db.insertWithOnConflict("fixture_results",null,ContentValues().apply {
            put("fixture_id",fixtureId);put("home_games",homeWins);put("away_games",awayWins)
            if(winner!=null)put("winner_team_id",winner)
            put("result_status",if(isDraw)"DRAW" else "FINAL")
            put("recorded_at",now);put("notes","Simulated by " + seriesId + "; deterministic replay available.")
        },SQLiteDatabase.CONFLICT_REPLACE)
        db.execSQL("UPDATE fixtures SET status='COMPLETED' WHERE id=?",arrayOf(fixtureId))
        db.execSQL("UPDATE calendar_events SET status='COMPLETED' WHERE fixture_id=?",arrayOf(fixtureId))
        val format=db.rawQuery("SELECT format_key FROM competition_format_profiles WHERE competition_id=(SELECT competition_id FROM competition_seasons WHERE id=?)",arrayOf(seasonId))
            .use{c->if(c.moveToFirst())c.getString(0) else ""}
        if(format.startsWith("SWISS")) {
            listOf(homeId,awayId).forEach { teamId->
                val wins=db.rawQuery("""SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id
                    JOIN fixture_results r ON r.fixture_id=f.id WHERE st.season_id=? AND r.winner_team_id=?""",arrayOf(seasonId,teamId))
                    .use{c->c.moveToFirst();c.getInt(0)}
                val losses=db.rawQuery("""SELECT COUNT(*) FROM fixtures f JOIN stages st ON st.id=f.stage_id
                    JOIN fixture_results r ON r.fixture_id=f.id WHERE st.season_id=? AND r.winner_team_id IS NOT NULL
                    AND ((f.home_team_id=? AND r.winner_team_id<>?) OR (f.away_team_id=? AND r.winner_team_id<>?))""",
                    arrayOf(seasonId,teamId,teamId,teamId,teamId)).use{c->c.moveToFirst();c.getInt(0)}
                if(wins>=3)db.execSQL("UPDATE competition_entries SET entry_status='QUALIFIED' WHERE season_id=? AND team_id=?",arrayOf(seasonId,teamId))
                else if(losses>=3)db.execSQL("UPDATE competition_entries SET entry_status='ELIMINATED' WHERE season_id=? AND team_id=?",arrayOf(seasonId,teamId))
            }
        }
    }
}
