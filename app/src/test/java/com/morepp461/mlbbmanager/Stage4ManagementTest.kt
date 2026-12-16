package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[29])
class Stage4ManagementTest {
    private fun createCareer(context:Context):CareerHome {
        val careers=CareerManagementStore(context)
        val db=careers.writableDatabase
        db.execSQL("INSERT INTO competitions(id,name,tier,is_active) VALUES('stage4-comp','Stage 4 League','PRO',1)")
        db.execSQL("INSERT INTO competition_rules(id,competition_id,rules_version,rules_json,content_hash,is_official) VALUES('stage4-rule','stage4-comp','1.0','{}','${"a".repeat(64)}',1)")
        db.execSQL("INSERT INTO official_competition_slots(id,competition_id,slot_key,slot_label,rules_version,source_hash) VALUES('stage4-slot','stage4-comp','slot-1','Stage 4 Slot','1.0','${"b".repeat(64)}')")
        db.execSQL("INSERT INTO competition_seasons(id,competition_id,season_label,rule_snapshot_id) VALUES('stage4-season','stage4-comp','2026','stage4-rule')")
        val home=careers.startCareer(CareerStartOptions(
            managerName="Stage Four GM",birthDate="2000-01-01",countryId="ID",background="ANALYST",difficulty="Medium",
            mode="CREATE_ORGANIZATION",organizationName="Stage Four Club",organizationCountryId="ID",
            competitionId="stage4-comp",slotId="stage4-slot",ownerName="Stage Four Owner",
            initialCapitalUsd=1_000_000,initialSalaryUsd=100_000,initialContractSeasons=2,
            firstTeamRosterTarget=6,academyRosterTarget=6,firstTeamStaffPlan="First Coach",academyStaffPlan="Academy Coach"
        ))
        careers.close()
        return home
    }

    private fun foreignPlayer(db:android.database.sqlite.SQLiteDatabase,id:String):String {
        val now=System.currentTimeMillis()
        val org="foreign-org-$id";val team="foreign-team-$id";val player="foreign-player-$id";val contract="foreign-contract-$id"
        db.insertOrThrow("organizations",null,ContentValues().apply{put("id",org);put("name","Foreign $id");put("is_fictional",1)})
        db.insertOrThrow("teams",null,ContentValues().apply{put("id",team);put("organization_id",org);put("name","Foreign Team $id");put("team_type","FIRST");put("is_active",1)})
        db.insertOrThrow("players",null,ContentValues().apply{put("id",player);put("display_name","Foreign Player $id");put("is_active",1);put("is_fictional",1)})
        db.insertOrThrow("player_development_profiles",null,ContentValues().apply{put("player_id",player);put("potential",80);put("updated_at",now)})
        db.insertOrThrow("player_attributes",null,ContentValues().apply{put("player_id",player);put("attribute_key","micro");put("value",70)})
        db.insertOrThrow("contracts",null,ContentValues().apply{put("id",contract);put("player_id",player);put("organization_id",org);put("starts_at",now);put("ends_at",now+3L*365*86400000);put("salary_usd",50_000)})
        db.insertOrThrow("player_contract_terms",null,ContentValues().apply{put("contract_id",contract);put("contract_seasons",3);put("status","ACTIVE");put("signed_at",now)})
        db.insertOrThrow("team_roster_memberships",null,ContentValues().apply{put("id","foreign-membership-$id");put("team_id",team);put("player_id",player);put("joined_at",now);put("membership_type","PERMANENT");put("source","TEST")})
        return player
    }

    @Test fun rosterStaffDevelopmentContractsTransfersAndLoansWorkAtomically() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val home=createCareer(context)
        val store=PlayerManagementStore(context)
        val db=store.writableDatabase
        val organization=db.rawQuery("SELECT current_organization_id FROM career_context WHERE career_id=?",arrayOf(home.careerId.toString())).use{it.moveToFirst();it.getString(0)}
        val teams=store.teams(home.careerId)
        val first=teams.first{it.type=="FIRST"}.id
        val academy=teams.first{it.type=="ACADEMY"}.id

