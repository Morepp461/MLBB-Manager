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
        assertEquals(3, sql.version)
        assertEquals(22, sql.rawQuery("SELECT COUNT(*) FROM countries", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(5, sql.rawQuery("SELECT COUNT(*) FROM game_roles", null).use {
            it.moveToFirst(); it.getInt(0)
        })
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
        assertThrows(SQLiteConstraintException::class.java) { importer.importJson(invalid) }
        assertEquals(0, db.rawQuery("SELECT COUNT(*) FROM organizations WHERE id='org-demo'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        val forbidden = """{"manifest":{"package_id":"community.rules","version":"1.0.0","content_schema_version":1,"min_game_version":"0.1.0","license_id":"CC0-1.0","source_name":"Fixture"},"team_slots":[]}"""
        assertThrows(IllegalArgumentException::class.java) { importer.importJson(forbidden) }
        assertEquals(0, db.rawQuery("SELECT COUNT(*) FROM database_packages", null).use {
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
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM import_history", null).use {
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
    fun stageOneCareerRowsSurviveVersionOneToThreeUpgrade() {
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
        assertEquals(3, db.readableDatabase.version)
        assertTrue(db.verifyIntegrity().isEmpty())
        db.close()
    }

    @Test
    fun versionTwoDatabaseMigratesToThreeWithoutLosingCareerRows() {
        val context=context()
        val initial=GameDatabase(context)
        val db=initial.writableDatabase
        db.execSQL("INSERT INTO careers(manager_name,organization_name,difficulty,created_at) VALUES('Stage Two GM','Stage Two Org','Medium',123)")
        db.execSQL("DELETE FROM migration_history WHERE version=3")
        listOf("career_slot_replacements","organization_creation_steps","organization_board_targets","career_organization_boards","manager_reputation","career_context","official_competition_slots").forEach { table ->
            db.execSQL("DROP TABLE IF EXISTS $table")
        }
        db.version=2
        initial.close()

        val upgraded=GameDatabase(context)
        val upgradedDb=upgraded.readableDatabase
        assertEquals(3,upgradedDb.version)
        assertEquals("Stage Two GM",upgradedDb.rawQuery("SELECT manager_name FROM careers WHERE manager_name='Stage Two GM'",null).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        })
        assertEquals(1,upgradedDb.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=3",null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertTrue(upgraded.verifyIntegrity().isEmpty())
        upgraded.close()
    }

}
