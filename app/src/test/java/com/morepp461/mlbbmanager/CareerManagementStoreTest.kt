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
        assertEquals(1,store.writableDatabase.rawQuery("SELECT version FROM migration_history WHERE version=4",null).count)
        assertEquals("ANALYST",home.background)
        assertEquals("Indonesian",home.primaryLanguageName)
        assertEquals(1,store.writableDatabase.rawQuery("SELECT manager_id FROM manager_language_profiles WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?) AND is_primary=1",arrayOf(home.careerId.toString())).count)
        assertEquals("Medium",home.difficulty)
        assertEquals(14,home.globalReputation)
        assertEquals(16,home.regionalReputation)
        assertEquals(30,home.rosterBuilding)
        assertNull(home.organizationName)
        assertEquals(1,store.writableDatabase.rawQuery("SELECT manager_id FROM manager_regional_reputation WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count)
        assertTrue(store.writableDatabase.rawQuery("SELECT manager_id FROM manager_tier_reputation WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count>0)
        store.setRegionalReputation(home.careerId,"sea",33)
        store.setTierReputation(home.careerId,"PRO",44)
        assertEquals(33,store.writableDatabase.rawQuery("SELECT score FROM manager_regional_reputation WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?) AND region_id='sea'",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(33,store.home()?.regionalReputation)
        assertEquals(44,store.writableDatabase.rawQuery("SELECT score FROM manager_tier_reputation WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?) AND competition_tier='PRO'",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(33,store.home()?.regionalReputation)
        assertEquals(store.writableDatabase.rawQuery("SELECT CAST(AVG(score) AS INTEGER) FROM manager_tier_reputation WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getInt(0) },store.home()?.tierReputation)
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

    @Test fun birthDateAndNationalityAreMandatoryAndBirthDateCannotBeInFuture() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        assertThrows(IllegalArgumentException::class.java) {
            store.startCareer(CareerStartOptions("GM","2000-01-01",null,"BEGINNER","Medium","UNEMPLOYED"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.startCareer(CareerStartOptions("GM",null,"ID","BEGINNER","Medium","UNEMPLOYED"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.startCareer(CareerStartOptions("GM","2999-01-01","ID","BEGINNER","Medium","UNEMPLOYED"))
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
        db.execSQL("INSERT INTO competition_seasons(id,competition_id,season_label,rule_snapshot_id) VALUES('season:test','comp:test','2026','rule:test')")
        val home=store.startCareer(CareerStartOptions(
            managerName="GM Test",birthDate="2000-01-01",countryId="ID",background="EXPERIENCED_MANAGER",difficulty="Medium",
            mode="CREATE_ORGANIZATION",organizationName="Test Org",organizationCountryId="PH",organizationLogoUri="content://test.provider/logo",competitionId="comp:test",slotId="slot:test",
            ownerName="Test Owner",ownerPersonality="AMBITIOUS",initialCapitalUsd=500000,boardTargetType="TOP_HALF",boardTargetValue="Top half",
            initialSalaryUsd=100000,initialContractSeasons=2,initialSigningBonusUsd=5000,
            initialPerformanceBonusUsd=10000,initialDismissalCompensationUsd=25000,
            firstTeamRosterTarget=6,academyRosterTarget=6,firstTeamStaffPlan="First Coach",academyStaffPlan="Academy Coach",
        ))
        assertEquals("Test Org",home.organizationName)
        assertEquals("Test Owner",home.ownerName)
        assertEquals("PH",db.rawQuery("SELECT country_id FROM organizations WHERE name='Test Org'",null).use { it.moveToFirst(); it.getString(0) })
        assertEquals("ID",db.rawQuery("SELECT country_id FROM manager_profiles WHERE id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getString(0) })
        assertEquals("Top half",home.target)
        store.updateBoardTarget(home.careerId,"PLAYOFFS","Reach playoffs","Owner raised expectations after a strong start",2)
        assertEquals("Reach playoffs",store.home()?.target)
        assertEquals("SUPERSEDED",db.rawQuery("SELECT status FROM organization_board_targets WHERE career_id=? AND target_value='Top half'",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getString(0) })
        assertEquals("ACTIVE",db.rawQuery("SELECT status FROM organization_board_targets WHERE career_id=? AND target_value='Reach playoffs'",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getString(0) })
        assertEquals(2,store.boardDirectives(home.careerId).size)
        assertEquals("SUPERSEDED",store.boardDirectives(home.careerId).last().status)
        assertEquals(1,db.rawQuery("SELECT id FROM career_events WHERE career_id=? AND event_type='BOARD_TARGET_CHANGED'",arrayOf(home.careerId.toString())).count)
        assertEquals("AMBITIOUS",db.rawQuery("SELECT personality_key FROM owner_profiles",null).use { it.moveToFirst(); it.getString(0) })
        assertEquals(500000L,db.rawQuery("SELECT initial_capital_usd FROM organization_startup_profiles",null).use { it.moveToFirst(); it.getLong(0) })
        assertEquals("content://test.provider/logo",db.rawQuery("SELECT logo_uri FROM organization_branding",null).use { it.moveToFirst(); it.getString(0) })
        assertEquals(1,db.rawQuery("SELECT id FROM manager_contracts WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count)
        assertEquals(25000L,db.rawQuery("SELECT dismissal_compensation_usd FROM manager_contract_terms WHERE signing_bonus_usd=5000",null).use { it.moveToFirst(); it.getLong(0) })
        assertEquals(1,db.rawQuery("SELECT id FROM career_organization_boards WHERE career_id=?",arrayOf(home.careerId.toString())).count)
        store.updateBoardTarget(home.careerId,"PLAYOFFS","Playoffs","Increase competitive expectations.")
        assertEquals("Playoffs",store.home()?.target)
        assertEquals(1,db.rawQuery("SELECT id FROM organization_board_targets WHERE career_id=? AND status='SUPERSEDED'",arrayOf(home.careerId.toString())).count)
        assertEquals(2,home.creationStep)
        assertEquals(2,db.rawQuery("SELECT id FROM teams WHERE organization_id=(SELECT current_organization_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count)
        assertEquals(1,db.rawQuery("SELECT career_id FROM organization_creation_steps WHERE career_id=?",arrayOf(home.careerId.toString())).count)
        db.rawQuery("SELECT first_team_roster_target,academy_roster_target FROM organization_creation_steps WHERE career_id=?",arrayOf(home.careerId.toString())).use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals(6,cursor.getInt(0)); assertEquals(6,cursor.getInt(1)) }
        assertEquals(0,db.rawQuery("SELECT id FROM roster_registrations WHERE team_id IN (SELECT id FROM teams WHERE organization_id=(SELECT current_organization_id FROM career_context WHERE career_id=?))",arrayOf(home.careerId.toString())).count)
        assertEquals(0,db.rawQuery("SELECT ts.staff_id FROM team_staff ts JOIN teams t ON t.id=ts.team_id WHERE t.organization_id=(SELECT current_organization_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count)
        assertEquals(1,db.rawQuery("SELECT career_id FROM organization_creation_steps WHERE career_id=? AND roster_staff_step_status='PENDING_STAGE_4'",arrayOf(home.careerId.toString())).count)
        assertEquals(1,db.rawQuery("SELECT id FROM career_slot_replacements WHERE career_id=? AND slot_id='slot:test'",arrayOf(home.careerId.toString())).count)
        val integrity=store.verifyIntegrity()
        assertTrue(integrity.toString(),integrity.isEmpty())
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
            store.startCareer(CareerStartOptions("GM","2000-01-01","ID","BEGINNER","Medium","CREATE_ORGANIZATION",
                organizationName="Org",competitionId="comp:a",slotId="slot:b",ownerName="Owner",
                initialCapitalUsd=500000,initialSalaryUsd=100000,
                firstTeamRosterTarget=6,academyRosterTarget=6,
                firstTeamStaffPlan="First Coach",academyStaffPlan="Academy Coach"))
        }
        store.close()
    }

    @Test fun resignationApplicationAndOfferAcceptanceUpdateEmploymentAtomically() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        val db=store.writableDatabase
        db.execSQL("INSERT INTO organizations(id,name,country_id,is_fictional) VALUES('org:test','Test Org','ID',1)")
        db.execSQL("INSERT INTO teams(id,organization_id,name,team_type,country_id,is_active) VALUES('team:test','org:test','Test Org','FIRST','ID',1)")
        db.execSQL("INSERT INTO organizations(id,name,country_id,is_fictional) VALUES('org:second','Second Org','ID',1)")
        db.execSQL("INSERT INTO teams(id,organization_id,name,team_type,country_id,is_active) VALUES('team:second','org:second','Second Org','FIRST','ID',1)")
        val home=store.startCareer(CareerStartOptions("GM Test","2000-01-01","ID","BEGINNER","Medium","UNEMPLOYED"))
        store.applyForJob(home.careerId,"org:test")
        store.applyForJob(home.careerId,"org:second")
        val application=db.rawQuery("SELECT id FROM job_applications WHERE organization_id='org:test'",null).use { it.moveToFirst(); it.getString(0) }
        val competingApplication=db.rawQuery("SELECT id FROM job_applications WHERE organization_id='org:second'",null).use { it.moveToFirst(); it.getString(0) }
        val offer=store.issueJobOffer(home.careerId,application,120000,System.currentTimeMillis()+86_400_000,2,10000,20000,50000)
        val competingOffer=store.issueJobOffer(home.careerId,competingApplication,90000,System.currentTimeMillis()+86_400_000,1,0,5000,10000)
        assertEquals(2,store.pendingJobOffers(home.careerId).size)
        store.acceptJobOffer(home.careerId,offer)
        assertEquals("DECLINED",db.rawQuery("SELECT status FROM job_offers WHERE id=?",arrayOf(competingOffer)).use { it.moveToFirst(); it.getString(0) })
        val updated=store.home()
        assertEquals("EMPLOYED",updated?.employmentStatus)
        assertEquals("Test Org",updated?.organizationName)
        assertEquals(1,db.rawQuery("SELECT id FROM manager_contracts WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).count)
        store.resign(home.careerId)
        assertEquals("RESIGNED",store.home()?.employmentStatus)
        store.applyForJob(home.careerId,"org:test")
        val secondApplication=db.rawQuery("SELECT id FROM job_applications WHERE status='PENDING' LIMIT 1",null).use { it.moveToFirst(); it.getString(0) }
        val secondOffer=store.issueJobOffer(home.careerId,secondApplication,130000,System.currentTimeMillis()+86_400_000,1,0,0,60000)
        store.acceptJobOffer(home.careerId,secondOffer)
        store.dismiss(home.careerId,"Board confidence review")
        assertEquals("DISMISSED",store.home()?.employmentStatus)
        assertEquals(2,db.rawQuery("SELECT id FROM manager_contracts WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?) AND ends_at IS NOT NULL",arrayOf(home.careerId.toString())).count)
        assertEquals(60000L,db.rawQuery("SELECT amount_usd FROM manager_contract_settlements WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getLong(0) })
        assertEquals(2,db.rawQuery("SELECT contract_seasons FROM manager_contract_terms WHERE signing_bonus_usd=10000",null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(20000L,db.rawQuery("SELECT performance_bonus_usd FROM manager_contract_terms WHERE signing_bonus_usd=10000",null).use { it.moveToFirst(); it.getLong(0) })
        store.close()
    }



    @Test fun expiredOffersReleaseApplicationsAndAllowReapplication() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CareerManagementStore(context)
        val db=store.writableDatabase
        db.execSQL("INSERT INTO organizations(id,name,country_id,is_fictional) VALUES('org:expiry','Expiry Org','ID',1)")
        db.execSQL("INSERT INTO teams(id,organization_id,name,team_type,country_id,is_active) VALUES('team:expiry','org:expiry','Expiry Org','FIRST','ID',1)")
        val home=store.startCareer(CareerStartOptions("GM Expiry","2000-01-01","ID","BEGINNER","Medium","UNEMPLOYED"))
        store.applyForJob(home.careerId,"org:expiry")
        val application=db.rawQuery("SELECT id FROM job_applications WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?)",arrayOf(home.careerId.toString())).use { it.moveToFirst(); it.getString(0) }
        val offer=store.issueJobOffer(home.careerId,application,50000,System.currentTimeMillis()+20)
        Thread.sleep(40)
        assertTrue(store.pendingJobOffers(home.careerId).isEmpty())
        assertEquals("EXPIRED",db.rawQuery("SELECT status FROM job_offers WHERE id=?",arrayOf(offer)).use { it.moveToFirst(); it.getString(0) })
        assertEquals("EXPIRED",db.rawQuery("SELECT status FROM job_applications WHERE id=?",arrayOf(application)).use { it.moveToFirst(); it.getString(0) })
        store.applyForJob(home.careerId,"org:expiry")
        assertEquals(1,db.rawQuery("SELECT id FROM job_applications WHERE manager_id=(SELECT manager_id FROM career_context WHERE career_id=?) AND status='PENDING'",arrayOf(home.careerId.toString())).count)
        store.close()
    }

    @Test fun legacyFoundationCareerMetadataIsPreservedButNotLoadedAsPlayableCareer() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val legacy=CareerStore(context)
        legacy.createCareer("Legacy GM","Legacy Org","Medium")
        legacy.close()
        val store=CareerManagementStore(context)
        assertNull(store.home())
        val playable=store.startCareer(CareerStartOptions("New GM","2000-01-01","ID","BEGINNER","Medium","UNEMPLOYED"))
        assertEquals("New GM",store.home()?.managerName)
        assertNotEquals(0L,playable.careerId)
        store.close()
    }


}
