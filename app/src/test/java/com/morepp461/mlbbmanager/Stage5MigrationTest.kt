package com.morepp461.mlbbmanager

import android.content.ContentValues
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class Stage5MigrationTest {
    @Test fun versionTenUpgradeCreatesStageFiveSchemaAndPreservesCareerData() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)

        val initial=GameDatabase(context)
        val oldDb=initial.writableDatabase
        val careerId=oldDb.insertOrThrow("careers",null,ContentValues().apply {
            put("manager_name","Stage 5 Migration QA")
            put("organization_name","Migration Preservation Test")
            put("difficulty","Medium")
            put("created_at",System.currentTimeMillis())
        })

        // Reconstruct the Stage 4/v10 shape: temporarily disable FK enforcement while
        // removing Stage 5 snapshots, because v10 has not generated those snapshot rows.
        // The migration must recreate the referenced immutable rule rows before FK checks resume.
        oldDb.execSQL("PRAGMA foreign_keys=OFF")
        oldDb.execSQL("DELETE FROM official_competition_slots WHERE id LIKE 'st5-slot:%'")
        oldDb.execSQL("DELETE FROM competition_rules WHERE id LIKE '%-stage5-2026-v1'")
        oldDb.execSQL("DELETE FROM calendar_events")
        listOf(
            "national_event_bracket_nodes",
            "national_event_results",
            "national_event_entries",
            "national_events",
            "national_team_callups",
            "national_team_appointments",
            "national_team_job_offers",
            "national_team_staff",
            "national_teams",
            "competition_bracket_nodes",
            "competition_registration_windows",
            "calendar_events",
            "fixture_metadata",
            "fixture_results",
            "competition_entries",
            "competition_format_profiles"
        ).forEach { oldDb.execSQL("DROP TABLE IF EXISTS $it") }

        // Remove Stage 6 additions and reconstruct the original v10 proficiency table.
        listOf(
            "match_events",
            "match_draft_actions",
            "match_player_stats",
            "match_team_stats",
            "match_games",
            "match_series",
            "hero_role_profiles",
            "team_tactics_profiles"
        ).forEach { oldDb.execSQL("DROP TABLE IF EXISTS $it") }
        oldDb.execSQL("""CREATE TABLE player_hero_proficiency_legacy(
            player_id TEXT NOT NULL,hero_id TEXT NOT NULL,
            proficiency INTEGER NOT NULL CHECK(proficiency BETWEEN 1 AND 100),
            PRIMARY KEY(player_id,hero_id),
            FOREIGN KEY(player_id) REFERENCES players(id) ON DELETE CASCADE,
            FOREIGN KEY(hero_id) REFERENCES heroes(id) ON DELETE CASCADE
        )""")
        oldDb.execSQL("""INSERT INTO player_hero_proficiency_legacy(player_id,hero_id,proficiency)
            SELECT player_id,hero_id,proficiency FROM player_hero_proficiency""")
        oldDb.execSQL("DROP TABLE player_hero_proficiency")
        oldDb.execSQL("ALTER TABLE player_hero_proficiency_legacy RENAME TO player_hero_proficiency")
        oldDb.execSQL("DELETE FROM migration_history WHERE version IN (11,12)")
        oldDb.execSQL("PRAGMA foreign_keys=ON")
        oldDb.execSQL("PRAGMA user_version=10")
        initial.close()

        val upgraded=GameDatabase(context)
        val db=upgraded.writableDatabase
        assertEquals(16, db.version)
        assertEquals(1,db.rawQuery(
            "SELECT 1 FROM careers WHERE id=? AND manager_name='Stage 5 Migration QA'",
            arrayOf(careerId.toString())
        ).count)
        listOf(
            "competition_format_profiles",
            "competition_entries",
            "fixture_results",
            "fixture_metadata",
            "calendar_events",
            "competition_registration_windows",
            "competition_bracket_nodes",
            "national_teams",
            "national_team_staff",
            "national_team_callups",
            "national_events",
            "national_event_entries",
            "national_event_results",
            "national_event_bracket_nodes"
        ).forEach { table ->
            assertEquals("missing Stage 5 table: $table",1,db.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",
                arrayOf(table)
            ).count)
        }
        assertEquals(13,db.rawQuery(
            "SELECT COUNT(*) FROM competition_format_profiles",
            null
        ).use { it.moveToFirst();it.getInt(0) })
        assertEquals(9,db.rawQuery(
            "SELECT COUNT(*) FROM competition_format_profiles WHERE verified=1",
            null
        ).use { it.moveToFirst();it.getInt(0) })
        assertEquals(9,db.rawQuery(
            "SELECT COUNT(*) FROM competition_rules WHERE is_official=1 AND rules_version='stage5-2026-v1'",
            null
        ).use { it.moveToFirst();it.getInt(0) })
        assertTrue(db.rawQuery(
            "SELECT COUNT(*) FROM official_competition_slots WHERE id LIKE 'st5-slot:%'",
            null
        ).use { it.moveToFirst();it.getInt(0) } >= 50)
        assertEquals(1,db.rawQuery(
            "SELECT 1 FROM migration_history WHERE version=11",
            null
        ).count)
        assertEquals(1,db.rawQuery(
            "SELECT 1 FROM migration_history WHERE version=12",
            null
        ).count)
        assertEquals(20,db.rawQuery(
            "SELECT COUNT(*) FROM hero_role_profiles",
            null
        ).use { it.moveToFirst();it.getInt(0) })
        assertTrue(db.rawQuery(
            "PRAGMA table_info(player_hero_proficiency)",
            null
        ).use { cursor ->
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(1) == "updated_at") found = true
            found
        })
        assertEquals("every 2026 season must point at a restored rules snapshot",0,db.rawQuery(
            """SELECT COUNT(*) FROM competition_seasons s
               LEFT JOIN competition_rules r ON r.id=s.rule_snapshot_id
               WHERE s.season_label LIKE '%2026%' AND r.id IS NULL""",
            null
        ).use { it.moveToFirst();it.getInt(0) })
        val integrityErrors=upgraded.verifyIntegrity()
        assertTrue(integrityErrors.toString(),integrityErrors.isEmpty())
        upgraded.close()
    }
}
