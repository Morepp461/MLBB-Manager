package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/**
 * Stage 6 match history, replay events, draft records and versioned hero lane profiles.
 * Hero identities are factual reference data; role-fit weights are game-balance estimates.
 */
internal object Stage6Schema {
    private data class HeroSeed(
        val id:String,val name:String,val role:String,val power:Int,
        val early:Int,val late:Int,val engage:Int,val pickoff:Int,val objective:Int
    )

    private val heroes = listOf(
        HeroSeed("hero:arlott","Arlott","exp",68,70,58,75,72,62),
        HeroSeed("hero:yu-zhong","Yu Zhong","exp",67,70,65,78,66,68),
        HeroSeed("hero:terizla","Terizla","exp",69,58,70,85,55,72),
        HeroSeed("hero:uranus","Uranus","exp",64,55,78,65,45,70),
        HeroSeed("hero:hayabusa","Hayabusa","jungle",70,78,66,55,90,65),
        HeroSeed("hero:ling","Ling","jungle",71,75,72,60,88,70),
        HeroSeed("hero:nolan","Nolan","jungle",69,80,62,52,86,66),
        HeroSeed("hero:fredrinn","Fredrinn","jungle",68,65,72,82,58,78),
        HeroSeed("hero:yve","Yve","mid",68,58,80,82,55,75),
        HeroSeed("hero:valentina","Valentina","mid",70,70,78,76,68,72),
        HeroSeed("hero:xavier","Xavier","mid",69,52,88,72,62,78),
        HeroSeed("hero:novaria","Novaria","mid",67,62,82,58,80,70),
        HeroSeed("hero:beatrix","Beatrix","gold",71,75,82,55,72,65),
        HeroSeed("hero:brody","Brody","gold",68,72,76,58,70,68),
        HeroSeed("hero:claude","Claude","gold",70,58,90,65,75,72),
        HeroSeed("hero:bruno","Bruno","gold",69,68,82,55,72,66),
        HeroSeed("hero:minotaur","Minotaur","roam",68,62,70,88,52,82),
        HeroSeed("hero:tigreal","Tigreal","roam",67,65,66,92,50,80),
        HeroSeed("hero:mathilda","Mathilda","roam",69,76,72,70,76,74),
        HeroSeed("hero:chip","Chip","roam",66,68,70,74,64,78)
    )

