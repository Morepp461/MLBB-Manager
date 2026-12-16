package com.morepp461.mlbbmanager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[29])
class Stage4SchemaTest {

 @Test fun versionFourMigrationAddsStageFourWithoutLosingCareerOrRosterRegistrations(){
  val context=ApplicationProvider.getApplicationContext<Context>()
  context.deleteDatabase(GameDatabase.DATABASE_NAME)
  val initial=GameDatabase(context)
  val db=initial.writableDatabase
  db.insertOrThrow("careers",null,android.content.ContentValues().apply{
   put("manager_name","Migration GM");put("organization_name","Migration Org");put("difficulty","Medium");put("created_at",System.currentTimeMillis())
  })
  val originalPlayers=db.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE released_at IS NULL",null).use{it.moveToFirst();it.getInt(0)}
  listOf("team_lineup_members","player_secondary_roles","chemistry_events","team_chemistry","player_training_sessions","player_training_plans","scouting_reports","staff_contract_terms","player_contract_terms","player_development_profiles","team_roster_memberships","scrim_sessions","transfer_negotiations","player_contract_negotiations").forEach{db.execSQL("DROP TABLE IF EXISTS "+it)}
  db.execSQL("DELETE FROM migration_history WHERE version IN (5,6)")
  db.execSQL("PRAGMA user_version=4")
  initial.close()

  val upgraded=GameDatabase(context)
  val migrated=upgraded.writableDatabase
  assertEquals(17, migrated.version)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM careers WHERE manager_name='Migration GM'",null).count)
  assertTrue(originalPlayers>0)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM migration_history WHERE version=5",null).count)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM migration_history WHERE version=6",null).count)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM pragma_table_info('loans') WHERE name='returned_at'",null).count)
  assertTrue(migrated.rawQuery("SELECT COUNT(*) FROM team_roster_memberships",null).use{it.moveToFirst();it.getInt(0)}>0)
  listOf("team_lineup_members","player_secondary_roles","player_contract_negotiations","transfer_negotiations").forEach{table->
   assertEquals("missing "+table,1,migrated.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",arrayOf(table)).count)
  }
  assertTrue(upgraded.verifyIntegrity().isEmpty())
  upgraded.close()
 }

 @Test fun versionSevenUpgradeImportsDevelopmentAndGlobalStaffPackagesWithoutLosingCareerData(){
  val context=ApplicationProvider.getApplicationContext<Context>()
  context.deleteDatabase(GameDatabase.DATABASE_NAME)
  val initial=GameDatabase(context)
  val db=initial.writableDatabase
  db.insertOrThrow("careers",null,android.content.ContentValues().apply{
   put("manager_name","V7 Migration GM");put("organization_name","V7 Migration Org");put("difficulty","Medium");put("created_at",System.currentTimeMillis())
  })
  db.execSQL("DELETE FROM roster_registrations WHERE competition_season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  // Simulate a genuine v7 database: derived Stage 4 membership rows do not exist yet.
  db.execSQL("DELETE FROM team_roster_memberships WHERE team_id LIKE 'mdl26-%' OR team_id LIKE 'dev26-my-%'")
  db.execSQL("DELETE FROM team_staff WHERE team_id LIKE 'mdl26-%' OR team_id LIKE 'dev26-my-%' OR staff_id LIKE 'mpl26-staff-%' OR staff_id LIKE 'fst26-%'")
  db.execSQL("DELETE FROM player_citizenships WHERE player_id LIKE 'fa26-%'")
  db.execSQL("DELETE FROM players WHERE id LIKE 'mdl26-%' OR id LIKE 'dev26-my-player-%' OR id LIKE 'fa26-%'")
  db.execSQL("DELETE FROM staff WHERE id LIKE 'mdl26-%' OR id LIKE 'dev26-my-staff-%' OR id LIKE 'mpl26-staff-%' OR id LIKE 'fst26-%'")
  db.execSQL("DELETE FROM teams WHERE id LIKE 'mdl26-%' OR id LIKE 'dev26-my-team-%'")
  // Remove Stage 5 dependent rows before deleting the Stage 4 competition seed records.
  db.execSQL("DELETE FROM career_slot_replacements WHERE slot_id IN (SELECT id FROM official_competition_slots WHERE competition_id IN ('mdl-id','mdl-ph','mal-my'))")
  db.execSQL("DELETE FROM official_competition_slots WHERE competition_id IN ('mdl-id','mdl-ph','mal-my')")
  db.execSQL("DELETE FROM competition_format_profiles WHERE competition_id IN ('mdl-id','mdl-ph','mal-my')")
  db.execSQL("DELETE FROM competition_entries WHERE season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  db.execSQL("DELETE FROM competition_registration_windows WHERE season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  db.execSQL("DELETE FROM competition_bracket_nodes WHERE season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  db.execSQL("DELETE FROM calendar_events WHERE competition_season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  db.execSQL("DELETE FROM organizations WHERE id LIKE 'mdl26-%' OR id LIKE 'dev26-my-org-%'")
  db.execSQL("DELETE FROM stages WHERE season_id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  db.execSQL("DELETE FROM competition_seasons WHERE id IN ('mdl-id-s13-2026','mdl-ph-s8-2026','mal-my-s6-2026')")
  db.execSQL("DELETE FROM competition_rules WHERE competition_id IN ('mdl-id','mdl-ph','mal-my')")
  db.execSQL("DELETE FROM competitions WHERE id IN ('mdl-id','mdl-ph','mal-my')")
  db.execSQL("DELETE FROM import_history WHERE package_id IN ('community.development-leagues-2026','community.mpl-global-staff-2026','community.fictional-free-agents-2026')")
  db.execSQL("DELETE FROM database_packages WHERE package_id IN ('community.development-leagues-2026','community.mpl-global-staff-2026','community.fictional-free-agents-2026')")
  db.execSQL("DELETE FROM data_sources WHERE source_id IN ('package:community.development-leagues-2026','package:community.mpl-global-staff-2026','package:community.fictional-free-agents-2026','source:mdl-development-calendar-2026','source:mdl-ph-s8-2026','source:mal-my-s6-2026')")
  db.execSQL("DELETE FROM migration_history WHERE version IN (8,9)")
  db.execSQL("PRAGMA user_version=7")
  initial.close()

  val upgraded=GameDatabase(context)
  val migrated=upgraded.writableDatabase
  assertEquals(17, migrated.version)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM careers WHERE manager_name='V7 Migration GM'",null).count)
  assertEquals(17,migrated.rawQuery("SELECT 1 FROM teams WHERE id LIKE 'mdl26-id-team-%'",null).count)
  assertEquals(12,migrated.rawQuery("SELECT 1 FROM teams WHERE id LIKE 'mdl26-ph-team-%'",null).count)
  assertEquals(12,migrated.rawQuery("SELECT 1 FROM teams WHERE id LIKE 'dev26-my-team-%'",null).count)
  assertEquals(98,migrated.rawQuery("SELECT 1 FROM roster_registrations WHERE competition_season_id='mal-my-s6-2026'",null).count)
  assertEquals(116,migrated.rawQuery("SELECT 1 FROM roster_registrations WHERE competition_season_id='mdl-id-s13-2026'",null).count)
  assertEquals(83,migrated.rawQuery("SELECT 1 FROM roster_registrations WHERE competition_season_id='mdl-ph-s8-2026'",null).count)
  assertEquals(49,migrated.rawQuery("SELECT 1 FROM team_staff WHERE team_id LIKE 'mdl26-%' OR team_id LIKE 'dev26-my-%'",null).count)
  assertEquals(17,migrated.rawQuery("SELECT 1 FROM teams WHERE team_type='ACADEMY'",null).count)
  assertEquals(0,migrated.rawQuery("SELECT 1 FROM teams t WHERE t.team_type='ACADEMY' AND NOT EXISTS (SELECT 1 FROM team_staff ts WHERE ts.team_id=t.id)",null).count)
  assertEquals(94,migrated.rawQuery("SELECT 1 FROM team_staff WHERE team_id LIKE 'mpl26-%'",null).count)
  assertEquals(695,migrated.rawQuery("SELECT COUNT(*) FROM players",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(188,migrated.rawQuery("SELECT COUNT(*) FROM staff",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(40,migrated.rawQuery("SELECT COUNT(*) FROM players WHERE id LIKE 'fa26-%' AND is_fictional=1",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(24,migrated.rawQuery("SELECT COUNT(*) FROM staff WHERE id LIKE 'fst26-%' AND is_fictional=1",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM database_packages WHERE package_id='community.fictional-free-agents-2026'",null).count)

  assertEquals(164,migrated.rawQuery("SELECT COUNT(*) FROM team_staff",null).use{it.moveToFirst();it.getInt(0)})
  val activeRegistrations=migrated.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE released_at IS NULL",null).use{it.moveToFirst();it.getInt(0)}
  val activePlayers=migrated.rawQuery("SELECT COUNT(*) FROM players WHERE is_active=1",null).use{it.moveToFirst();it.getInt(0)}
  val activeTeams=migrated.rawQuery("SELECT COUNT(*) FROM teams WHERE is_active=1",null).use{it.moveToFirst();it.getInt(0)}
  assertEquals(activeRegistrations,migrated.rawQuery("SELECT COUNT(*) FROM team_roster_memberships WHERE left_at IS NULL",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(activePlayers,migrated.rawQuery("SELECT COUNT(*) FROM player_development_profiles",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(activeTeams,migrated.rawQuery("SELECT COUNT(*) FROM team_chemistry",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM migration_history WHERE version=8",null).count)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM migration_history WHERE version=9",null).count)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM migration_history WHERE version=10",null).count)
  assertTrue(upgraded.verifyIntegrity().isEmpty())
  upgraded.close()
 }

 @Test fun stageFourSchemaIsVersionedAndPreservesDatabaseRows(){
  val context=ApplicationProvider.getApplicationContext<Context>();context.deleteDatabase(GameDatabase.DATABASE_NAME)
  val db=GameDatabase(context);val sql=db.readableDatabase
  assertEquals(17, sql.version)
  listOf("team_roster_memberships","player_development_profiles","player_contract_terms","staff_contract_terms","scouting_reports","player_training_plans","player_training_sessions","scrim_sessions","team_chemistry","chemistry_events","player_secondary_roles","team_lineup_members").forEach{table->
   assertEquals("missing "+table,1,sql.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",arrayOf(table)).count)
  }
  assertTrue(db.verifyIntegrity().toString(),db.verifyIntegrity().isEmpty())
  db.close()
 }

 @Test fun versionNineUpgradeAddsFictionalFreeAgentAndStaffPoolsWithoutLosingCareerData(){
  val context=ApplicationProvider.getApplicationContext<Context>()
  context.deleteDatabase(GameDatabase.DATABASE_NAME)
  val initial=GameDatabase(context)
  val db=initial.writableDatabase
  db.insertOrThrow("careers",null,android.content.ContentValues().apply{
   put("manager_name","V9 Migration GM");put("organization_name","V9 Migration Org");put("difficulty","Medium");put("created_at",System.currentTimeMillis())
  })
  db.execSQL("DELETE FROM player_citizenships WHERE player_id LIKE 'fa26-%'")
  db.execSQL("DELETE FROM players WHERE id LIKE 'fa26-%'")
  db.execSQL("DELETE FROM staff WHERE id LIKE 'fst26-%'")
  db.execSQL("DELETE FROM import_history WHERE package_id='community.fictional-free-agents-2026'")
  db.execSQL("DELETE FROM database_packages WHERE package_id='community.fictional-free-agents-2026'")
  db.execSQL("DELETE FROM data_sources WHERE source_id='package:community.fictional-free-agents-2026'")
  db.execSQL("DELETE FROM migration_history WHERE version=10")
  db.execSQL("PRAGMA user_version=9")
  initial.close()

  val upgraded=GameDatabase(context)
  val migrated=upgraded.writableDatabase
  assertEquals(17, migrated.version)
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM careers WHERE manager_name='V9 Migration GM'",null).count)
  assertEquals(40,migrated.rawQuery("SELECT COUNT(*) FROM players WHERE id LIKE 'fa26-%' AND is_fictional=1",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(24,migrated.rawQuery("SELECT COUNT(*) FROM staff WHERE id LIKE 'fst26-%' AND is_fictional=1",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(0,migrated.rawQuery("SELECT COUNT(*) FROM roster_registrations WHERE player_id LIKE 'fa26-%'",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(0,migrated.rawQuery("SELECT COUNT(*) FROM team_staff WHERE staff_id LIKE 'fst26-%'",null).use{it.moveToFirst();it.getInt(0)})
  assertEquals(1,migrated.rawQuery("SELECT 1 FROM migration_history WHERE version=10",null).count)
  assertTrue(upgraded.verifyIntegrity().isEmpty())
  upgraded.close()
 }

}
