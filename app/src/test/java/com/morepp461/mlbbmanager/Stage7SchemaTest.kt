package com.morepp461.mlbbmanager

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class Stage7SchemaTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext<Context>().also {
        it.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    @Test
    fun createsStage7TablesAndPreservesImmutableCompetitionTables() {
        val database = GameDatabase(context())
        val db = database.writableDatabase
        val required = listOf(
            "organization_ai_profiles", "world_ticks", "finance_ledger", "organization_debts",
            "debt_payments", "sponsor_deals", "organization_financial_status", "world_news",
            "world_rivalries", "world_history_events", "world_awards", "world_hall_of_fame",
            "world_records", "player_retirements", "retired_media_profiles", "regen_generation_log", "organization_prize_splits",
            "season_prize_splits", "prize_distribution_events", "save_slots",
            "save_snapshots", "save_event_log", "editor_package_revisions"
        )
        required.forEach { table ->
            assertTrue("missing Stage 7 table $table", db.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)
            ).use { it.moveToFirst() })
        }
        assertEquals(17, db.version)
        assertTrue(database.verifyIntegrity().isEmpty())
        val officialSlotColumns = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(official_competition_slots)", null).use { c ->
            while (c.moveToNext()) officialSlotColumns += c.getString(1)
        }
        assertTrue(officialSlotColumns.containsAll(listOf("competition_id", "slot_key", "rules_version", "source_hash", "is_active")))
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=13", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=14", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=15", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=16", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=17", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        listOf("facilities", "news_items", "rivalries", "awards", "hall_of_fame_entries", "records").forEach { table ->
            val columns = mutableSetOf<String>()
            db.rawQuery("PRAGMA table_info(\"$table\")", null).use { cursor ->
                while (cursor.moveToNext()) columns += cursor.getString(1)
            }
            assertTrue("$table must retain package provenance", columns.containsAll(listOf("source_id", "package_id")))
        }
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='save_catalog'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertTrue(db.rawQuery("PRAGMA foreign_key_list(save_snapshots)", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(2) == "save_catalog") found = true
            found
        })
        assertTrue(db.rawQuery("PRAGMA foreign_key_list(save_event_log)", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(2) == "save_catalog") found = true
            found
        })
        database.close()
    }

    @Test
    fun stage7SchemaEnsureIsIdempotent() {
        val database = GameDatabase(context())
        val db = database.writableDatabase
        Stage7Schema.ensure(db)
        Stage7Schema.ensure(db)
        assertEquals(17, db.version)
        assertTrue(database.verifyIntegrity().isEmpty())
        database.close()
    }

    @Test
    fun upgradesV16DatabaseWithoutDroppingExistingFacilityRows() {
        val context = context()
        val original = GameDatabase(context)
        val oldDb = original.writableDatabase
        val organizationId = oldDb.rawQuery("SELECT id FROM organizations ORDER BY id LIMIT 1", null).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        oldDb.insertOrThrow("facilities", null, android.content.ContentValues().apply {
            put("id", "legacy-facility-v16")
            put("organization_id", organizationId)
            put("facility_type", "TRAINING")
            put("level", 1)
            put("condition_percent", 80)
        })
        oldDb.delete("migration_history", "version=17", null)
        oldDb.version = 16
        original.close()

        val upgraded = GameDatabase(context)
        val db = upgraded.writableDatabase
        assertEquals(17, db.version)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM facilities WHERE id='legacy-facility-v15'", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        val columns = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(facilities)", null).use { cursor ->
            while (cursor.moveToNext()) columns += cursor.getString(1)
        }
        assertTrue(columns.containsAll(listOf("source_id", "package_id")))
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM migration_history WHERE version=17", null).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertTrue(upgraded.verifyIntegrity().isEmpty())
        upgraded.close()
    }

    @Test
    fun editorValidationRejectsDuplicateIdsAndProtectedCompetitionFields() {
        val store = Stage7SystemsStore(context())
        val issues = store.validateEditorRecords(listOf(
            mapOf("id" to "hero:one", "display_name" to "Hero"),
            mapOf("id" to "hero:one", "competition_rule_snapshot" to "{}"),
            mapOf("id" to "", "slot_count" to "10")
        ))
        assertTrue(issues.any { it.message.contains("Duplicate id") })
        assertTrue(issues.any { it.message.contains("immutable") })
        assertTrue(issues.any { it.message.contains("Stable id") })
        store.close()
    }
}