    fun ensure(db:SQLiteDatabase) {
        val statements=listOf(
            """CREATE TABLE IF NOT EXISTS hero_role_profiles(
                hero_id TEXT NOT NULL,
                role_key TEXT NOT NULL CHECK(role_key IN ('exp','jungle','mid','gold','roam')),
                power INTEGER NOT NULL CHECK(power BETWEEN 1 AND 100),
                early INTEGER NOT NULL CHECK(early BETWEEN 1 AND 100),
                late INTEGER NOT NULL CHECK(late BETWEEN 1 AND 100),
                engage INTEGER NOT NULL CHECK(engage BETWEEN 1 AND 100),
                pickoff INTEGER NOT NULL CHECK(pickoff BETWEEN 1 AND 100),
                objective INTEGER NOT NULL CHECK(objective BETWEEN 1 AND 100),
                source_note TEXT NOT NULL,
                PRIMARY KEY(hero_id,role_key),
                FOREIGN KEY(hero_id) REFERENCES heroes(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS match_series(
                id TEXT PRIMARY KEY,
                fixture_id TEXT UNIQUE,
                bracket_node_id TEXT UNIQUE,
                national_event_match_id TEXT UNIQUE,
                national_bracket_node_id TEXT UNIQUE,
                career_id INTEGER,
                home_team_id TEXT NOT NULL,
                away_team_id TEXT NOT NULL,
                winner_team_id TEXT,
                best_of INTEGER NOT NULL CHECK(best_of IN (1,2,3,5,7,9)),
                home_wins INTEGER NOT NULL CHECK(home_wins BETWEEN 0 AND 5),
                away_wins INTEGER NOT NULL CHECK(away_wins BETWEEN 0 AND 5),
                seed INTEGER NOT NULL,
                engine_version TEXT NOT NULL,
                ruleset_version TEXT NOT NULL,
                input_snapshot_json TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(fixture_id) REFERENCES fixtures(id) ON DELETE CASCADE,
                FOREIGN KEY(bracket_node_id) REFERENCES competition_bracket_nodes(id) ON DELETE CASCADE,
                FOREIGN KEY(national_event_match_id) REFERENCES national_event_results(id) ON DELETE CASCADE,
                FOREIGN KEY(national_bracket_node_id) REFERENCES national_event_bracket_nodes(id) ON DELETE CASCADE,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                CHECK((fixture_id IS NOT NULL)+(bracket_node_id IS NOT NULL)+(national_event_match_id IS NOT NULL)+(national_bracket_node_id IS NOT NULL)=1)
            )""",
            """CREATE TABLE IF NOT EXISTS match_games(
                id TEXT PRIMARY KEY,
                series_id TEXT NOT NULL,
                game_number INTEGER NOT NULL CHECK(game_number BETWEEN 1 AND 9),
                seed INTEGER NOT NULL,
                winner_team_id TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL CHECK(duration_minutes BETWEEN 1 AND 120),
                home_score INTEGER NOT NULL,
                away_score INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                UNIQUE(series_id,game_number),
                FOREIGN KEY(series_id) REFERENCES match_series(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS match_team_stats(
                game_id TEXT NOT NULL,
                team_id TEXT NOT NULL,
                side_key TEXT NOT NULL CHECK(side_key IN ('HOME','AWAY')),
                kills INTEGER NOT NULL CHECK(kills>=0),
                deaths INTEGER NOT NULL CHECK(deaths>=0),
                assists INTEGER NOT NULL CHECK(assists>=0),
                gold INTEGER NOT NULL CHECK(gold>=0),
                turrets INTEGER NOT NULL CHECK(turrets BETWEEN 0 AND 11),
                turtles INTEGER NOT NULL CHECK(turtles>=0),
                lords INTEGER NOT NULL CHECK(lords>=0),
                base_health INTEGER NOT NULL CHECK(base_health BETWEEN 0 AND 100),
                damage INTEGER NOT NULL CHECK(damage>=0),
                PRIMARY KEY(game_id,team_id),
                FOREIGN KEY(game_id) REFERENCES match_games(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS match_player_stats(
                game_id TEXT NOT NULL,
                player_id TEXT NOT NULL,
                team_id TEXT NOT NULL,
                hero_id TEXT NOT NULL,
                kills INTEGER NOT NULL CHECK(kills>=0),
                deaths INTEGER NOT NULL CHECK(deaths>=0),
                assists INTEGER NOT NULL CHECK(assists>=0),
                gold INTEGER NOT NULL CHECK(gold>=0),
                damage INTEGER NOT NULL CHECK(damage>=0),
                rating INTEGER NOT NULL CHECK(rating BETWEEN 1 AND 100),
                PRIMARY KEY(game_id,player_id),
                FOREIGN KEY(game_id) REFERENCES match_games(id) ON DELETE CASCADE,
                FOREIGN KEY(player_id) REFERENCES players(id),
                FOREIGN KEY(hero_id) REFERENCES heroes(id)
            )""",
            """CREATE TABLE IF NOT EXISTS match_draft_actions(
                id TEXT PRIMARY KEY,
                game_id TEXT NOT NULL,
                action_order INTEGER NOT NULL,
                team_id TEXT NOT NULL,
                action_type TEXT NOT NULL CHECK(action_type IN ('BAN','PICK')),
                hero_id TEXT NOT NULL,
                UNIQUE(game_id,action_order),
                FOREIGN KEY(game_id) REFERENCES match_games(id) ON DELETE CASCADE,
                FOREIGN KEY(hero_id) REFERENCES heroes(id)
            )""",
            """CREATE TABLE IF NOT EXISTS match_events(
                id TEXT PRIMARY KEY,
                game_id TEXT NOT NULL,
                event_order INTEGER NOT NULL,
                minute INTEGER NOT NULL CHECK(minute BETWEEN 0 AND 120),
                lane_key TEXT NOT NULL,
                event_type TEXT NOT NULL,
                description TEXT NOT NULL,
                UNIQUE(game_id,event_order),
                FOREIGN KEY(game_id) REFERENCES match_games(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS player_hero_proficiency(
                player_id TEXT NOT NULL,
                hero_id TEXT NOT NULL,
                proficiency INTEGER NOT NULL CHECK(proficiency BETWEEN 1 AND 100),
                updated_at INTEGER NOT NULL,
                PRIMARY KEY(player_id,hero_id),
                FOREIGN KEY(player_id) REFERENCES players(id) ON DELETE CASCADE,
                FOREIGN KEY(hero_id) REFERENCES heroes(id) ON DELETE CASCADE
            )""",
            "CREATE INDEX IF NOT EXISTS idx_player_hero_proficiency_hero ON player_hero_proficiency(hero_id,proficiency)",
            """CREATE TABLE IF NOT EXISTS team_tactics_profiles(
                team_id TEXT PRIMARY KEY,
                philosophy_key TEXT NOT NULL DEFAULT 'OBJECTIVE_CONTROL'
                    CHECK(philosophy_key IN ('EARLY_AGGRESSION','LATE_SCALING','PICK_OFF','TEAMFIGHT','SPLIT_PUSH','OBJECTIVE_CONTROL')),
                updated_at INTEGER NOT NULL,
                FOREIGN KEY(team_id) REFERENCES teams(id) ON DELETE CASCADE
            )""",
            "CREATE INDEX IF NOT EXISTS idx_match_series_career ON match_series(career_id,created_at)",
            "CREATE INDEX IF NOT EXISTS idx_match_games_series ON match_games(series_id,game_number)",
            "CREATE INDEX IF NOT EXISTS idx_match_events_timeline ON match_events(game_id,minute,event_order)",
            "CREATE INDEX IF NOT EXISTS idx_match_player_stats_player ON match_player_stats(player_id,game_id)",
            "CREATE INDEX IF NOT EXISTS idx_match_series_teams ON match_series(home_team_id,away_team_id,created_at)",
            "CREATE INDEX IF NOT EXISTS idx_match_series_national ON match_series(national_event_match_id,national_bracket_node_id)"
        )
        statements.forEach(db::execSQL)
        // The base game schema introduced this table before Stage 6 without updated_at.
        // CREATE TABLE IF NOT EXISTS cannot evolve that existing table, so migrate it explicitly.
        val proficiencyColumns = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(player_hero_proficiency)", null).use { cursor ->
            while (cursor.moveToNext()) proficiencyColumns += cursor.getString(1)
        }
        if ("updated_at" !in proficiencyColumns) {
            db.execSQL("ALTER TABLE player_hero_proficiency ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0")
        }
        db.execSQL(
            "INSERT OR IGNORE INTO team_tactics_profiles(team_id,philosophy_key,updated_at) SELECT id,'OBJECTIVE_CONTROL',? FROM teams WHERE is_active=1",
            arrayOf(System.currentTimeMillis())
        )
        db.insertWithOnConflict("data_sources",null,ContentValues().apply {
            put("source_id","source:stage6-hero-reference")
            put("source_name","Official MLBB hero reference and competitive lane profile snapshot")
            put("source_url","https://www.mobilelegends.com/hero/list")
            put("license_id","FACTUAL-DATA-ATTRIBUTION")
            put("retrieved_at",System.currentTimeMillis())
            put("notes","Hero names are factual reference data from the official hero index. Lane fit and numerical gameplay weights are original MLBB Manager estimates, not official Moonton balance data.")
        },SQLiteDatabase.CONFLICT_IGNORE)
        heroes.forEach { hero ->
            db.insertWithOnConflict("heroes",null,ContentValues().apply {
                put("id",hero.id); put("display_name",hero.name); put("is_active",1)
                put("source_id","source:stage6-hero-reference")
            },SQLiteDatabase.CONFLICT_IGNORE)
            db.insertWithOnConflict("hero_role_profiles",null,ContentValues().apply {
                put("hero_id",hero.id); put("role_key",hero.role); put("power",hero.power)
                put("early",hero.early); put("late",hero.late); put("engage",hero.engage)
                put("pickoff",hero.pickoff); put("objective",hero.objective)
                put("source_note","MLBB Manager initial competitive lane and balance estimate; review on game data updates.")
            },SQLiteDatabase.CONFLICT_IGNORE)
        }
        db.execSQL(
            "INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(12,?,?,?)",
            arrayOf("Stage 6 match engine, draft, statistics, replay timeline and initial hero pool",System.currentTimeMillis(),"stage6-match-engine-v1")
        )
    }
}
