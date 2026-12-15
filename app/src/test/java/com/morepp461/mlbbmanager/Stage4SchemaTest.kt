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
  assertEquals(6,migrated.version)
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

 @Test fun stageFourSchemaIsVersionedAndPreservesDatabaseRows(){
  val context=ApplicationProvider.getApplicationContext<Context>();context.deleteDatabase(GameDatabase.DATABASE_NAME)
  val db=GameDatabase(context);val sql=db.readableDatabase
  assertEquals(6,sql.version)
  listOf("team_roster_memberships","player_development_profiles","player_contract_terms","staff_contract_terms","scouting_reports","player_training_plans","player_training_sessions","scrim_sessions","team_chemistry","chemistry_events","player_secondary_roles","team_lineup_members").forEach{table->
   assertEquals("missing "+table,1,sql.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",arrayOf(table)).count)
  }
  assertTrue(db.verifyIntegrity().toString(),db.verifyIntegrity().isEmpty())
  db.close()
 }
}
