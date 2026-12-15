package com.morepp461.mlbbmanager

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoundationSmokeTest {
    @Test
    fun launcherActivityStartsInLandscape() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    activity.requestedOrientation
                )
            }
        }
    }

    @Test
    fun localCareerMetadataSurvivesStoreRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase("mlbb_manager.db")

        val firstStore = CareerStore(context)
        val created = firstStore.createCareer("Test GM", "Test Organization", "Medium")
        firstStore.close()

        val secondStore = CareerStore(context)
        val loaded = secondStore.loadCareer()
        secondStore.close()

        assertNotNull(loaded)
        assertEquals(created.id, loaded?.id)
        assertEquals("Test GM", loaded?.managerName)
        assertEquals("Test Organization", loaded?.organizationName)
        assertEquals("Medium", loaded?.difficulty)
    }

    @Test
    fun rustJniLibraryLoadsAndReturnsDeterministicOutcome() {
        assertTrue("Rust native library must be packaged and loadable", NativeBridge.isAvailable)
        val first = NativeBridge.simulateMatch(72, 61, 20261215L)
        val second = NativeBridge.simulateMatch(72, 61, 20261215L)
        assertTrue(first == 0 || first == 1)
        assertEquals(first, second)
    }
}
