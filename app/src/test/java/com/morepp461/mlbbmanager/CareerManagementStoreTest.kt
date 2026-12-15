package com.morepp461.mlbbmanager

import android.content.Context
import android.content.ContentValues
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[29])
class CareerManagementStoreTest {
    @Test fun unemployedCareerPersistsManagerBackgroundAndDifficulty() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        val home=store.startCareer(CareerStartOptions("GM Test","2000-01-01","ID","ANALYST","Medium","UNEMPLOYED"))
        assertEquals("UNEMPLOYED",home.employmentStatus)
        assertEquals("ANALYST",home.background)
        assertEquals("Medium",home.difficulty)
        assertNull(home.organizationName)
        store.close()
    }

    @Test fun rejectsInvalidDifficultyAndBackground() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        assertThrows(IllegalArgumentException::class.java) {
            store.startCareer(CareerStartOptions("GM Test",null,null,"ANALYST","Impossible","UNEMPLOYED"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.startCareer(CareerStartOptions("GM Test",null,null,"UNKNOWN","Medium","UNEMPLOYED"))
        }
        store.close()
    }

    @Test fun createOrganizationRequiresRealOfficialSlotAndCreatesOwnerBoardAndTeamShells() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        val db=store.writableDatabase
        db.execSQL("INSERT INTO competitions(id,name,tier,is_active) VALUES('comp:test','Test League','PRO',1)")
        db.execSQL("INSERT INTO competition_rules(id,competition_id,rules_version,rules_json,content_hash,is_official) VALUES('rule:test','comp:test','1.0','{}','${"a".repeat(64)}',1)")
        db.execSQL("INSERT INTO official_competition_slots(id,competition_id,slot_key,slot_label,rules_version,source_hash) VALUES('slot:test','comp:test','slot-1','Test Slot','1.0','${"b".repeat(64)}')")
        val home=store.startCareer(CareerStartOptions(
            managerName="GM Test",birthDate=null,countryId="ID",background="EXPERIENCED_MANAGER",difficulty="Medium",
            mode="CREATE_ORGANIZATION",organizationName="Test Org",competitionId="comp:test",slotId="slot:test",
            ownerName="Test Owner",boardTargetType="TOP_HALF",boardTargetValue="Top half"
        ))
        assertEquals("Test Org",home.organizationName)
        assertEquals("Test Owner",home.ownerName)
        assertEquals("Top half",home.target)
        assertEquals(2,home.creationStep)
        assertEquals(2,db.rawQuery("SELECT id FROM teams WHERE organization_id=(SELECT current_organization_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count)
        assertEquals(1,db.rawQuery("SELECT id FROM organization_creation_steps WHERE career_id=?",arrayOf(home.careerId.toString())).count)\n        db.rawQuery("SELECT first_team_roster_target,academy_roster_target FROM organization_creation_steps WHERE career_id=?",arrayOf(home.careerId.toString())).use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals(6,cursor.getInt(0)); assertEquals(6,cursor.getInt(1)) }
        store.close()
    }

    @Test fun slotMustBelongToSelectedCompetition() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        val db=store.writableDatabase
        db.execSQL("INSERT INTO competitions(id,name,tier,is_active) VALUES('comp:a','A','PRO',1)")
        db.execSQL("INSERT INTO competitions(id,name,tier,is_active) VALUES('comp:b','B','PRO',1)")
        db.execSQL("INSERT INTO competition_rules(id,competition_id,rules_version,rules_json,content_hash,is_official) VALUES('rule:b','comp:b','1.0','{}','${"a".repeat(64)}',1)")
        db.execSQL("INSERT INTO official_competition_slots(id,competition_id,slot_key,slot_label,rules_version,source_hash) VALUES('slot:b','comp:b','slot-1','B Slot','1.0','${"b".repeat(64)}')")
        assertThrows(IllegalArgumentException::class.java) {
            store.startCareer(CareerStartOptions("GM",null,"ID","BEGINNER","Medium","CREATE_ORGANIZATION",
                organizationName="Org",competitionId="comp:a",slotId="slot:b",ownerName="Owner"))
        }
        store.close()
    }
}
