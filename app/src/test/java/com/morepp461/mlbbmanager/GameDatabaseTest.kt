package com.morepp461.mlbbmanager

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class GameDatabaseTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext<Context>().also {
        it.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    @Test
    fun createsVersionedSchemaAndSeedReferenceRows() {
        val db = GameDatabase(context())
        val sql = db.readableDatabase
        assertEquals(13, sql.version)
        assertEquals(23, sql.rawQuery("SELECT COUNT(*) FROM countries", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(5, sql.rawQuery("SELECT COUNT(*) FROM game_roles", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(90, sql.rawQuery("SELECT COUNT(*) FROM organizations", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(107, sql.rawQuery("SELECT COUNT(*) FROM teams", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(695, sql.rawQuery("SELECT COUNT(*) FROM players", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(188, sql.rawQuery("SELECT COUNT(*) FROM staff", null).use {
            it.moveToFirst(); it.getInt(0)
        })

        assertEquals(40, sql.rawQuery("SELECT COUNT(*) FROM players WHERE id LIKE 'fa26-%' AND is_active=1 AND is_fictional=1", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(24, sql.rawQuery("SELECT COUNT(*) FROM staff WHERE id LIKE 'fst26-%' AND is_fictional=1", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(40, sql.rawQuery("SELECT COUNT(*) FROM player_citizenships WHERE player_id LIKE 'fa26-%' AND is_primary=1", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(0, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE player_id LIKE 'fa26-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(0, sql.rawQuery("SELECT COUNT(*) FROM team_staff WHERE staff_id LIKE 'fst26-%'", null).use { it.moveToFirst(); it.getInt(0) })
        listOf("ID","PH","MY","SG","KH","TH","EG","SA").forEach { country ->
            assertEquals("free-agent nationality $country", 5, sql.rawQuery("SELECT COUNT(*) FROM players WHERE id LIKE 'fa26-' || lower(?) || '-%' AND nationality_country_id=?", arrayOf(country,country)).use { it.moveToFirst(); it.getInt(0) })
            assertEquals("fictional staff nationality $country", 3, sql.rawQuery("SELECT COUNT(*) FROM staff WHERE id LIKE 'fst26-' || lower(?) || '-%' AND country_id=?", arrayOf(country,country)).use { it.moveToFirst(); it.getInt(0) })
        }
        assertEquals(655, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(23, sql.rawQuery("SELECT COUNT(*) FROM competition_seasons", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(15, sql.rawQuery("SELECT COUNT(*) FROM competitions", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(9, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mplid-s18-team-%'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(8, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mpl26-ph-%'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(8, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mpl26-my-%'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(10, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mpl26-kh-%'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(10, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mpl26-sg-%'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(8, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mpl26-mena-%'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(16, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mdl26-id-team-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(12, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'mdl26-ph-team-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(116, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE competition_season_id='mdl-id-s13-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(83, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE competition_season_id='mdl-ph-s8-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(12, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE id LIKE 'dev26-my-team-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(297, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE competition_season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(49, sql.rawQuery("SELECT COUNT(*) FROM team_staff WHERE team_id LIKE 'mdl26-%' OR team_id LIKE 'dev26-my-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(17, sql.rawQuery("SELECT COUNT(*) FROM teams WHERE team_type='ACADEMY'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(0, sql.rawQuery("SELECT COUNT(*) FROM teams t WHERE t.team_type='ACADEMY' AND NOT EXISTS (SELECT 1 FROM team_staff ts WHERE ts.team_id=t.id)", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(94, sql.rawQuery("SELECT COUNT(*) FROM team_staff WHERE team_id LIKE 'mpl26-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM database_packages WHERE package_id='community.mpl-global-staff-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM database_packages WHERE package_id='community.fictional-free-agents-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(43, sql.rawQuery("SELECT COUNT(DISTINCT team_id) FROM team_staff WHERE team_id LIKE 'mpl26-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(98, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE competition_season_id='mal-my-s6-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(116, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE competition_season_id='mdl-id-s13-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(83, sql.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE competition_season_id='mdl-ph-s8-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(17, sql.rawQuery("SELECT COUNT(*) FROM team_staff WHERE team_id LIKE 'mdl26-id-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(17, sql.rawQuery("SELECT COUNT(*) FROM team_staff WHERE team_id LIKE 'mdl26-ph-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(15, sql.rawQuery("SELECT COUNT(*) FROM team_staff WHERE team_id LIKE 'dev26-my-%'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM database_packages WHERE package_id='community.development-leagues-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM database_packages WHERE package_id='community.mpl-global-staff-2026'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(164, sql.rawQuery("SELECT COUNT(*) FROM team_staff", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(3, sql.rawQuery("SELECT COUNT(*) FROM competitions WHERE tier='DEVELOPMENT'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM database_packages WHERE package_id='community.mpl-global-2026'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(18, sql.rawQuery("SELECT COUNT(*) FROM awards", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM competition_seasons WHERE id='msc-sea-cup-2017'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM competition_seasons WHERE id='mlbb-mid-season-cup-2026'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, sql.rawQuery("SELECT COUNT(*) FROM database_packages WHERE is_active=1", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='career_context'",null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=4",null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=7",null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=8",null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=9",null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=10",null).use { it.moveToFirst(); it.getInt(0) })\n        assertEquals(1,sql.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=13",null).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(db.verifyIntegrity().isEmpty())
        db.close()
    }

    @Test
    fun constraintsRejectInvalidPlayerAttributesAndBrokenForeignKeys() {
        val db = GameDatabase(context()).writableDatabase
        db.execSQL("INSERT INTO players(id,display_name) VALUES('p1','Player')")
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("INSERT INTO player_attributes(player_id,attribute_key,value) VALUES('p1','mechanics',101)")
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("INSERT INTO teams(id,organization_id,name,team_type) VALUES('t1','missing','Team','FIRST')")
        }
        db.close()
    }

    @Test
    fun communityImporterIsAtomicAndRejectsRulesAndSlots() {
        val helper = GameDatabase(context())
        val db = helper.writableDatabase
        val importer = DatabasePackageImporter(db)
        val invalid = """{"manifest":{"package_id":"community.demo","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Fixture"},"organizations":[{"id":"org-demo","name":"Demo"}],"teams":[{"id":"team-demo","organization_id":"missing","name":"Demo","team_type":"FIRST"}]}"""
        val failure = assertThrows(IllegalStateException::class.java) { importer.importJson(invalid) }
        assertTrue(failure.cause is SQLiteConstraintException)
        assertTrue(failure.message.orEmpty().contains("teams[0]"))
        assertEquals(0, db.rawQuery("SELECT COUNT(*) FROM organizations WHERE id='org-demo'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        val forbidden = """{"manifest":{"package_id":"community.rules","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Fixture"},"team_slots":[]}"""
        assertThrows(IllegalArgumentException::class.java) { importer.importJson(forbidden) }
        assertEquals(0, db.rawQuery("SELECT COUNT(*) FROM database_packages WHERE package_id='community.rules'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        helper.close()
    }

    @Test
    fun validCommunityPackageImportsWithProvenanceAndChecksum() {
        val helper = GameDatabase(context())
        val db = helper.writableDatabase
        val json = """{"manifest":{"package_id":"community.demo","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Original test data"},"organizations":[{"id":"org-demo","name":"Demo Org","country_id":"ID","is_fictional":true}],"teams":[{"id":"team-demo","organization_id":"org-demo","name":"Demo Team","team_type":"FIRST"}],"players":[{"id":"player-demo","display_name":"Demo Player","nationality_country_id":"ID","primary_role_id":"mid","is_fictional":true}],"player_attributes":[{"player_id":"player-demo","attribute_key":"mechanics","value":77}]}"""
        val result = DatabasePackageImporter(db).importJson(json)
        assertEquals("community.demo", result.packageId)
        assertEquals(64, result.checksumSha256.length)
        assertEquals(1, result.importedCounts["organizations"])
        assertEquals(1, result.importedCounts["teams"])
        assertEquals(1, result.importedCounts["players"])
        assertEquals(1, result.importedCounts["player_attributes"])
        assertEquals(6, db.rawQuery("SELECT COUNT(*) FROM import_history", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertTrue(helper.verifyIntegrity().isEmpty())
        helper.activatePackage("community.demo")
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM database_packages WHERE is_active=1", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        helper.close()
    }

    @Test
    fun communityImporterImportsStaffAssignmentsAndSeasonRosterLinks() {
        val helper = GameDatabase(context())
        val db = helper.writableDatabase
        val json = """{"manifest":{"package_id":"community.roster-test","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Roster test fixture"},"organizations":[{"id":"org-roster-test","name":"Roster Test"}],"teams":[{"id":"team-roster-test","organization_id":"org-roster-test","name":"Roster Test Team","team_type":"FIRST"}],"players":[{"id":"player-roster-test-1","display_name":"Test Player 1","primary_role_id":"mid"},{"id":"player-roster-test-2","display_name":"Test Player 2","primary_role_id":"exp"},{"id":"player-roster-test-3","display_name":"Test Player 3","primary_role_id":"jungle"},{"id":"player-roster-test-4","display_name":"Test Player 4","primary_role_id":"gold"},{"id":"player-roster-test-5","display_name":"Test Player 5","primary_role_id":"roam"},{"id":"player-roster-test-6","display_name":"Test Player 6","primary_role_id":"mid"}],"staff":[{"id":"staff-roster-test","display_name":"Test Coach","specialization":"Head Coach"}],"team_staff":[{"team_id":"team-roster-test","staff_id":"staff-roster-test","role":"Head Coach","starts_at":1789689600000}],"roster_registrations":[{"id":"registration-roster-test-1","team_id":"team-roster-test","player_id":"player-roster-test-1","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"registration-roster-test-2","team_id":"team-roster-test","player_id":"player-roster-test-2","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"registration-roster-test-3","team_id":"team-roster-test","player_id":"player-roster-test-3","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"registration-roster-test-4","team_id":"team-roster-test","player_id":"player-roster-test-4","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"registration-roster-test-5","team_id":"team-roster-test","player_id":"player-roster-test-5","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"registration-roster-test-6","team_id":"team-roster-test","player_id":"player-roster-test-6","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000}]}"""
        val result = DatabasePackageImporter(db).importJson(json)
        assertEquals(1, result.importedCounts["team_staff"])
        assertEquals(6, result.importedCounts["roster_registrations"])
        val invalidRoster = """{"manifest":{"package_id":"community.invalid-roster","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Invalid roster fixture"},"organizations":[{"id":"org-invalid-roster","name":"Invalid Roster"}],"teams":[{"id":"team-invalid-roster","organization_id":"org-invalid-roster","name":"Invalid Team","team_type":"FIRST"}],"players":[{"id":"invalid-player-1","display_name":"Invalid Player 1"},{"id":"invalid-player-2","display_name":"Invalid Player 2"},{"id":"invalid-player-3","display_name":"Invalid Player 3"},{"id":"invalid-player-4","display_name":"Invalid Player 4"},{"id":"invalid-player-5","display_name":"Invalid Player 5"}],"roster_registrations":[{"id":"invalid-registration-1","team_id":"team-invalid-roster","player_id":"invalid-player-1","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"invalid-registration-2","team_id":"team-invalid-roster","player_id":"invalid-player-2","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"invalid-registration-3","team_id":"team-invalid-roster","player_id":"invalid-player-3","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"invalid-registration-4","team_id":"team-invalid-roster","player_id":"invalid-player-4","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000},{"id":"invalid-registration-5","team_id":"team-invalid-roster","player_id":"invalid-player-5","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000}]}"""
        assertThrows(IllegalArgumentException::class.java) {
            DatabasePackageImporter(db).importJson(invalidRoster)
        }
        assertEquals(0, db.rawQuery(
            "SELECT COUNT(*) FROM organizations WHERE id='org-invalid-roster'",
            null
        ).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(helper.verifyIntegrity().isEmpty())
        helper.close()
    }

    @Test
    fun communityImporterPreservesExplicitNullsAsSqlNull() {
        val helper = GameDatabase(context())
        val db = helper.writableDatabase
        val json = """{"manifest":{"package_id":"community.null-fields","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Nullable field fixture"},"organizations":[{"id":"null-org","name":"Nullable Org","short_name":null,"country_id":null}],"teams":[{"id":"null-team","organization_id":"null-org","name":"Nullable Team","team_type":"FIRST","country_id":null}],"players":[{"id":"null-player","display_name":"Unknown Role Player","nationality_country_id":null,"primary_role_id":null,"birth_date":null}],"staff":[{"id":"null-staff","display_name":"Unknown Country Coach","specialization":"Coach","country_id":null}],"team_staff":[{"team_id":"null-team","staff_id":"null-staff","role":"Coach","starts_at":1789689600000}]}"""
        val result = DatabasePackageImporter(db).importJson(json)
        assertEquals(1, result.importedCounts["players"])
        assertEquals(1, result.importedCounts["staff"])
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM players WHERE id='null-player' AND nationality_country_id IS NULL AND primary_role_id IS NULL AND birth_date IS NULL", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM staff WHERE id='null-staff' AND country_id IS NULL", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM organizations WHERE id='null-org' AND short_name IS NULL AND country_id IS NULL", null).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(helper.verifyIntegrity().isEmpty())
        helper.close()
    }

    @Test
    fun referenceSnapshotAllowsFivePlayerProfessionalLineupsWithoutChangingCareerRules() {
        val helper = GameDatabase(context())
        val db = helper.writableDatabase
        val players = (1..5).joinToString(",") { index ->
            """{"id":"ref-player-$index","display_name":"Reference Player $index"}"""
        }
        val registrations = (1..5).joinToString(",") { index ->
            """{"id":"ref-registration-$index","team_id":"ref-team","player_id":"ref-player-$index","competition_season_id":"mpl-id-s18-2026","registered_at":1789689600000}"""
        }
        val json = """{"manifest":{"package_id":"community.reference-five","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"FACTUAL_REFERENCE","source_name":"Verified professional roster snapshot","roster_validation_mode":"REFERENCE_SNAPSHOT"},"organizations":[{"id":"ref-org","name":"Reference Org"}],"teams":[{"id":"ref-team","organization_id":"ref-org","name":"Reference Team","team_type":"FIRST"}],"players":[$players],"roster_registrations":[$registrations]}"""
        val result = DatabasePackageImporter(db).importJson(json)
        assertEquals(5, result.importedCounts["roster_registrations"])
        assertTrue(helper.verifyIntegrity().isEmpty())
        helper.close()
    }

    @Test
    fun stageOneCareerRowsSurviveVersionOneToTwoUpgrade() {
        val context = context()
        val legacy = object : SQLiteOpenHelper(context, GameDatabase.DATABASE_NAME, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE careers (id INTEGER PRIMARY KEY AUTOINCREMENT, manager_name TEXT NOT NULL, organization_name TEXT NOT NULL, difficulty TEXT NOT NULL, created_at INTEGER NOT NULL)"
                )
            }
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        legacy.writableDatabase.insertOrThrow(
            "careers",
            null,
            android.content.ContentValues().apply {
                put("manager_name", "Legacy GM")
                put("organization_name", "Legacy Org")
                put("difficulty", "Proplayer")
                put("created_at", 1L)
            }
        )
        legacy.close()

        val db = GameDatabase(context)
        val loaded = db.readableDatabase.rawQuery(
            "SELECT manager_name FROM careers WHERE id=1",
            null
        ).use { cursor ->
            assertTrue("Legacy career row must survive migration", cursor.moveToFirst())
            cursor.getString(0)
        }
        assertEquals("Legacy GM", loaded)
        assertEquals(13, db.readableDatabase.version)
        assertTrue(db.verifyIntegrity().isEmpty())
        assertEquals(1, db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM database_packages WHERE package_id='community.mpl-id-s18-2026'",
            null
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(40, db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM players WHERE id LIKE 'fa26-%' AND is_fictional=1",
            null
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(24, db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM staff WHERE id LIKE 'fst26-%' AND is_fictional=1",
            null
        ).use { it.moveToFirst(); it.getInt(0) })

        db.close()
    }
}
