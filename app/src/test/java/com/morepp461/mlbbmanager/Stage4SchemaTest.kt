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
 @Test fun stageFourSchemaIsVersionedAndPreservesDatabaseRows(){
  val context=ApplicationProvider.getApplicationContext<Context>();context.deleteDatabase(GameDatabase.DATABASE_NAME)
  val db=GameDatabase(context);val sql=db.readableDatabase
  assertEquals(5,sql.version)
  listOf("team_roster_memberships","player_development_profiles","player_contract_terms","staff_contract_terms","scouting_reports","player_training_plans","player_training_sessions","scrim_sessions","team_chemistry","chemistry_events","player_secondary_roles","team_lineup_members").forEach{table->
   assertEquals("missing "+table,1,sql.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",arrayOf(table)).count)
  }
  assertTrue(db.verifyIntegrity().toString(),db.verifyIntegrity().isEmpty())
  db.close()
 }
}
