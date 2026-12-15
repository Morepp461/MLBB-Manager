package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class Stage7SystemsStoreTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext<Context>().also {
        it.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    private fun createCareer(context: Context): Pair<Long, String> {
        val db = GameDatabase(context).writableDatabase
        val careerId = db.insertOrThrow("careers", null, ContentValues().apply {
            put("manager_name", "Stage Seven QA")
            put("organization_name", "QA Career")
            put("difficulty", "Medium")
            put("created_at", System.currentTimeMillis())
        })
        val orgId = db.rawQuery("SELECT id FROM organizations ORDER BY id LIMIT 1", null).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        return careerId to orgId
    }

    @Test
    fun financeTransactionsAreRecordedAndSummarized() {
        val context = context()
        val (careerId, orgId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        store.postFinanceTransaction(careerId, orgId, "SPONSOR", "SPONSORSHIP", 250_000, "INCOME", "Sponsor payment")
        store.postFinanceTransaction(careerId, orgId, "OPERATING", "OPERATIONS", 50_000, "EXPENSE", "Operating costs")
        val summary = store.financeSummary(orgId)
        assertEquals(200_000L, summary.balanceUsd)
        assertEquals(250_000L, summary.incomeUsd)
        assertEquals(50_000L, summary.expenseUsd)
        store.close()
    }

    @Test
    fun seededWorldTickPersistsLedgerNewsAndHistory() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val result = store.advanceWorldTick(careerId, "2026-12-16", 734_991L)
        assertTrue(result.processedOrganizations > 0)
        val db = GameDatabase(context).readableDatabase
        assertEquals("COMPLETED", db.rawQuery("SELECT status FROM world_ticks WHERE id=?", arrayOf(result.tickId)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE entity_id=?", arrayOf(careerId.toString())).use {
            it.moveToFirst(); it.getInt(0)
        })
        assertTrue(db.rawQuery("SELECT COUNT(*) FROM finance_ledger WHERE career_id=?", arrayOf(careerId.toString())).use {
            it.moveToFirst(); it.getInt(0) > 0
        })
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun debtPaymentCannotOverpayPrincipal() {
        val context = context()
        val (_, orgId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val now = System.currentTimeMillis()
        val debtId = store.createDebt(careerId, orgId, "Test lender", 100_000, 500, 10_000, now, now + 86_400_000)
        assertEquals(60_000L, store.payDebt(careerId, debtId, 40_000))
        assertThrows(IllegalArgumentException::class.java) { store.payDebt(careerId, debtId, 70_000) }
        store.close()
    }
}
