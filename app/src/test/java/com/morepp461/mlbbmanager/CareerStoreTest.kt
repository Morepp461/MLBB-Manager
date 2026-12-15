package com.morepp461.mlbbmanager

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CareerStoreTest {
    @Test
    fun careerMetadataPersistsAcrossStoreRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("mlbb_manager.db")

        val firstStore = CareerStore(context)
        val created = firstStore.createCareer("Test GM", "Test Organization", "Medium")
        firstStore.close()

        val secondStore = CareerStore(context)
        val loaded = secondStore.loadCareer()
        secondStore.close()

        assertEquals(created.id, loaded?.id)
        assertEquals("Test GM", loaded?.managerName)
        assertEquals("Test Organization", loaded?.organizationName)
        assertEquals("Medium", loaded?.difficulty)
    }

    @Test
    fun invalidCareerInputIsRejectedWithoutWritingData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("mlbb_manager.db")
        val store = CareerStore(context)

        assertThrows(IllegalArgumentException::class.java) {
            store.createCareer(" ", "Test Organization", "Medium")
        }
        assertNull(store.loadCareer())
        store.close()
    }
}
