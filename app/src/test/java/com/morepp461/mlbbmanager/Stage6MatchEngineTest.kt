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
class Stage6MatchEngineTest {
    @Test fun stageSixSchemaSeedsPlayableHeroRolesAndTacticsProfilesIdempotently() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("mlbb_manager.db")
        val store=MatchEngineStore(context)
        val db=store.writableDatabase
        assertEquals(16, db.version)
        val heroCount=db.rawQuery("SELECT COUNT(*) FROM hero_role_profiles",null).use{it.moveToFirst();it.getInt(0)}
        assertEquals(20,heroCount)
        val roleCounts=mutableMapOf<String,Int>()
        db.rawQuery("SELECT role_key,COUNT(*) FROM hero_role_profiles GROUP BY role_key",null).use{c->
            while(c.moveToNext())roleCounts[c.getString(0)]=c.getInt(1)
        }
        listOf("exp","jungle","mid","gold","roam").forEach { assertEquals(4,roleCounts[it]) }
        val proficiencyColumns=db.rawQuery("PRAGMA table_info(player_hero_proficiency)",null).use{c->
            buildSet { while(c.moveToNext()) add(c.getString(1)) }
        }
        assertTrue("Stage 6 must migrate the existing proficiency table", "updated_at" in proficiencyColumns)
        val before=db.rawQuery("SELECT COUNT(*) FROM heroes",null).use{it.moveToFirst();it.getInt(0)}
        Stage6Schema.ensure(db)
        val after=db.rawQuery("SELECT COUNT(*) FROM heroes",null).use{it.moveToFirst();it.getInt(0)}
        assertEquals(before,after)
        val teamId=db.rawQuery("SELECT id FROM teams WHERE is_active=1 ORDER BY id LIMIT 1",null).use{
            assertTrue(it.moveToFirst());it.getString(0)
        }
        assertEquals("OBJECTIVE_CONTROL",store.teamPhilosophy(teamId))
        store.setTeamPhilosophy(teamId,"EARLY_AGGRESSION")
        assertEquals("EARLY_AGGRESSION",store.teamPhilosophy(teamId))
        val playerId=db.rawQuery("SELECT player_id FROM team_roster_memberships WHERE left_at IS NULL LIMIT 1",null).use {
            assertTrue(it.moveToFirst());it.getString(0)
        }
        val hero=store.heroOptions().first()
        store.setHeroProficiency(playerId,hero.id,88)
        assertEquals(88,store.heroProficiency(playerId,hero.id))
        val nullableWinner=db.rawQuery("PRAGMA table_info(match_series)",null).use{c->
            var nullable=false
            while(c.moveToNext())if(c.getString(1)=="winner_team_id")nullable=c.getInt(3)==0
            nullable
        }
        assertTrue("BO2 draw series must permit a null winner",nullableWinner)
        store.close()
    }

    @Test fun matchCenterListsFixturesCreatedByCompetitionHub() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val competitions=CompetitionManagementStore(context)
        val db=competitions.writableDatabase
        val careerId=db.insertOrThrow("careers",null,ContentValues().apply {
            put("manager_name","Stage Six QA");put("organization_name","Stage Six QA Career")
            put("difficulty","Medium");put("created_at",System.currentTimeMillis())
        })
        val slot=competitions.eligibleTeams("mpl-id-s18-2026",careerId).first()
        competitions.registerTeamForSeason("mpl-id-s18-2026",slot.id,careerId,slot.slotId)
        assertTrue(competitions.initializeSeason("mpl-id-s18-2026")>0)
        val matchStore=MatchEngineStore(context)
        val fixtures=matchStore.fixtures()
        assertTrue(fixtures.isNotEmpty())
        assertTrue(fixtures.any{it.status=="SCHEDULED" && it.bestOf in 1..9})
        val nationalEvent=competitions.createNationalEvent("Stage Six Invitational","INVITATIONAL","ROUND_ROBIN",3,1000,2000)
        competitions.registerNationalTeam(nationalEvent,"ID",1)
        competitions.registerNationalTeam(nationalEvent,"PH",2)
        assertEquals(1,competitions.generateNationalEventSchedule(nationalEvent))
        val nationalKnockout=competitions.createNationalEvent("Stage Six Knockout","REGIONAL","SINGLE_ELIMINATION",3,3000,5000)
        listOf("ID","PH","MY","SG").forEachIndexed { index,country->
            competitions.registerNationalTeam(nationalKnockout,country,index+1)
        }
        assertEquals(3,competitions.generateNationalEventSchedule(nationalKnockout))
        assertTrue(matchStore.nationalMatches().any{it.eventId==nationalEvent})
        assertTrue(matchStore.nationalBracketMatches().any{it.eventId==nationalKnockout && it.status=="READY"})
        matchStore.close()
        competitions.close()
    }
}
