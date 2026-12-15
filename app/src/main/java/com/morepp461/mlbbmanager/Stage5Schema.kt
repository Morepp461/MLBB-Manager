package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import java.security.MessageDigest

/**
 * Stage 5: competition rules snapshots, entries, schedules, standings, brackets,
 * global calendar and national-team registration. Official rule snapshots are
 * immutable per season; community packages cannot write these tables.
 */
internal object Stage5Schema {
    fun ensure(db: SQLiteDatabase) {
        val statements = listOf(
            """CREATE TABLE IF NOT EXISTS competition_format_profiles(
                competition_id TEXT PRIMARY KEY,
                format_key TEXT NOT NULL,
                regular_legs INTEGER NOT NULL CHECK(regular_legs BETWEEN 1 AND 2),
                regular_best_of INTEGER NOT NULL CHECK(regular_best_of BETWEEN 1 AND 9 AND regular_best_of%2=1 OR regular_best_of=2),
                win_points INTEGER NOT NULL DEFAULT 1 CHECK(win_points BETWEEN 0 AND 10),
                draw_points INTEGER NOT NULL DEFAULT 0 CHECK(draw_points BETWEEN 0 AND 10),
                loss_points INTEGER NOT NULL DEFAULT 0 CHECK(loss_points BETWEEN 0 AND 10),
                close_loss_points INTEGER NOT NULL DEFAULT 0 CHECK(close_loss_points BETWEEN 0 AND 10),
                playoff_teams INTEGER NOT NULL DEFAULT 0 CHECK(playoff_teams BETWEEN 0 AND 32),
                playoff_format TEXT NOT NULL DEFAULT 'NONE',
                playoff_early_best_of INTEGER NOT NULL DEFAULT 5 CHECK(playoff_early_best_of BETWEEN 1 AND 9 AND playoff_early_best_of%2=1 OR playoff_early_best_of=2),
                group_count INTEGER NOT NULL DEFAULT 0 CHECK(group_count BETWEEN 0 AND 16),
                verified INTEGER NOT NULL DEFAULT 0 CHECK(verified IN (0,1)),
                source_url TEXT NOT NULL,
                source_note TEXT NOT NULL DEFAULT '',
                rules_version TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                FOREIGN KEY(competition_id) REFERENCES competitions(id)
            )""",
            """CREATE TABLE IF NOT EXISTS competition_entries(
                season_id TEXT NOT NULL,
                team_id TEXT NOT NULL,
                seed INTEGER NOT NULL DEFAULT 0,
                group_key TEXT,
                entry_status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK(entry_status IN ('ACTIVE','WITHDRAWN','DISQUALIFIED','QUALIFIED','ELIMINATED')),
                registered_at INTEGER NOT NULL,
                PRIMARY KEY(season_id,team_id),
                FOREIGN KEY(season_id) REFERENCES competition_seasons(id) ON DELETE CASCADE,
                FOREIGN KEY(team_id) REFERENCES teams(id)
            )""",
            """CREATE TABLE IF NOT EXISTS fixture_results(
                fixture_id TEXT PRIMARY KEY,
                home_games INTEGER NOT NULL CHECK(home_games BETWEEN 0 AND 9),
                away_games INTEGER NOT NULL CHECK(away_games BETWEEN 0 AND 9),
                winner_team_id TEXT,
                result_status TEXT NOT NULL CHECK(result_status IN ('FINAL','DRAW','FORFEIT')),
                recorded_at INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                FOREIGN KEY(fixture_id) REFERENCES fixtures(id) ON DELETE CASCADE,
                FOREIGN KEY(winner_team_id) REFERENCES teams(id),
                CHECK(home_games<>away_games OR result_status='DRAW')
            )""",
            """CREATE TABLE IF NOT EXISTS fixture_metadata(
                fixture_id TEXT PRIMARY KEY,
                round_label TEXT NOT NULL DEFAULT '',
                round_number INTEGER NOT NULL DEFAULT 1 CHECK(round_number>=1),
                timezone_id TEXT NOT NULL DEFAULT 'Asia/Jakarta',
                venue TEXT,
                best_of INTEGER NOT NULL DEFAULT 3 CHECK(best_of BETWEEN 1 AND 9 AND best_of%2=1 OR best_of=2),
                registration_deadline INTEGER,
                event_type TEXT NOT NULL DEFAULT 'MATCH',
                FOREIGN KEY(fixture_id) REFERENCES fixtures(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS calendar_events(
                id TEXT PRIMARY KEY,
                career_id INTEGER,
                event_type TEXT NOT NULL CHECK(event_type IN ('COMPETITION','MATCH','REGISTRATION','TRANSFER_WINDOW','NATIONAL_CAMP','NATIONAL_EVENT','CUSTOM')),
                title TEXT NOT NULL,
                starts_at INTEGER NOT NULL,
                ends_at INTEGER,
                timezone_id TEXT NOT NULL DEFAULT 'Asia/Jakarta',
                competition_season_id TEXT,
                fixture_id TEXT,
                country_id TEXT,
                status TEXT NOT NULL DEFAULT 'SCHEDULED' CHECK(status IN ('SCHEDULED','COMPLETED','CANCELLED')),
                details TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(competition_season_id) REFERENCES competition_seasons(id) ON DELETE CASCADE,
                FOREIGN KEY(fixture_id) REFERENCES fixtures(id) ON DELETE CASCADE,
                FOREIGN KEY(country_id) REFERENCES countries(id)
            )""",
            """CREATE TABLE IF NOT EXISTS competition_registration_windows(
                id TEXT PRIMARY KEY,
                season_id TEXT NOT NULL,
                opens_at INTEGER NOT NULL,
                closes_at INTEGER NOT NULL,
                roster_lock_at INTEGER NOT NULL,
                eligibility_json TEXT NOT NULL DEFAULT '{}',
                FOREIGN KEY(season_id) REFERENCES competition_seasons(id) ON DELETE CASCADE,
                CHECK(opens_at<=closes_at AND closes_at<=roster_lock_at)
            )""",
            """CREATE TABLE IF NOT EXISTS competition_bracket_nodes(
                id TEXT PRIMARY KEY,
                season_id TEXT NOT NULL,
                stage_id TEXT NOT NULL,
                bracket_key TEXT NOT NULL,
                round_order INTEGER NOT NULL,
                match_order INTEGER NOT NULL,
                round_label TEXT NOT NULL,
                home_team_id TEXT,
                away_team_id TEXT,
                home_source_node TEXT,
                away_source_node TEXT,
                home_source_outcome TEXT CHECK(home_source_outcome IS NULL OR home_source_outcome IN ('WINNER','LOSER')),
                away_source_outcome TEXT CHECK(away_source_outcome IS NULL OR away_source_outcome IN ('WINNER','LOSER')),
                winner_team_id TEXT,
                loser_team_id TEXT,
                best_of INTEGER NOT NULL CHECK(best_of BETWEEN 1 AND 9 AND best_of%2=1 OR best_of=2),
                status TEXT NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','READY','COMPLETED','BYE')),
                UNIQUE(season_id,bracket_key,round_order,match_order),
                FOREIGN KEY(season_id) REFERENCES competition_seasons(id) ON DELETE CASCADE,
                FOREIGN KEY(stage_id) REFERENCES stages(id) ON DELETE CASCADE,
                FOREIGN KEY(home_team_id) REFERENCES teams(id),
                FOREIGN KEY(away_team_id) REFERENCES teams(id),
                FOREIGN KEY(home_source_node) REFERENCES competition_bracket_nodes(id),
                FOREIGN KEY(away_source_node) REFERENCES competition_bracket_nodes(id),
                FOREIGN KEY(winner_team_id) REFERENCES teams(id),
                FOREIGN KEY(loser_team_id) REFERENCES teams(id)
            )""",
            """CREATE TABLE IF NOT EXISTS national_teams(
                id TEXT PRIMARY KEY,
                country_id TEXT NOT NULL UNIQUE,
                display_name TEXT NOT NULL,
                head_coach_staff_id TEXT,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(country_id) REFERENCES countries(id),
                FOREIGN KEY(head_coach_staff_id) REFERENCES staff(id)
            )""",
            """CREATE TABLE IF NOT EXISTS national_team_staff(
                national_team_id TEXT NOT NULL,
                staff_id TEXT NOT NULL,
                role_key TEXT NOT NULL CHECK(role_key IN ('HEAD_COACH','ASSISTANT_COACH','ANALYST','TEAM_MANAGER','PERFORMANCE_COACH')),
                starts_at INTEGER NOT NULL,
                ends_at INTEGER,
                PRIMARY KEY(national_team_id,staff_id,role_key,starts_at),
                FOREIGN KEY(national_team_id) REFERENCES national_teams(id) ON DELETE CASCADE,
                FOREIGN KEY(staff_id) REFERENCES staff(id),
                CHECK(ends_at IS NULL OR ends_at>=starts_at)
            )""",
            """CREATE TABLE IF NOT EXISTS national_team_job_offers(
                id TEXT PRIMARY KEY,
                career_id INTEGER NOT NULL,
                national_team_id TEXT NOT NULL,
                salary_usd INTEGER NOT NULL DEFAULT 0 CHECK(salary_usd>=0),
                contract_seasons INTEGER NOT NULL CHECK(contract_seasons BETWEEN 1 AND 6),
                offered_at INTEGER NOT NULL,
                expires_at INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','ACCEPTED','DECLINED','EXPIRED')),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(national_team_id) REFERENCES national_teams(id) ON DELETE CASCADE,
                CHECK(expires_at>offered_at)
            )""",
            """CREATE TABLE IF NOT EXISTS national_team_appointments(
                id TEXT PRIMARY KEY,
                career_id INTEGER NOT NULL,
                national_team_id TEXT NOT NULL,
                salary_usd INTEGER NOT NULL DEFAULT 0 CHECK(salary_usd>=0),
                contract_seasons INTEGER NOT NULL CHECK(contract_seasons BETWEEN 1 AND 6),
                starts_at INTEGER NOT NULL,
                ends_at INTEGER,
                status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','ENDED')),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(national_team_id) REFERENCES national_teams(id) ON DELETE CASCADE,
                CHECK(ends_at IS NULL OR ends_at>=starts_at)
            )""",
            """CREATE TABLE IF NOT EXISTS national_team_callups(
                id TEXT PRIMARY KEY,
                career_id INTEGER NOT NULL,
                national_team_id TEXT NOT NULL,
                player_id TEXT NOT NULL,
                competition_season_id TEXT,
                status TEXT NOT NULL DEFAULT 'CALLED' CHECK(status IN ('CALLED','ACCEPTED','DECLINED','RELEASED')),
                called_at INTEGER NOT NULL,
                decision_at INTEGER,
                notes TEXT NOT NULL DEFAULT '',
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(national_team_id) REFERENCES national_teams(id) ON DELETE CASCADE,
                FOREIGN KEY(player_id) REFERENCES players(id),
                FOREIGN KEY(competition_season_id) REFERENCES competition_seasons(id),
                UNIQUE(career_id,national_team_id,player_id,competition_season_id)
            )""",
            """CREATE TABLE IF NOT EXISTS national_events(
                id TEXT PRIMARY KEY,
                event_name TEXT NOT NULL,
                scope_key TEXT NOT NULL CHECK(scope_key IN ('GLOBAL','CONTINENTAL','REGIONAL','INVITATIONAL')),
                format_key TEXT NOT NULL CHECK(format_key IN ('ROUND_ROBIN','GROUPS_KNOCKOUT','SINGLE_ELIMINATION','DOUBLE_ELIMINATION')),
                best_of INTEGER NOT NULL DEFAULT 3 CHECK(best_of BETWEEN 1 AND 9 AND best_of%2=1 OR best_of=2),
                starts_at INTEGER NOT NULL,
                ends_at INTEGER NOT NULL,
                timezone_id TEXT NOT NULL DEFAULT 'Asia/Jakarta',
                rules_json TEXT NOT NULL DEFAULT '{}',
                created_at INTEGER NOT NULL,
                CHECK(ends_at>=starts_at)
            )""",
            """CREATE TABLE IF NOT EXISTS national_event_entries(
                event_id TEXT NOT NULL,
                national_team_id TEXT NOT NULL,
                seed INTEGER NOT NULL DEFAULT 0,
                group_key TEXT,
                status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','WITHDRAWN','QUALIFIED','ELIMINATED')),
                PRIMARY KEY(event_id,national_team_id),
                FOREIGN KEY(event_id) REFERENCES national_events(id) ON DELETE CASCADE,
                FOREIGN KEY(national_team_id) REFERENCES national_teams(id)
            )""",
            """CREATE TABLE IF NOT EXISTS national_event_results(
                id TEXT PRIMARY KEY,
                event_id TEXT NOT NULL,
                home_national_team_id TEXT NOT NULL,
                away_national_team_id TEXT NOT NULL,
                home_games INTEGER NOT NULL CHECK(home_games BETWEEN 0 AND 9),
                away_games INTEGER NOT NULL CHECK(away_games BETWEEN 0 AND 9),
                scheduled_at INTEGER NOT NULL,
                winner_national_team_id TEXT,
                status TEXT NOT NULL DEFAULT 'SCHEDULED' CHECK(status IN ('SCHEDULED','COMPLETED','CANCELLED')),
                FOREIGN KEY(event_id) REFERENCES national_events(id) ON DELETE CASCADE,
                FOREIGN KEY(home_national_team_id) REFERENCES national_teams(id),
                FOREIGN KEY(away_national_team_id) REFERENCES national_teams(id),
                FOREIGN KEY(winner_national_team_id) REFERENCES national_teams(id),
                CHECK(home_national_team_id<>away_national_team_id)
            )""",
            """CREATE TABLE IF NOT EXISTS national_event_bracket_nodes(
                id TEXT PRIMARY KEY,
                event_id TEXT NOT NULL,
                round_order INTEGER NOT NULL,
                match_order INTEGER NOT NULL,
                round_label TEXT NOT NULL,
                home_team_id TEXT,
                away_team_id TEXT,
                home_source_node TEXT,
                away_source_node TEXT,
                home_source_outcome TEXT CHECK(home_source_outcome IS NULL OR home_source_outcome IN ('WINNER','LOSER')),
                away_source_outcome TEXT CHECK(away_source_outcome IS NULL OR away_source_outcome IN ('WINNER','LOSER')),
                winner_team_id TEXT,
                loser_team_id TEXT,
                best_of INTEGER NOT NULL CHECK(best_of BETWEEN 1 AND 9 AND best_of%2=1 OR best_of=2),
                status TEXT NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','READY','COMPLETED')),
                UNIQUE(event_id,round_order,match_order),
                FOREIGN KEY(event_id) REFERENCES national_events(id) ON DELETE CASCADE,
                FOREIGN KEY(home_team_id) REFERENCES national_teams(id),
                FOREIGN KEY(away_team_id) REFERENCES national_teams(id),
                FOREIGN KEY(home_source_node) REFERENCES national_event_bracket_nodes(id),
                FOREIGN KEY(away_source_node) REFERENCES national_event_bracket_nodes(id),
                FOREIGN KEY(winner_team_id) REFERENCES national_teams(id),
                FOREIGN KEY(loser_team_id) REFERENCES national_teams(id)
            )""",
            "CREATE INDEX IF NOT EXISTS idx_competition_entries_season ON competition_entries(season_id,entry_status,seed)",
            "CREATE INDEX IF NOT EXISTS idx_fixture_results_winner ON fixture_results(winner_team_id,recorded_at)",
            "CREATE INDEX IF NOT EXISTS idx_calendar_events_time ON calendar_events(starts_at,ends_at,event_type)",
            "CREATE INDEX IF NOT EXISTS idx_national_callups_career ON national_team_callups(career_id,national_team_id,status)",
            "CREATE INDEX IF NOT EXISTS idx_national_job_offers_career ON national_team_job_offers(career_id,status,expires_at)",
            "CREATE INDEX IF NOT EXISTS idx_bracket_season_round ON competition_bracket_nodes(season_id,bracket_key,round_order,match_order)"
        )
        statements.forEach(db::execSQL)
        seedFormatProfiles(db)
        db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(11,?,?,?)",
            arrayOf("Stage 5 competitions calendar and national teams",System.currentTimeMillis(),"stage5-competition-calendar-national-v1"))
    }

    private fun seedFormatProfiles(db: SQLiteDatabase) {
        db.insertWithOnConflict("data_sources",null,ContentValues().apply {
            put("source_id","source:stage5-competition-formats")
            put("source_name","Liquipedia Mobile Legends competition format references")
            put("source_url","https://liquipedia.net/mobilelegends/")
            put("license_id","CC-BY-SA-3.0")
            put("retrieved_at",System.currentTimeMillis())
            put("notes","Factual format summaries are attributed to the linked competition pages under CC BY-SA 3.0. These are game-shipped, version-frozen rules snapshots; community database packages cannot edit competition rules or slots.")
        },SQLiteDatabase.CONFLICT_IGNORE)
        val profiles = listOf(
            Profile("mpl-id","MPL_DOUBLE_RR_HYBRID",2,3,1,0,0,0,6,"HYBRID_DOUBLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MPL/Indonesia/Season_18","Double round robin BO3; one point per match win; top six advance; seeds 1-2 receive a bye; lower final and grand final BO7."),
            Profile("mpl-ph","MPL_DOUBLE_RR_HYBRID",2,3,1,0,0,0,6,"HYBRID_DOUBLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MPL/Philippines/Season_18","Double round robin BO3; top six advance; hybrid playoffs."),
            Profile("mpl-my","MPL_DOUBLE_RR_HYBRID",2,3,1,0,0,0,6,"HYBRID_DOUBLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MPL/Malaysia/Season_18","Double round robin BO3; top six advance; hybrid playoffs."),
            Profile("mpl-mena","MPL_SINGLE_RR_HYBRID",1,3,3,0,0,1,6,"HYBRID_DOUBLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MPL/MENA/Season_10","Single round robin BO3; match points 3/2/1/0 for 2-0 win, 2-1 win, 1-2 loss, 0-2 loss; top six advance."),
            Profile("mpl-sg","MPL_GROUP_RR",2,2,3,1,0,0,6,"DOUBLE_ELIMINATION",2,true,"https://liquipedia.net/mobilelegends/MPL/Singapore/Season_12","Two groups of five; double round robin BO2; top three per group advance to six-team double-elimination playoffs."),
            Profile("mpl-kh","MPL_SINGLE_RR_HYBRID",1,3,1,0,0,0,6,"HYBRID_DOUBLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MPL/Cambodia/Season_11","Single round robin BO3; one point per match win; top six advance to hybrid playoffs. Playoff matches BO5 except grand final BO7."),
            Profile("mdl-id","SWISS_5_ROUNDS",1,5,1,0,0,0,8,"SINGLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MDL/Indonesia/Season_13","16 teams; five Swiss rounds, BO5; teams reaching three wins qualify, three losses are eliminated; eight-team single-elimination playoffs, BO5 with BO7 grand final."),
            Profile("mdl-ph","GROUP_SINGLE_RR",1,3,3,0,0,1,0,"NONE",2,true,"https://liquipedia.net/mobilelegends/MDL/Philippines/Season_8","12 teams in two groups of six; single round robin BO3; points 3/2/1/0 for 2-0 win, 2-1 win, 1-2 loss, 0-2 loss. Top three per group advance to play-ins; bottom three per group enter Last Chance."),
            Profile("mal-my","MAL_MY_PHASED",1,3,3,0,0,1,6,"HYBRID_DOUBLE_ELIMINATION",2,false,"https://liquipedia.net/mobilelegends/MLBB_Academy_League/Season_6","Multi-phase format: two groups of six, group round robin, cross-group matches, top four per group to championship phase, double round robin groups, then six-team playoffs. Multi-phase scheduler must be enabled before simulation.")
            ,Profile("mtc-tr","MTC_DOUBLE_RR",2,3,3,0,0,1,6,"DOUBLE_ELIMINATION",0,true,"https://liquipedia.net/mobilelegends/MTC_Turkiye_Championship/Season_8","Eight teams; double round robin BO3; match points 3/2/1/0; top six advance to double-elimination playoffs. Top two seeds receive a bye. Playoff early rounds BO3, later rounds BO5, grand final BO7.",3)
            ,Profile("mct-amer","MCT_AMER_SWISS_GROUPS",1,3,1,0,0,0,12,"HYBRID_DOUBLE_ELIMINATION",2,false,"https://liquipedia.net/mobilelegends/MCT/2026/Americas/Split_2","Two eight-team Swiss groups; five rounds, three wins advance and three losses eliminate; top six per group advance to hybrid playoffs. Group-aware Swiss and 12-team playoff progression are not yet enabled.")
            ,Profile("mct-sea","MCT_SEA_STAGED",1,1,1,0,0,0,8,"HYBRID_DOUBLE_ELIMINATION",4,false,"https://en.moonton.com/news/362.html","Four groups of three; Groups A-C BO1, Group D BO3; third place in A-C to a BO1 last-chance round robin; eight-team hybrid knockout with BO3 matches, lower final BO5 and grand final BO7. Multi-stage qualification is not yet enabled.")
            ,Profile("m8-world","M8_WILDCARD_AND_MAIN",1,3,1,0,0,0,8,"DOUBLE_ELIMINATION",2,false,"https://mlbbesports.com/news/m8-world-championship-to-set-sail-from-bangkok-to-istanbul-tournament-format-venue-and-ticketing-unveiled-for-historic-european-debut","Wildcard: ten teams in two groups of five, BO1 single round robin; top one per group directly qualifies and second/third cross-group single-elimination BO5 for final spot. Main stage: 16-team five-round Swiss, then eight-team double elimination BO3/BO5/BO7. Multi-stage qualification is not yet enabled.")
        )
        profiles.forEach { p ->
            db.insertWithOnConflict("competition_format_profiles",null,ContentValues().apply {
                put("competition_id",p.id); put("format_key",p.key); put("regular_legs",p.legs)
                put("regular_best_of",p.bo); put("win_points",p.win); put("draw_points",p.draw)
                put("loss_points",p.loss); put("close_loss_points",p.closeLoss); put("playoff_teams",p.playoffTeams)
                put("playoff_format",p.playoff); put("playoff_early_best_of",p.earlyBo); put("group_count",p.groups)
                put("verified",if(p.verified) 1 else 0); put("source_url",p.url)
                put("source_note",p.note); put("rules_version","stage5-2026-v1")
                put("updated_at",System.currentTimeMillis())
            },SQLiteDatabase.CONFLICT_IGNORE)
        }

        profiles.filter { it.verified }.forEach { p ->
            val rulesId="${p.id}-stage5-2026-v1"
            val rulesJson="""{"format_key":"${p.key}","regular_legs":${p.legs},"best_of":${p.bo},"points":{"win":${p.win},"draw":${p.draw},"loss":${p.loss},"close_loss":${p.closeLoss}},"playoff_teams":${p.playoffTeams},"playoff_format":"${p.playoff}","playoff_early_best_of":${p.earlyBo},"group_count":${p.groups},"source_url":"${p.url}","source_note":"${p.note.replace("\"","'")}"}"""
            val hash=MessageDigest.getInstance("SHA-256").digest(rulesJson.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            db.insertWithOnConflict("competition_rules",null,ContentValues().apply {
                put("id",rulesId);put("competition_id",p.id);put("rules_version","stage5-2026-v1")
                put("rules_json",rulesJson);put("content_hash",hash);put("is_official",1)
            },SQLiteDatabase.CONFLICT_IGNORE)
            db.execSQL("UPDATE competition_seasons SET rule_snapshot_id=? WHERE competition_id=? AND season_label LIKE '%2026%'",
                arrayOf(rulesId,p.id))
            val firstStage=when {
                p.key.startsWith("SWISS") -> "SWISS_5_ROUNDS"
                p.key=="MPL_DOUBLE_RR_HYBRID" -> "DOUBLE_ROUND_ROBIN"
                p.key=="MPL_SINGLE_RR_HYBRID" -> "SINGLE_ROUND_ROBIN"
                p.key=="MPL_GROUP_RR" -> "GROUP_DOUBLE_ROUND_ROBIN"
                p.key=="GROUP_SINGLE_RR" -> "GROUP_SINGLE_ROUND_ROBIN"
                else -> p.key
            }
            db.execSQL("UPDATE stages SET format_key=? WHERE season_id IN (SELECT id FROM competition_seasons WHERE competition_id=? AND season_label LIKE '%2026%') AND stage_order=1",
                arrayOf(firstStage,p.id))
            if(p.playoff!="NONE") db.execSQL("UPDATE stages SET format_key=? WHERE season_id IN (SELECT id FROM competition_seasons WHERE competition_id=? AND season_label LIKE '%2026%') AND stage_order=2",
                arrayOf(p.playoff,p.id))
        }
            val slotRows=mutableListOf<Array<String?>>()
            db.rawQuery("""SELECT s.id,t.id,t.organization_id,t.name,COALESCE(t.country_id,o.country_id),c.region_id,t.team_type
                FROM competition_seasons s JOIN competitions c ON c.id=s.competition_id
                JOIN roster_registrations rr ON rr.competition_season_id=s.id AND rr.released_at IS NULL
                JOIN teams t ON t.id=rr.team_id JOIN organizations o ON o.id=t.organization_id
                WHERE s.competition_id=? AND s.season_label LIKE '%2026%' AND t.is_active=1
                GROUP BY s.id,t.id,t.organization_id,t.name,COALESCE(t.country_id,o.country_id),c.region_id,t.team_type
                ORDER BY s.id,t.name""",arrayOf(p.id)).use { c ->
                while(c.moveToNext()) slotRows+=arrayOf(c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                    if(c.isNull(4))null else c.getString(4),if(c.isNull(5))null else c.getString(5),c.getString(6))
            }
            slotRows.forEach { slot ->
                val seasonId=slot[0]!!;val teamId=slot[1]!!;val orgId=slot[2]!!
                val country=slot[4];val region=slot[5];val teamType=slot[6]!!
                val eligibility="""{"country_id":${country?.let{"\"$it\""} ?: "null"},"region_id":${region?.let{"\"$it\""} ?: "null"},"team_type":"$teamType","roster_min":5}"""
                val sourceHash=MessageDigest.getInstance("SHA-256")
                    .digest("${p.id}|$seasonId|$teamId|$orgId|$eligibility|stage5-2026-v1".toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                db.insertWithOnConflict("official_competition_slots",null,ContentValues().apply {
                    put("id","st5-slot:$seasonId:$teamId");put("competition_id",p.id);put("slot_key","roster:$teamId")
                    put("slot_label",slot[3]!!);put("organization_id",orgId);put("rules_version","stage5-2026-v1")
                    put("source_hash",sourceHash);put("is_active",1);put("eligibility_json",eligibility)
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
        val seasons=db.rawQuery("SELECT s.id,c.name,s.season_label,s.starts_at,s.ends_at FROM competition_seasons s JOIN competitions c ON c.id=s.competition_id",null)
        seasons.use { c ->
            while(c.moveToNext()) {
                val seasonId=c.getString(0)
                val start=runCatching { java.time.LocalDate.parse(c.getString(3)) }.getOrNull() ?: continue
                val end=if(c.isNull(4)) start else runCatching { java.time.LocalDate.parse(c.getString(4)) }.getOrNull() ?: start
                val zone=java.time.ZoneId.of("Asia/Jakarta")
                val startAt=start.atStartOfDay(zone).toInstant().toEpochMilli()
                val endAt=end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                db.insertWithOnConflict("calendar_events",null,ContentValues().apply {
                    put("id","cal:season:$seasonId");put("event_type","COMPETITION")
                    put("title",c.getString(1)+" • "+c.getString(2));put("starts_at",startAt);put("ends_at",endAt)
                    put("timezone_id","Asia/Jakarta");put("competition_season_id",seasonId)
                    put("status","SCHEDULED");put("created_at",System.currentTimeMillis())
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
    }

    private data class Profile(
        val id:String,val key:String,val legs:Int,val bo:Int,val win:Int,val draw:Int,
        val loss:Int,val closeLoss:Int,val playoffTeams:Int,val playoff:String,val groups:Int,val verified:Boolean,
        val url:String,val note:String,val earlyBo:Int=5
    )
}