        store.hireStaff(home.careerId,"First Coach","HEAD_COACH",first,25_000,2)
        store.hireStaff(home.careerId,"Academy Coach","HEAD_COACH",academy,15_000,2)
        assertEquals(2,db.rawQuery("SELECT COUNT(DISTINCT team_id) FROM team_staff ts JOIN teams t ON t.id=ts.team_id WHERE t.organization_id=?",arrayOf(organization)).use{it.moveToFirst();it.getInt(0)})
        val firstTeamName=teams.first{it.id==first}.name
        val academyTeamName=teams.first{it.id==academy}.name
        val academyStaff=store.staff(home.careerId).single{it.team==academyTeamName}
        store.reassignStaff(home.careerId,academyStaff.id,first)
        assertEquals(firstTeamName,store.staff(home.careerId).single{it.id==academyStaff.id}.team)
        store.releaseStaff(home.careerId,academyStaff.id)
        assertFalse(store.staff(home.careerId).any{it.id==academyStaff.id})
        val staffHistory=db.rawQuery("SELECT ends_at,terminated_at FROM staff_contract_terms WHERE staff_id=?",arrayOf(academyStaff.id)).use{it.moveToFirst();it.getLong(0) to it.getLong(1)}
        assertTrue("Original staff contract expiry must be retained",staffHistory.first>staffHistory.second)
        assertTrue("Staff termination timestamp must be recorded",staffHistory.second>0)

        val firstPlayer=store.createPlayer("First Team Player",LocalDate.now().minusYears(20).toString(),"ID","mid",85)
        store.signPlayer(home.careerId,first,firstPlayer,40_000,2)
        assertEquals(1,store.roster(first).size)
        assertTrue(store.warnings(first).missingRoles.isNotEmpty())

        val tooYoung=store.createPlayer("Too Young",LocalDate.now().minusYears(12).toString(),"ID","exp",70)
        assertThrows(IllegalArgumentException::class.java){store.signPlayer(home.careerId,academy,tooYoung,10_000,1)}
        val academyPlayer=store.createPlayer("Academy Player",LocalDate.now().minusYears(15).toString(),"ID","jungle",80)
        store.signPlayer(home.careerId,academy,academyPlayer,12_000,2)
        assertThrows(IllegalArgumentException::class.java){store.promote(home.careerId,academyPlayer,first)}
        val eligiblePlayer=store.createPlayer("Eligible Academy Player",LocalDate.now().minusYears(16).toString(),"ID","gold",80)
        store.signPlayer(home.careerId,academy,eligiblePlayer,12_000,2)
        store.promote(home.careerId,eligiblePlayer,first)
        assertTrue(store.roster(first).any{it.id==eligiblePlayer})

        val offerPlayer=store.createPlayer("Negotiated Player",LocalDate.now().minusYears(19).toString(),"ID","roam",82)
        val offer=store.offerPlayerContract(home.careerId,offerPlayer,33_000,3)
        assertEquals(offer,store.contractOffers(home.careerId).single().id)
        assertThrows(IllegalArgumentException::class.java){store.acceptPlayerContractOffer(home.careerId+9999,offer,first)}
        store.acceptPlayerContractOffer(home.careerId,offer,first)
        val rejectedPlayer=store.createPlayer("Rejected Offer Player",LocalDate.now().minusYears(19).toString(),"ID","mid",75)
        val rejectedOffer=store.offerPlayerContract(home.careerId,rejectedPlayer,20_000,2)
        assertThrows(IllegalArgumentException::class.java){store.rejectPlayerContractOffer(home.careerId+9999,rejectedOffer)}
        store.rejectPlayerContractOffer(home.careerId,rejectedOffer)
        assertEquals("REJECTED",db.rawQuery("SELECT status FROM player_contract_negotiations WHERE id=?",arrayOf(rejectedOffer)).use{it.moveToFirst();it.getString(0)})
        assertTrue(store.contractOffers(home.careerId).isEmpty())
        assertEquals("ACCEPTED",db.rawQuery("SELECT status FROM player_contract_negotiations WHERE id=?",arrayOf(offer)).use{it.moveToFirst();it.getString(0)})
        store.renewPlayerContract(home.careerId,offerPlayer,35_000,2)
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM contracts c JOIN player_contract_terms ct ON ct.contract_id=c.id AND ct.status='ACTIVE' WHERE c.player_id=?",arrayOf(offerPlayer)).use{it.moveToFirst();it.getInt(0)})

        store.scout(home.careerId,firstPlayer)
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM scouting_reports WHERE career_id=?",arrayOf(home.careerId.toString())).use{it.moveToFirst();it.getInt(0)})
        store.training(home.careerId,first,firstPlayer,"micro","NORMAL")
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM player_training_sessions WHERE player_id=?",arrayOf(firstPlayer)).use{it.moveToFirst();it.getInt(0)})
        store.release(home.careerId,first,firstPlayer)
        assertEquals(0,db.rawQuery("SELECT COUNT(*) FROM player_training_plans WHERE player_id=? AND is_active=1",arrayOf(firstPlayer)).use{it.moveToFirst();it.getInt(0)})
        store.scrim(home.careerId,first,"Test Opponent",5)
        val scrim=db.rawQuery("SELECT id FROM scrim_sessions WHERE career_id=?",arrayOf(home.careerId.toString())).use{it.moveToFirst();it.getString(0)}
        store.finishScrim(home.careerId,scrim,"WIN")
        assertEquals("COMPLETED",db.rawQuery("SELECT status FROM scrim_sessions WHERE id=?",arrayOf(scrim)).use{it.moveToFirst();it.getString(0)})

