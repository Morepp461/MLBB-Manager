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
class Stage5CompetitionTest {
    @Test fun stageFiveSchemaSchedulesFixturesRecordsResultsAndBuildsStandings() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val db=store.writableDatabase
        assertEquals(16, db.version)
        assertTrue(store.seasons().any{it.seasonId=="mpl-id-s18-2026" && it.verified})
        val careerId=db.insertOrThrow("careers",null,ContentValues().apply {
            put("manager_name","Slot QA");put("organization_name","Slot QA Career")
            put("difficulty","Medium");put("created_at",System.currentTimeMillis())
        })
        val slots=store.eligibleTeams("mpl-id-s18-2026",careerId)
        assertEquals(9,slots.size)
        store.registerTeamForSeason("mpl-id-s18-2026",slots.first().id,careerId,slots.first().slotId)
        val created=store.initializeSeason("mpl-id-s18-2026")
        assertEquals(72,created)
        val fixtures=store.fixtures("mpl-id-s18-2026")
        assertEquals(72,fixtures.size)
        assertEquals("SCHEDULED",fixtures.first().status)
        assertThrows(IllegalArgumentException::class.java) {
            store.recordResult(fixtures.first().id,1,0)
        }
        store.recordResult(fixtures.first().id,2,0)
        val table=store.standings("mpl-id-s18-2026")
        assertEquals(9,table.size)
        assertEquals(2,table.sumOf{it.played})
        assertEquals(2,table.sumOf{it.wins+it.losses+it.draws})
        assertEquals("COMPLETED",store.fixtures("mpl-id-s18-2026").first().status)
        assertTrue(store.calendar().any{it.eventType=="MATCH"})
        val transferId=store.setTransferWindow("mpl-id-s18-2026",System.currentTimeMillis()+1000,System.currentTimeMillis()+86400000,"""{"allowed_types":["PERMANENT","LOAN"],"source":"official-rules-snapshot"}""")
        assertEquals("cal:$transferId",store.transferWindows("mpl-id-s18-2026").single().id)
        assertTrue(store.calendar().any{it.eventType=="TRANSFER_WINDOW"})
        store.close()
    }

    @Test fun unverifiedCompetitionFormatsFailClosedAndNationalEligibilityUsesCitizenship() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        assertThrows(IllegalArgumentException::class.java) {
            store.initializeSeason("mct-sea-2026")
        }
        val eligible=store.eligibleNationalPlayers("ID")
        assertTrue("Seeded Indonesian nationality pool should be discoverable",eligible.isNotEmpty())
        val staffId=store.readableDatabase.rawQuery("SELECT id FROM staff ORDER BY id LIMIT 1",null).use{assertTrue(it.moveToFirst());it.getString(0)}
        store.assignNationalStaff("ID",staffId,"HEAD_COACH")
        assertTrue(store.nationalTeamStaff("ID").any{it.id==staffId && it.role=="HEAD_COACH"})
        assertFalse(store.availableNationalStaff("PH").any{it.id==staffId})
        val db=store.writableDatabase
        val careerId=db.insertOrThrow("careers",null,ContentValues().apply {
            put("manager_name","Stage Five QA");put("organization_name","QA Career")
            put("difficulty","Medium");put("created_at",System.currentTimeMillis())
        })
        val player=eligible.first()
        val callup=store.callUp(careerId,"ID",player.id)
        assertEquals(1,store.nationalCallups(careerId,"ID").count{it.id==callup})
        store.decideCallup(careerId,callup,true)
        assertEquals("ACCEPTED",store.nationalCallups(careerId,"ID").first{it.id==callup}.status)
        val event=store.createNationalEvent("National Team Invitational","INVITATIONAL","ROUND_ROBIN",3,1000,2000)
        store.registerNationalTeam(event,"ID",1)
        store.registerNationalTeam(event,"PH",2)
        assertEquals(1,store.generateNationalEventSchedule(event))
        val knockout=store.createNationalEvent("National Knockout","REGIONAL","SINGLE_ELIMINATION",3,3000,5000)
        listOf("ID","PH","MY","SG").forEachIndexed { index,id -> store.registerNationalTeam(knockout,id,index+1) }
        assertEquals(3,store.generateNationalEventSchedule(knockout))
        val semis=store.nationalEventBracket(knockout).filter{it.status=="READY"}
        assertEquals(2,semis.size)
        semis.forEach { store.recordNationalBracketResult(it.id,2,0) }
        val final=store.nationalEventBracket(knockout).single{it.round=="Grand Final"}
        assertEquals("READY",final.status)
        store.recordNationalBracketResult(final.id,2,1)
        val offer=store.offerNationalTeamJob(careerId,"ID",120000,2,System.currentTimeMillis()+86400000)
        store.acceptNationalTeamJob(careerId,offer)
        assertEquals(1,db.rawQuery("SELECT COUNT(*) FROM national_team_appointments WHERE career_id=? AND status='ACTIVE'",arrayOf(careerId.toString())).use{it.count})
        store.close()
    }

    @Test fun stageFiveBracketBuildsSixTeamHybridAndAdvancesWinners() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        store.initializeSeason("mpl-id-s18-2026")
        val all=store.fixtures("mpl-id-s18-2026")
        all.forEach { fixture -> store.recordResult(fixture.id,2,0) }
        assertEquals(9,store.standings("mpl-id-s18-2026").size)
        assertTrue(store.standings("mpl-id-s18-2026").all{it.played>0})
        assertEquals(10,store.buildPlayoffBracket("mpl-id-s18-2026"))
        val first=store.bracket("mpl-id-s18-2026").first{it.status=="READY"}
        store.recordBracketResult(first.id,3,1)
        assertTrue(store.bracket("mpl-id-s18-2026").any{it.status=="READY" && it.round.contains("Upper Semifinal")})
        assertTrue(store.calendar().any{it.title.contains("Upper Quarterfinal") || it.title.contains("Upper Semifinal")})
        var iterations=0
        while(true) {
            val ready=store.bracket("mpl-id-s18-2026").firstOrNull{it.status=="READY"} ?: break
            check(++iterations<20){"Bracket progression did not terminate."}
            val needed=ready.bestOf/2+1
            if(ready.round=="Grand Final") store.recordBracketResult(ready.id,0,needed)
            else store.recordBracketResult(ready.id,needed,0)
        }
        assertEquals("COMPLETED",store.bracket("mpl-id-s18-2026").first{it.round=="Grand Final Reset"}.status)
        assertTrue(store.calendar().any{it.title.contains("Grand Final Reset") && it.status=="COMPLETED"})
        store.close()
    }
    @Test fun mdlSwissRunsFiveRoundsAndProducesEightTeamSingleEliminationBracket() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val season="mdl-id-s13-2026"
        assertEquals(8,store.initializeSeason(season))
        for(round in 1..5) {
            val fixtures=store.fixtures(season).filter{it.roundLabel.startsWith("Swiss Round $round")}
            assertTrue("Swiss round $round should have fixtures",fixtures.isNotEmpty())
            fixtures.forEach { store.recordResult(it.id,3,0) }
            if(round<5) assertTrue(store.generateNextSwissRound(season)>0)
        }
        assertEquals(7,store.buildPlayoffBracket(season))
        assertEquals(7,store.bracket(season).size)
        store.close()
    }

    @Test fun communityCompetitionsScheduleDevelopmentMatchesWithoutRegionalSlots() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val start=java.time.LocalDate.of(2027,1,1).atStartOfDay(java.time.ZoneId.of("Asia/Jakarta")).toInstant().toEpochMilli()
        val end=start+6*86400000L
        val season=store.createCommunityCompetition("Malang Community League","ID",start,end,1,3,"COMMUNITY")
        val teams=store.eligibleCommunityTeams(season)
        assertTrue(teams.size>=2)
        val selected=teams.distinctBy{it.organization}.take(2)
        assertNotEquals(selected[0].organization,selected[1].organization)
        selected.forEach{store.registerCommunityTeam(season,it.id)}
        assertEquals(1,store.initializeSeason(season))
        val fixture=store.fixtures(season).single()
        store.recordResult(fixture.id,2,0)
        assertEquals(2,store.standings(season).size)
        assertEquals(0,store.readableDatabase.rawQuery("SELECT COUNT(*) FROM official_competition_slots WHERE competition_id=(SELECT competition_id FROM competition_seasons WHERE id=?)",arrayOf(season)).use{it.moveToFirst();it.getInt(0)})
        assertEquals(0,store.readableDatabase.rawQuery("SELECT is_official FROM competition_rules WHERE competition_id=(SELECT competition_id FROM competition_seasons WHERE id=?)",arrayOf(season)).use{it.moveToFirst();it.getInt(0)})
        assertThrows(IllegalArgumentException::class.java) {
            store.setTransferWindow(season,100,200)
        }
        store.close()
    }

    @Test fun nationalGroupKnockoutAdvancesGroupQualifiersAndCreatesCalendarBracket() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val event=store.createNationalEvent("National Group Cup","CONTINENTAL","GROUPS_KNOCKOUT",3,10000,90000000)
        listOf("ID","PH","MY","SG","KH","TH").forEachIndexed{index,country->store.registerNationalTeam(event,country,index+1)}
        assertEquals(6,store.generateNationalEventSchedule(event))
        val matches=store.nationalEventMatches(event)
        assertEquals(6,matches.size)
        matches.forEach{store.recordNationalEventResult(it.id,2,0)}
        assertEquals(6,store.nationalEventStandings(event).size)
        assertEquals(3,store.buildNationalEventPlayoffs(event))
        val bracket=store.nationalEventBracket(event)
        assertEquals(3,bracket.size)
        assertEquals(2,bracket.count{it.status=="READY"})
        assertTrue(store.calendar().any{it.title.contains("National Group Cup")})
        store.close()
    }

    @Test fun nationalDoubleEliminationAdvancesUpperAndLowerBracketCorrectly() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val event=store.createNationalEvent("National Double Elimination","GLOBAL","DOUBLE_ELIMINATION",3,10000,90000000)
        listOf("ID","PH","MY","SG").forEachIndexed{index,country->store.registerNationalTeam(event,country,index+1)}
        assertEquals(6,store.generateNationalEventSchedule(event))
        val firstRound=store.nationalEventBracket(event).filter{it.round=="Upper Round 1"}
        assertEquals(2,firstRound.size)
        firstRound.forEach{store.recordNationalBracketResult(it.id,2,0)}
        val lower=store.nationalEventBracket(event).first{it.round=="Lower Round 1" && it.status=="READY"}
        store.recordNationalBracketResult(lower.id,2,1)
        val upperFinal=store.nationalEventBracket(event).first{it.round=="Upper Final" && it.status=="READY"}
        store.recordNationalBracketResult(upperFinal.id,2,0)
        val lowerFinal=store.nationalEventBracket(event).first{it.round=="Lower Final" && it.status=="READY"}
        store.recordNationalBracketResult(lowerFinal.id,2,0)
        val grandFinal=store.nationalEventBracket(event).first{it.round=="Grand Final"}
        assertEquals("READY",grandFinal.status)
        store.recordNationalBracketResult(grandFinal.id,0,3)
        val reset=store.nationalEventBracket(event).first{it.round=="Grand Final Reset"}
        assertEquals("READY",reset.status)
        assertTrue(store.calendar().any{it.title.contains("Grand Final Reset") && it.status=="SCHEDULED"})
        store.recordNationalBracketResult(reset.id,3,2)
        assertEquals("COMPLETED",store.nationalEventBracket(event).first{it.round=="Grand Final Reset"}.status)
        store.close()
    }

    @Test fun dualRegistrationRequiresBothCompetitionRulesToAllowIt() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val start=System.currentTimeMillis()
        val idSeason=store.seasons().first{it.competitionId=="mpl-id"}.seasonId
        val phSeason=store.seasons().first{it.competitionId=="mpl-ph"}.seasonId
        store.setRegistrationWindow(idSeason,start,start+1000,start+2000,"""{"allow_dual_registration":true}""")
        store.setRegistrationWindow(phSeason,start,start+1000,start+2000,"""{"allow_dual_registration":true}""")
        assertTrue(store.isDualRegistrationAllowed(idSeason,phSeason))
        store.setRegistrationWindow(phSeason,start,start+1000,start+2000,"""{"allow_dual_registration":false}""")
        assertFalse(store.isDualRegistrationAllowed(idSeason,phSeason))
        store.close()
    }


    @Test fun verifiedMplSingaporeGroupFormatSchedulesBothGroupsAndBuildsPlayoffs() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val store=CompetitionManagementStore(context)
        val season=store.seasons().first{it.competitionId=="mpl-sg"}.seasonId
        assertEquals(40,store.initializeSeason(season))
        val table=store.standings(season)
        assertEquals(10,table.size)
        assertEquals(5,table.count{it.groupKey=="A"})
        assertEquals(5,table.count{it.groupKey=="B"})
        store.fixtures(season).forEach{store.recordResult(it.id,2,0)}
        assertEquals(10,store.buildPlayoffBracket(season))
        assertEquals(10,store.bracket(season).size)
        store.close()
    }


}
