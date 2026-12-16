package com.morepp461.mlbbmanager
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

open class GameDatabase(context: Context) : SQLiteOpenHelper(context, "mlbb_manager.db", null, 16) {
    private val seedContext = context.applicationContext
    init { setWriteAheadLoggingEnabled(true) }
    override fun onConfigure(db: SQLiteDatabase) { super.onConfigure(db); db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) { schema.forEach(db::execSQL); extendedSchema.forEach(db::execSQL); seed(db); DatabaseSeed2026.apply(db, seedContext); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(2,?,?,?)", arrayOf("World database schema",System.currentTimeMillis(),"stage2-schema-v2")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(3,?,?,?)", arrayOf("Verified 2026 competition metadata and MPL ID S18 roster snapshot",System.currentTimeMillis(),"stage2-seed-v3")); db.execSQL("PRAGMA user_version=3"); Stage3Schema.ensure(db); Stage4Schema.ensure(db); Stage5Schema.ensure(db); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(7,?,?,?)", arrayOf("Global MPL roster data packages",System.currentTimeMillis(),"stage4-global-mpl-rosters-v1")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(8,?,?,?)", arrayOf("2026 MDL development league rosters",System.currentTimeMillis(),"stage4-mdl-development-rosters-v1")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(9,?,?,?)", arrayOf("2026 global MPL staff assignments",System.currentTimeMillis(),"stage4-global-mpl-staff-v1")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(10,?,?,?)", arrayOf("2026 fictional free-agent and staff pools",System.currentTimeMillis(),"stage4-fictional-free-agents-v1")); db.execSQL("PRAGMA user_version=10"); Stage5Schema.ensure(db); Stage6Schema.ensure(db); Stage7Schema.ensure(db); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(13,?,?,?)", arrayOf("World simulation, finance, history, save and editor metadata",System.currentTimeMillis(),"stage7-schema-v1")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(14,?,?,?)", arrayOf("Stage 7 career saves, retirement and world lifecycle refinements",System.currentTimeMillis(),"stage7-schema-v2")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(15,?,?,?)", arrayOf("Isolated career world snapshots and persistent save catalog",System.currentTimeMillis(),"stage7-save-isolation-v1")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(16,?,?,?)", arrayOf("Community package provenance for facilities and history",System.currentTimeMillis(),"stage7-editor-content-v1")); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(17,?,?,?)", arrayOf("Season-locked player and staff prize distribution",System.currentTimeMillis(),"stage7-prize-split-v1")); db.execSQL("PRAGMA user_version=17") }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        require(oldVersion <= newVersion) { "Database downgrade is not supported" }
        if (oldVersion < 2) { schema.forEach(db::execSQL); extendedSchema.forEach(db::execSQL); seed(db); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(2,?,?,?)", arrayOf("World database schema",System.currentTimeMillis(),"stage2-schema-v2")) }
        if (oldVersion < 3) { DatabaseSeed2026.apply(db, seedContext); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(3,?,?,?)", arrayOf("Verified 2026 competition metadata and MPL ID S18 roster snapshot",System.currentTimeMillis(),"stage2-seed-v3")) }
        if (oldVersion < 4) { Stage3Schema.ensure(db) }
        if (oldVersion < 5) { Stage4Schema.ensure(db) }
        if (oldVersion < 6) { Stage4Schema.ensure(db) }
        if (oldVersion < 7) { DatabaseSeed2026.apply(db, seedContext); Stage4Schema.ensure(db); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(7,?,?,?)", arrayOf("Global MPL roster data packages",System.currentTimeMillis(),"stage4-global-mpl-rosters-v1")) }
        if (oldVersion < 8) { DatabaseSeed2026.apply(db, seedContext); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(8,?,?,?)", arrayOf("2026 MDL development league rosters",System.currentTimeMillis(),"stage4-mdl-development-rosters-v1")) }
        if (oldVersion < 9) { DatabaseSeed2026.apply(db, seedContext); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(9,?,?,?)", arrayOf("2026 global MPL staff assignments",System.currentTimeMillis(),"stage4-global-mpl-staff-v1")) }
        if (oldVersion < 10) { DatabaseSeed2026.apply(db, seedContext); Stage4Schema.ensure(db); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(10,?,?,?)", arrayOf("2026 fictional free-agent and staff pools",System.currentTimeMillis(),"stage4-fictional-free-agents-v1")) }
        if (oldVersion < 11) { Stage5Schema.ensure(db) }
        if (oldVersion < 12) { Stage6Schema.ensure(db) }
        if (oldVersion < 13) { Stage7Schema.ensure(db); db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(13,?,?,?)", arrayOf("World simulation, finance, history, save and editor metadata",System.currentTimeMillis(),"stage7-schema-v1")) }
        if (oldVersion < 14) {
            Stage7Schema.ensure(db)
            db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(14,?,?,?)", arrayOf("Stage 7 career saves, retirement and world lifecycle refinements",System.currentTimeMillis(),"stage7-schema-v2"))
        }
        if (oldVersion < 15) {
            Stage7Schema.ensure(db)
            db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(15,?,?,?)", arrayOf("Isolated career world snapshots and persistent save catalog",System.currentTimeMillis(),"stage7-save-isolation-v1"))
        }
        if (oldVersion < 16) {
            Stage7Schema.ensure(db)
            db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(16,?,?,?)", arrayOf("Community package provenance for facilities and history",System.currentTimeMillis(),"stage7-editor-content-v1"))
        }
        if (oldVersion < 17) {
            Stage7Schema.ensure(db)
            db.execSQL("INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(17,?,?,?)", arrayOf("Season-locked player and staff prize distribution",System.currentTimeMillis(),"stage7-prize-split-v1"))
        }
        db.execSQL("PRAGMA user_version=17")
    }
    fun activatePackage(packageId: String) {
        require(packageId.isNotBlank()) { "Package id must not be blank" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val exists = db.rawQuery(
                "SELECT 1 FROM database_packages WHERE package_id=? LIMIT 1",
                arrayOf(packageId)
            ).use { it.moveToFirst() }
            require(exists) { "Database package not found" }
            db.execSQL("UPDATE database_packages SET is_active=0 WHERE is_active=1")
            val changed = db.update(
                "database_packages",
                ContentValues().apply { put("is_active", 1) },
                "package_id=?",
                arrayOf(packageId)
            )
            check(changed == 1) { "Database package activation failed" }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun verifyIntegrity(): List<String> {
        val errors=mutableListOf<String>()
        readableDatabase.rawQuery("PRAGMA integrity_check",null).use { c -> while(c.moveToNext()) if(c.getString(0)!="ok") errors+=c.getString(0) }
        readableDatabase.rawQuery("PRAGMA foreign_key_check",null).use { c -> while(c.moveToNext()) errors+="foreign_key:"+c.getString(0)+":"+c.getString(1) }
        return errors
    }
    private fun seed(db: SQLiteDatabase) {
        db.beginTransaction()
        try {
            db.insertWithOnConflict("data_sources",null,ContentValues().apply {
                put("source_id","seed:mlbb-manager-reference-v1"); put("source_name","MLBB Manager original reference seed")
                put("source_url","https://unstats.un.org/unsd/methodology/M49"); put("license_id","CC0-1.0")
                put("retrieved_at",System.currentTimeMillis()); put("notes","Original generic taxonomy; no third-party esports identities or artwork.")
            },SQLiteDatabase.CONFLICT_IGNORE)
            listOf(arrayOf("sea","Southeast Asia","Asia"),arrayOf("east-asia","East Asia","Asia"),
                arrayOf("south-asia","South Asia","Asia"),arrayOf("europe","Europe","Europe"),
                arrayOf("americas","Americas","Americas"),arrayOf("mena","Middle East and North Africa","Africa")).forEach { r ->
                db.insertWithOnConflict("regions",null,ContentValues().apply {
                    put("id",r[0]); put("name",r[1]); put("macro_region",r[2]); put("source_id","seed:mlbb-manager-reference-v1")
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
            listOf(arrayOf("ID","Indonesia","sea"),arrayOf("PH","Philippines","sea"),arrayOf("MY","Malaysia","sea"),
                arrayOf("SG","Singapore","sea"),arrayOf("TH","Thailand","sea"),arrayOf("VN","Vietnam","sea"),
                arrayOf("KH","Cambodia","sea"),arrayOf("MM","Myanmar","sea"),arrayOf("LA","Laos","sea"),
                arrayOf("BN","Brunei","sea"),arrayOf("TL","Timor-Leste","sea"),arrayOf("JP","Japan","east-asia"),
                arrayOf("KR","South Korea","east-asia"),arrayOf("CN","China","east-asia"),arrayOf("IN","India","south-asia"),
                arrayOf("US","United States","americas"),arrayOf("BR","Brazil","americas"),arrayOf("DE","Germany","europe"),
                arrayOf("FR","France","europe"),arrayOf("TR","Türkiye","europe"),arrayOf("EG","Egypt","mena"),
                arrayOf("SA","Saudi Arabia","mena")).forEach { r ->
                db.insertWithOnConflict("countries",null,ContentValues().apply {
                    put("id",r[0]); put("name",r[1]); put("region_id",r[2]); put("source_id","seed:mlbb-manager-reference-v1")
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
            listOf(arrayOf("id","Indonesian","id"),arrayOf("en","English","en"),arrayOf("fil","Filipino","fil"),
                arrayOf("ms","Malay","ms"),arrayOf("th","Thai","th"),arrayOf("vi","Vietnamese","vi"),
                arrayOf("zh","Chinese","zh")).forEach { r ->
                db.insertWithOnConflict("languages",null,ContentValues().apply {
                    put("id",r[0]); put("name",r[1]); put("locale_tag",r[2])
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
            listOf("EXP","Jungle","Mid","Gold","Roam").forEachIndexed { i,v ->
                db.insertWithOnConflict("game_roles",null,ContentValues().apply {
                    put("id",v.lowercase()); put("name",v); put("sort_order",i)
                },SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    companion object {
        const val DATABASE_NAME="mlbb_manager.db"
        const val DATABASE_VERSION=17
        private val schema=listOf(
            """CREATE TABLE IF NOT EXISTS careers(id INTEGER PRIMARY KEY AUTOINCREMENT,manager_name TEXT NOT NULL CHECK(length(trim(manager_name)) BETWEEN 1 AND 80),organization_name TEXT NOT NULL CHECK(length(trim(organization_name)) BETWEEN 1 AND 100),difficulty TEXT NOT NULL CHECK(difficulty IN ('Noob','Medium','Proplayer','God')),created_at INTEGER NOT NULL)""",
            """CREATE TABLE IF NOT EXISTS data_sources(source_id TEXT PRIMARY KEY,source_name TEXT NOT NULL,source_url TEXT,license_id TEXT NOT NULL,retrieved_at INTEGER NOT NULL,notes TEXT)""",
            """CREATE TABLE IF NOT EXISTS database_packages(package_id TEXT PRIMARY KEY,version TEXT NOT NULL,content_schema_version INTEGER NOT NULL,min_game_version TEXT NOT NULL,max_game_version TEXT,source_id TEXT NOT NULL,license_id TEXT NOT NULL,checksum_sha256 TEXT NOT NULL CHECK(length(checksum_sha256)=64),author TEXT,created_at INTEGER NOT NULL,is_active INTEGER NOT NULL DEFAULT 0 CHECK(is_active IN (0,1)),FOREIGN KEY(source_id) REFERENCES data_sources(source_id))""",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_one_active_package ON database_packages(is_active) WHERE is_active=1",
            """CREATE TABLE IF NOT EXISTS regions(id TEXT PRIMARY KEY,name TEXT NOT NULL,macro_region TEXT NOT NULL,source_id TEXT,FOREIGN KEY(source_id) REFERENCES data_sources(source_id))""",
            """CREATE TABLE IF NOT EXISTS countries(id TEXT PRIMARY KEY CHECK(length(id)=2),name TEXT NOT NULL,region_id TEXT NOT NULL,source_id TEXT,FOREIGN KEY(region_id) REFERENCES regions(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id))""",
            """CREATE TABLE IF NOT EXISTS languages(id TEXT PRIMARY KEY,name TEXT NOT NULL,locale_tag TEXT NOT NULL UNIQUE)""",
            """CREATE TABLE IF NOT EXISTS game_roles(id TEXT PRIMARY KEY,name TEXT NOT NULL UNIQUE,sort_order INTEGER NOT NULL UNIQUE)""",
            """CREATE TABLE IF NOT EXISTS organizations(id TEXT PRIMARY KEY,name TEXT NOT NULL,short_name TEXT,country_id TEXT,founded_year INTEGER CHECK(founded_year IS NULL OR founded_year BETWEEN 1900 AND 2200),is_fictional INTEGER NOT NULL DEFAULT 0 CHECK(is_fictional IN (0,1)),source_id TEXT,package_id TEXT,FOREIGN KEY(country_id) REFERENCES countries(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS owners(id TEXT PRIMARY KEY,display_name TEXT NOT NULL,country_id TEXT,source_id TEXT,package_id TEXT,FOREIGN KEY(country_id) REFERENCES countries(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS ownership_history(id TEXT PRIMARY KEY,organization_id TEXT NOT NULL,owner_id TEXT NOT NULL,starts_at INTEGER NOT NULL,ends_at INTEGER,share_percent REAL NOT NULL CHECK(share_percent>0 AND share_percent<=100),FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE,FOREIGN KEY(owner_id) REFERENCES owners(id),CHECK(ends_at IS NULL OR ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS teams(id TEXT PRIMARY KEY,organization_id TEXT NOT NULL,name TEXT NOT NULL,team_type TEXT NOT NULL CHECK(team_type IN ('FIRST','ACADEMY')),country_id TEXT,is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)),source_id TEXT,package_id TEXT,FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE,FOREIGN KEY(country_id) REFERENCES countries(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id),UNIQUE(organization_id,team_type))""",
            """CREATE TABLE IF NOT EXISTS players(id TEXT PRIMARY KEY,display_name TEXT NOT NULL,birth_date TEXT,nationality_country_id TEXT,primary_role_id TEXT,is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)),is_fictional INTEGER NOT NULL DEFAULT 0 CHECK(is_fictional IN (0,1)),source_id TEXT,package_id TEXT,FOREIGN KEY(nationality_country_id) REFERENCES countries(id),FOREIGN KEY(primary_role_id) REFERENCES game_roles(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS player_citizenships(player_id TEXT NOT NULL,country_id TEXT NOT NULL,is_primary INTEGER NOT NULL DEFAULT 0 CHECK(is_primary IN (0,1)),PRIMARY KEY(player_id,country_id),FOREIGN KEY(player_id) REFERENCES players(id) ON DELETE CASCADE,FOREIGN KEY(country_id) REFERENCES countries(id))""",
            """CREATE TABLE IF NOT EXISTS player_attributes(player_id TEXT NOT NULL,attribute_key TEXT NOT NULL,value INTEGER NOT NULL CHECK(value BETWEEN 1 AND 100),PRIMARY KEY(player_id,attribute_key),FOREIGN KEY(player_id) REFERENCES players(id) ON DELETE CASCADE)""",
            """CREATE TABLE IF NOT EXISTS heroes(id TEXT PRIMARY KEY,display_name TEXT NOT NULL,is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)),source_id TEXT,package_id TEXT,FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS player_hero_proficiency(player_id TEXT NOT NULL,hero_id TEXT NOT NULL,proficiency INTEGER NOT NULL CHECK(proficiency BETWEEN 1 AND 100),PRIMARY KEY(player_id,hero_id),FOREIGN KEY(player_id) REFERENCES players(id) ON DELETE CASCADE,FOREIGN KEY(hero_id) REFERENCES heroes(id) ON DELETE CASCADE)""",
            """CREATE TABLE IF NOT EXISTS staff(id TEXT PRIMARY KEY,display_name TEXT NOT NULL,specialization TEXT NOT NULL,country_id TEXT,is_fictional INTEGER NOT NULL DEFAULT 0 CHECK(is_fictional IN (0,1)),source_id TEXT,package_id TEXT,FOREIGN KEY(country_id) REFERENCES countries(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS staff_attributes(staff_id TEXT NOT NULL,attribute_key TEXT NOT NULL,value INTEGER NOT NULL CHECK(value BETWEEN 1 AND 100),PRIMARY KEY(staff_id,attribute_key),FOREIGN KEY(staff_id) REFERENCES staff(id) ON DELETE CASCADE)""",
            """CREATE TABLE IF NOT EXISTS team_staff(team_id TEXT NOT NULL,staff_id TEXT NOT NULL,role TEXT NOT NULL,starts_at INTEGER NOT NULL,ends_at INTEGER,PRIMARY KEY(team_id,staff_id,role,starts_at),FOREIGN KEY(team_id) REFERENCES teams(id) ON DELETE CASCADE,FOREIGN KEY(staff_id) REFERENCES staff(id),CHECK(ends_at IS NULL OR ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS competitions(id TEXT PRIMARY KEY,name TEXT NOT NULL,region_id TEXT,country_id TEXT,tier TEXT NOT NULL DEFAULT 'PRO',is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)),source_id TEXT,package_id TEXT,FOREIGN KEY(region_id) REFERENCES regions(id),FOREIGN KEY(country_id) REFERENCES countries(id),FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS competition_rules(id TEXT PRIMARY KEY,competition_id TEXT NOT NULL,rules_version TEXT NOT NULL,rules_json TEXT NOT NULL,content_hash TEXT NOT NULL,is_official INTEGER NOT NULL DEFAULT 1 CHECK(is_official IN (0,1)),FOREIGN KEY(competition_id) REFERENCES competitions(id),UNIQUE(competition_id,rules_version))""",
            """CREATE TABLE IF NOT EXISTS competition_seasons(id TEXT PRIMARY KEY,competition_id TEXT NOT NULL,season_label TEXT NOT NULL,starts_at TEXT,ends_at TEXT,rule_snapshot_id TEXT NOT NULL,FOREIGN KEY(competition_id) REFERENCES competitions(id),FOREIGN KEY(rule_snapshot_id) REFERENCES competition_rules(id),UNIQUE(competition_id,season_label),CHECK(ends_at IS NULL OR starts_at IS NULL OR ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS stages(id TEXT PRIMARY KEY,season_id TEXT NOT NULL,name TEXT NOT NULL,stage_order INTEGER NOT NULL,format_key TEXT NOT NULL,FOREIGN KEY(season_id) REFERENCES competition_seasons(id) ON DELETE CASCADE,UNIQUE(season_id,stage_order))""",
            """CREATE TABLE IF NOT EXISTS fixtures(id TEXT PRIMARY KEY,stage_id TEXT NOT NULL,home_team_id TEXT NOT NULL,away_team_id TEXT NOT NULL,scheduled_at INTEGER,status TEXT NOT NULL DEFAULT 'SCHEDULED' CHECK(status IN ('SCHEDULED','LIVE','COMPLETED','POSTPONED','CANCELLED')),FOREIGN KEY(stage_id) REFERENCES stages(id),FOREIGN KEY(home_team_id) REFERENCES teams(id),FOREIGN KEY(away_team_id) REFERENCES teams(id),CHECK(home_team_id<>away_team_id))""",
            """CREATE TABLE IF NOT EXISTS roster_registrations(id TEXT PRIMARY KEY,team_id TEXT NOT NULL,player_id TEXT NOT NULL,competition_season_id TEXT NOT NULL,registered_at INTEGER NOT NULL,released_at INTEGER,FOREIGN KEY(team_id) REFERENCES teams(id),FOREIGN KEY(player_id) REFERENCES players(id),FOREIGN KEY(competition_season_id) REFERENCES competition_seasons(id),CHECK(released_at IS NULL OR released_at>=registered_at))""",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_active_roster_registration ON roster_registrations(team_id,player_id,competition_season_id) WHERE released_at IS NULL",
            """CREATE TABLE IF NOT EXISTS contracts(id TEXT PRIMARY KEY,player_id TEXT NOT NULL,organization_id TEXT NOT NULL,starts_at INTEGER NOT NULL,ends_at INTEGER NOT NULL,salary_usd INTEGER NOT NULL CHECK(salary_usd>=0),buyout_usd INTEGER CHECK(buyout_usd IS NULL OR buyout_usd>=0),FOREIGN KEY(player_id) REFERENCES players(id),FOREIGN KEY(organization_id) REFERENCES organizations(id),CHECK(ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS transfers(id TEXT PRIMARY KEY,player_id TEXT NOT NULL,from_organization_id TEXT,to_organization_id TEXT NOT NULL,fee_usd INTEGER NOT NULL CHECK(fee_usd>=0),completed_at INTEGER NOT NULL,FOREIGN KEY(player_id) REFERENCES players(id),FOREIGN KEY(from_organization_id) REFERENCES organizations(id),FOREIGN KEY(to_organization_id) REFERENCES organizations(id))""",
            """CREATE TABLE IF NOT EXISTS loans(id TEXT PRIMARY KEY,player_id TEXT NOT NULL,parent_organization_id TEXT NOT NULL,loan_organization_id TEXT NOT NULL,starts_at INTEGER NOT NULL,ends_at INTEGER NOT NULL,fee_usd INTEGER NOT NULL DEFAULT 0 CHECK(fee_usd>=0),wage_share_percent REAL NOT NULL DEFAULT 0 CHECK(wage_share_percent BETWEEN 0 AND 100),option_to_buy_usd INTEGER,FOREIGN KEY(player_id) REFERENCES players(id),FOREIGN KEY(parent_organization_id) REFERENCES organizations(id),FOREIGN KEY(loan_organization_id) REFERENCES organizations(id),CHECK(ends_at>=starts_at),CHECK(parent_organization_id<>loan_organization_id))""",
            """CREATE TABLE IF NOT EXISTS career_events(id TEXT PRIMARY KEY,career_id INTEGER NOT NULL,event_type TEXT NOT NULL,occurred_at INTEGER NOT NULL,payload_json TEXT NOT NULL,FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE)""",
            """CREATE TABLE IF NOT EXISTS import_history(id INTEGER PRIMARY KEY AUTOINCREMENT,package_id TEXT NOT NULL,package_version TEXT NOT NULL,checksum_sha256 TEXT NOT NULL,imported_at INTEGER NOT NULL,result TEXT NOT NULL)""",
            "CREATE INDEX IF NOT EXISTS idx_players_active_role ON players(is_active,primary_role_id)",
            "CREATE INDEX IF NOT EXISTS idx_players_country ON players(nationality_country_id)",
            "CREATE INDEX IF NOT EXISTS idx_org_country ON organizations(country_id)",
            "CREATE INDEX IF NOT EXISTS idx_team_org_active ON teams(organization_id,is_active)",
            "CREATE INDEX IF NOT EXISTS idx_contract_expiry ON contracts(ends_at)",
            "CREATE INDEX IF NOT EXISTS idx_fixture_schedule ON fixtures(scheduled_at,status)",
            "CREATE INDEX IF NOT EXISTS idx_roster_competition ON roster_registrations(competition_season_id,team_id)",
            "CREATE INDEX IF NOT EXISTS idx_transfers_completed ON transfers(completed_at)",
            "CREATE INDEX IF NOT EXISTS idx_career_events_time ON career_events(career_id,occurred_at)",
            "CREATE INDEX IF NOT EXISTS idx_staff_specialization ON staff(specialization)"
        )

        private val extendedSchema = listOf(
            """CREATE TABLE IF NOT EXISTS sponsors(id TEXT PRIMARY KEY,name TEXT NOT NULL,industry TEXT,source_id TEXT,package_id TEXT,FOREIGN KEY(source_id) REFERENCES data_sources(source_id),FOREIGN KEY(package_id) REFERENCES database_packages(package_id))""",
            """CREATE TABLE IF NOT EXISTS sponsorship_contracts(id TEXT PRIMARY KEY,organization_id TEXT NOT NULL,sponsor_id TEXT NOT NULL,starts_at INTEGER NOT NULL,ends_at INTEGER NOT NULL,value_usd INTEGER NOT NULL CHECK(value_usd>=0),status TEXT NOT NULL CHECK(status IN ('ACTIVE','EXPIRED','TERMINATED')),FOREIGN KEY(organization_id) REFERENCES organizations(id),FOREIGN KEY(sponsor_id) REFERENCES sponsors(id),CHECK(ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS finance_accounts(id TEXT PRIMARY KEY,organization_id TEXT NOT NULL,name TEXT NOT NULL,currency TEXT NOT NULL DEFAULT 'USD' CHECK(currency='USD'),balance_usd INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(organization_id) REFERENCES organizations(id))""",
            """CREATE TABLE IF NOT EXISTS finance_transactions(id TEXT PRIMARY KEY,account_id TEXT NOT NULL,transaction_type TEXT NOT NULL,amount_usd INTEGER NOT NULL CHECK(amount_usd>=0),occurred_at INTEGER NOT NULL,description TEXT,reference_id TEXT,FOREIGN KEY(account_id) REFERENCES finance_accounts(id))""",
            """CREATE TABLE IF NOT EXISTS loan_agreements(id TEXT PRIMARY KEY,organization_id TEXT NOT NULL,principal_usd INTEGER NOT NULL CHECK(principal_usd>0),interest_rate REAL NOT NULL CHECK(interest_rate>=0),starts_at INTEGER NOT NULL,ends_at INTEGER NOT NULL,status TEXT NOT NULL,FOREIGN KEY(organization_id) REFERENCES organizations(id),CHECK(ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS facilities(id TEXT PRIMARY KEY,organization_id TEXT NOT NULL,facility_type TEXT NOT NULL,level INTEGER NOT NULL CHECK(level>=0),condition_percent INTEGER NOT NULL CHECK(condition_percent BETWEEN 0 AND 100),FOREIGN KEY(organization_id) REFERENCES organizations(id))""",
            """CREATE TABLE IF NOT EXISTS training_plans(id TEXT PRIMARY KEY,team_id TEXT NOT NULL,name TEXT NOT NULL,focus_key TEXT NOT NULL,created_at INTEGER NOT NULL,FOREIGN KEY(team_id) REFERENCES teams(id))""",
            """CREATE TABLE IF NOT EXISTS training_sessions(id TEXT PRIMARY KEY,plan_id TEXT NOT NULL,scheduled_at INTEGER NOT NULL,duration_minutes INTEGER NOT NULL CHECK(duration_minutes>0),status TEXT NOT NULL,FOREIGN KEY(plan_id) REFERENCES training_plans(id))""",
            """CREATE TABLE IF NOT EXISTS scrims(id TEXT PRIMARY KEY,team_id TEXT NOT NULL,opponent_team_id TEXT,scheduled_at INTEGER NOT NULL,game_count INTEGER NOT NULL CHECK(game_count>0),focus_key TEXT,status TEXT NOT NULL,FOREIGN KEY(team_id) REFERENCES teams(id),FOREIGN KEY(opponent_team_id) REFERENCES teams(id),CHECK(opponent_team_id IS NULL OR opponent_team_id<>team_id))""",
            """CREATE TABLE IF NOT EXISTS manager_profiles(id TEXT PRIMARY KEY,display_name TEXT NOT NULL,birth_date TEXT,country_id TEXT,background_key TEXT NOT NULL,difficulty TEXT NOT NULL CHECK(difficulty IN ('Noob','Medium','Proplayer','God')),FOREIGN KEY(country_id) REFERENCES countries(id))""",
            """CREATE TABLE IF NOT EXISTS manager_contracts(id TEXT PRIMARY KEY,manager_id TEXT NOT NULL,organization_id TEXT NOT NULL,starts_at INTEGER NOT NULL,ends_at INTEGER,salary_usd INTEGER NOT NULL CHECK(salary_usd>=0),FOREIGN KEY(manager_id) REFERENCES manager_profiles(id),FOREIGN KEY(organization_id) REFERENCES organizations(id),CHECK(ends_at IS NULL OR ends_at>=starts_at))""",
            """CREATE TABLE IF NOT EXISTS job_offers(id TEXT PRIMARY KEY,manager_id TEXT NOT NULL,organization_id TEXT NOT NULL,offered_at INTEGER NOT NULL,expires_at INTEGER NOT NULL,salary_usd INTEGER NOT NULL CHECK(salary_usd>=0),status TEXT NOT NULL,FOREIGN KEY(manager_id) REFERENCES manager_profiles(id),FOREIGN KEY(organization_id) REFERENCES organizations(id),CHECK(expires_at>=offered_at))""",
            """CREATE TABLE IF NOT EXISTS job_applications(id TEXT PRIMARY KEY,manager_id TEXT NOT NULL,organization_id TEXT NOT NULL,applied_at INTEGER NOT NULL,status TEXT NOT NULL,FOREIGN KEY(manager_id) REFERENCES manager_profiles(id),FOREIGN KEY(organization_id) REFERENCES organizations(id))""",
            """CREATE TABLE IF NOT EXISTS news_items(id TEXT PRIMARY KEY,headline TEXT NOT NULL,body TEXT,category TEXT NOT NULL,published_at INTEGER NOT NULL,organization_id TEXT,team_id TEXT,player_id TEXT,FOREIGN KEY(organization_id) REFERENCES organizations(id),FOREIGN KEY(team_id) REFERENCES teams(id),FOREIGN KEY(player_id) REFERENCES players(id))""",
            """CREATE TABLE IF NOT EXISTS rivalries(id TEXT PRIMARY KEY,organization_a_id TEXT NOT NULL,organization_b_id TEXT NOT NULL,intensity INTEGER NOT NULL CHECK(intensity BETWEEN 1 AND 100),is_permanent INTEGER NOT NULL DEFAULT 0 CHECK(is_permanent IN (0,1)),created_at INTEGER NOT NULL,FOREIGN KEY(organization_a_id) REFERENCES organizations(id),FOREIGN KEY(organization_b_id) REFERENCES organizations(id),CHECK(organization_a_id<>organization_b_id))""",
            """CREATE TABLE IF NOT EXISTS awards(id TEXT PRIMARY KEY,name TEXT NOT NULL,season_id TEXT,recipient_type TEXT NOT NULL,recipient_id TEXT NOT NULL,awarded_at INTEGER NOT NULL,FOREIGN KEY(season_id) REFERENCES competition_seasons(id))""",
            """CREATE TABLE IF NOT EXISTS hall_of_fame_entries(id TEXT PRIMARY KEY,subject_type TEXT NOT NULL,subject_id TEXT NOT NULL,category TEXT NOT NULL,score REAL NOT NULL,recorded_at INTEGER NOT NULL)""",
            """CREATE TABLE IF NOT EXISTS records(id TEXT PRIMARY KEY,record_key TEXT NOT NULL,subject_type TEXT NOT NULL,subject_id TEXT NOT NULL,value REAL NOT NULL,achieved_at INTEGER NOT NULL,season_id TEXT,FOREIGN KEY(season_id) REFERENCES competition_seasons(id))""",
            """CREATE TABLE IF NOT EXISTS save_metadata(id TEXT PRIMARY KEY,career_id INTEGER NOT NULL,save_version INTEGER NOT NULL,created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL,checksum_sha256 TEXT,FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE)""",
            """CREATE TABLE IF NOT EXISTS event_log(id TEXT PRIMARY KEY,career_id INTEGER NOT NULL,event_type TEXT NOT NULL,occurred_at INTEGER NOT NULL,payload_json TEXT NOT NULL,FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE)""",
            """CREATE TABLE IF NOT EXISTS migration_history(version INTEGER PRIMARY KEY,description TEXT NOT NULL,applied_at INTEGER NOT NULL,checksum TEXT NOT NULL)""",
            "CREATE INDEX IF NOT EXISTS idx_sponsorship_org_status ON sponsorship_contracts(organization_id,status)",
            "CREATE INDEX IF NOT EXISTS idx_finance_account_time ON finance_transactions(account_id,occurred_at)",
            "CREATE INDEX IF NOT EXISTS idx_news_published_category ON news_items(published_at,category)",
            "CREATE INDEX IF NOT EXISTS idx_job_offers_manager_status ON job_offers(manager_id,status)",
            "CREATE INDEX IF NOT EXISTS idx_scrim_schedule ON scrims(scheduled_at,status)",
            "CREATE INDEX IF NOT EXISTS idx_record_key_value ON records(record_key,value)"
        )
    }
}