        val transferTarget=foreignPlayer(db,"transfer")
        store.transferPlayer(home.careerId,transferTarget,first,100_000,45_000,3)
        assertTrue(store.roster(first).any{it.id==transferTarget})
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM transfers WHERE player_id=?",arrayOf(transferTarget)).use{it.moveToFirst();it.getInt(0)})

        val loanTarget=foreignPlayer(db,"loan")
        store.loanPlayer(home.careerId,loanTarget,first,20_000,60,1)
        assertEquals(1,store.activeLoans(home.careerId).size)
        assertThrows(IllegalArgumentException::class.java){store.release(home.careerId,first,loanTarget)}
        assertThrows(IllegalArgumentException::class.java){store.transferPlayer(home.careerId,loanTarget,first,1_000,1_000,1)}
        store.returnLoan(home.careerId,db.rawQuery("SELECT id FROM loans WHERE player_id=?",arrayOf(loanTarget)).use{it.moveToFirst();it.getString(0)})
        assertTrue(store.activeLoans(home.careerId).isEmpty())
        val loanHistory=db.rawQuery("SELECT ends_at,returned_at FROM loans WHERE player_id=?",arrayOf(loanTarget)).use{it.moveToFirst();it.getLong(0) to it.getLong(1)}
        assertTrue("Original loan expiry must be retained",loanHistory.first>loanHistory.second)
        assertTrue("Return timestamp must be recorded",loanHistory.second>0)
        assertTrue(db.rawQuery("SELECT 1 FROM team_roster_memberships WHERE player_id=? AND membership_type='PERMANENT' AND left_at IS NULL",arrayOf(loanTarget)).use{it.moveToFirst()})
        store.loanPlayer(home.careerId,loanTarget,first,100,50,1)
        assertEquals(1,store.activeLoans(home.careerId).size)
        val secondLoan=db.rawQuery("SELECT id FROM loans WHERE player_id=? AND returned_at IS NULL",arrayOf(loanTarget)).use{it.moveToFirst();it.getString(0)}
        store.returnLoan(home.careerId,secondLoan)
        store.transferPlayer(home.careerId,loanTarget,first,1_000,1_000,1)
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM transfers WHERE player_id=?",arrayOf(loanTarget)).use{it.moveToFirst();it.getInt(0)})
        assertThrows(IllegalArgumentException::class.java){store.recover(home.careerId,"not-owned-team",firstPlayer)}
        val foreignScrimId=db.rawQuery("SELECT id FROM scrim_sessions WHERE career_id=? LIMIT 1",arrayOf(home.careerId.toString())).use{it.moveToFirst();it.getString(0)}
        assertThrows(IllegalArgumentException::class.java){store.finishScrim(home.careerId+9999,foreignScrimId)}
        assertTrue(store.verifyIntegrity().isEmpty())
        store.close()
    }


    @Test fun startingFiveAndSubstitutesAreSavedWithRoleEligibility() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val home=createCareer(context)
        val store=PlayerManagementStore(context)
        val db=store.writableDatabase
        val first=store.teams(home.careerId).first{it.type=="FIRST"}.id
        val roles=listOf("exp","jungle","mid","gold","roam")
        val players=roles.mapIndexed{index,role->
            val player=store.createPlayer("Lineup Player $index",LocalDate.now().minusYears(20).toString(),"ID",role,80)
            store.signPlayer(home.careerId,first,player,20_000,2)
            role to player
        }.toMap()
        val substitute=store.createPlayer("Flex Substitute",LocalDate.now().minusYears(19).toString(),"ID","mid",82)
        store.signPlayer(home.careerId,first,substitute,20_000,2)
        store.setSecondaryRole(home.careerId,first,substitute,"roam",15)
        store.saveLineup(home.careerId,first,players,mapOf("roam" to substitute))
        val lineup=store.lineup(first)
        assertEquals(6,lineup.size)
        assertEquals(5,lineup.count{it.type=="STARTER"})
        assertEquals(1,lineup.count{it.type=="SUBSTITUTE"})
        assertEquals(substitute,lineup.single{it.type=="SUBSTITUTE"}.playerId)
        assertThrows(IllegalArgumentException::class.java){
            store.saveLineup(home.careerId,first,players,mapOf("roam" to players.getValue("exp")))
        }
        store.release(home.careerId,first,players.getValue("exp"))
        assertFalse(store.lineup(first).any{it.playerId==players.getValue("exp")})
        assertTrue(store.verifyIntegrity().isEmpty())
        store.close()
    }

    @Test fun rosterCapacityAndOfferOwnershipAreEnforced() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val home=createCareer(context)
        val store=PlayerManagementStore(context)
        val first=store.teams(home.careerId).first{it.type=="FIRST"}.id
        repeat(10){i->
            val player=store.createPlayer("Capacity Player $i",LocalDate.now().minusYears(20).toString(),"ID","mid",70)
            store.signPlayer(home.careerId,first,player,1_000,1)
        }
        val extra=store.createPlayer("Eleventh Player",LocalDate.now().minusYears(20).toString(),"ID","mid",70)
        assertThrows(IllegalArgumentException::class.java){store.signPlayer(home.careerId,first,extra,1_000,1)}
        store.close()
    }

    @Test fun fictionalFreeAgentsAndStaffCanBeSignedOrHiredDuringCareer() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val home=createCareer(context)
        val store=PlayerManagementStore(context)
        val db=store.writableDatabase
        val first=store.teams(home.careerId).first{it.type=="FIRST"}.id

        val freeAgents=store.availablePlayers().filter{it.id.startsWith("fa26-")}
        assertEquals(40,freeAgents.size)
        val cambodianPlayer=freeAgents.single{it.id=="fa26-kh-01"}
        assertEquals("Sokha Vann",cambodianPlayer.name)
        store.signPlayer(home.careerId,first,cambodianPlayer.id,12_000,2)
        assertTrue(store.roster(first).any{it.id==cambodianPlayer.id})
        assertFalse(store.availablePlayers().any{it.id==cambodianPlayer.id})

        val candidates=store.availableStaff()
        assertEquals(24,candidates.size)
        val cambodianStaff=candidates.single{it.id=="fst26-kh-01"}
        assertEquals("KH",cambodianStaff.country)
        store.hireExistingStaff(home.careerId,cambodianStaff.id,first,8_000,2)
        assertTrue(store.staff(home.careerId).any{it.id==cambodianStaff.id&&it.team=="Stage Four Club"})
        assertFalse(store.availableStaff().any{it.id==cambodianStaff.id})
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM staff_contract_terms WHERE staff_id=? AND organization_id=(SELECT current_organization_id FROM career_context WHERE career_id=?) AND terminated_at IS NULL",arrayOf(cambodianStaff.id,home.careerId.toString())).use{it.moveToFirst();it.getInt(0)})
        assertTrue("Candidate hire preserves nationality",db.rawQuery("SELECT country_id FROM staff WHERE id=?",arrayOf(cambodianStaff.id)).use{it.moveToFirst();it.getString(0)=="KH"})
        assertTrue(store.warnings(first).missingRoles.isNotEmpty())
        assertTrue(store.verifyIntegrity().isEmpty())
        store.close()
    }



    @Test fun playerManagementTransactionsAutosaveRegisteredCareer() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val home=createCareer(context)
        val saveId="management-autosave-${home.careerId}"
        Stage7SystemsStore(context).use {
            it.registerSaveSlot(saveId,home.careerId,"Management Autosave","bundled","stage7-world-v1","baseline",LocalDate.now().toString(),1)
        }
        val store=PlayerManagementStore(context)
        val team=store.teams(home.careerId).first{it.type=="FIRST"}.id
        val player=store.createPlayer("Autosave Test Player",LocalDate.now().minusYears(20).toString(),"ID","mid",80)
        store.signPlayer(home.careerId,team,player,25_000,2)
        val snapshots=store.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?",arrayOf(saveId)
        ).use{it.moveToFirst();it.getInt(0)}
        assertTrue("Signing a player must trigger an immediate career snapshot",snapshots>0)
        val beforeOffer= snapshots
        store.offerPlayerContract(home.careerId,player,26_000,2)
        val afterOffer=store.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?",arrayOf(saveId)
        ).use{it.moveToFirst();it.getInt(0)}
        assertTrue("Offering a contract must autosave before returning",afterOffer>beforeOffer)
        store.scout(home.careerId,player)
        val afterScouting=store.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?",arrayOf(saveId)
        ).use{it.moveToFirst();it.getInt(0)}
        assertTrue("Scouting reports must autosave before returning",afterScouting>afterOffer)
        store.training(home.careerId,team,player,"micro","NORMAL")
        val afterTraining=store.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?",arrayOf(saveId)
        ).use{it.moveToFirst();it.getInt(0)}
        assertTrue("Training sessions must autosave after their transaction commits",afterTraining>afterScouting)
        store.close()
    }
}
