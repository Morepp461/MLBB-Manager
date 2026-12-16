package com.morepp461.mlbbmanager

import android.content.pm.ActivityInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Stage8OfflineSmokeTest {
    @Test
    fun launchesLandscapeWithNativeSimulationCoreAvailable() {
        assertTrue("Rust simulation library must load on the installed ABI", NativeBridge.isAvailable)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    "The game is landscape-only",
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    activity.requestedOrientation
                )
            }
        }
    }
}
