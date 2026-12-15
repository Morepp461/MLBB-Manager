package com.morepp461.mlbbmanager

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Stage6NativeBridgeInstrumentedTest {
    @Test
    fun rustSeriesBridgeRunsDeterministicallyWithFiveRoleLineups() {
        assertTrue("Stage 6 Rust library must load on the target ABI", NativeBridge.isAvailable)

        val playerData = IntArray(35) { index ->
            when (index % 7) {
                0 -> index / 7 // EXP, Jungle, Mid, Gold, Roam
                5 -> 10 // fatigue
                else -> 70
            }
        }
        val heroSpecs = buildList {
            for (role in 0..4) repeat(4) {
                addAll(listOf(role, 70, 65, 75, 70, 70, 75))
            }
        }.toIntArray()
        val heroSkills = IntArray(5 * 20) { 70 }
        val meta = intArrayOf(5, 70, 70, 70, 70, 70)

        fun simulate() = NativeBridge.simulateSeries(
            "Home Esports", "Away Esports",
            playerData, playerData.copyOf(),
            heroSkills, heroSkills.copyOf(), heroSpecs,
            meta, meta.copyOf(), 20261216L, 3, 4
        )

        val first = JSONObject(simulate())
        val replay = JSONObject(simulate())
        assertFalse("Native bridge must return a result, not an error", first.has("error"))
        assertEquals(first.toString(), replay.toString())
        assertTrue(first.getJSONArray("games").length() in 2..3)
        assertTrue(first.getInt("homeWins") == 2 || first.getInt("awayWins") == 2)
        assertEquals("stage6-engine-1", first.getString("engineVersion"))
    }
}
