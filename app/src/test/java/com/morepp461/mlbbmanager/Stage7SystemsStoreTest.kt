package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.json.JSONObject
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
        val summary = store.financeSummary(careerId, orgId)
        assertEquals(200_000L, summary.balanceUsd)
        assertEquals(250_000L, summary.incomeUsd)
        assertEquals(50_000L, summary.expenseUsd)
        store.close()
    }

    @Test
    fun financialLedgerDebtAndStatusAreIsolatedPerCareer() {
        val context = context()
        val (careerA, organizationId) = createCareer(context)
        val (careerB, sameOrganizationId) = createCareer(context)
        assertEquals(organizationId, sameOrganizationId)
        val store = Stage7SystemsStore(context)
        store.postFinanceTransaction(careerA, organizationId, "SPONSOR", "SPONSORSHIP", 25_000, "INCOME", "Career A sponsor")
        val start = 1_800_000_000_000L
        store.createDebt(careerA, organizationId, "Career A lender", 10_000, 0, 500, start, start + 365L * 86_400_000L)
        val a = store.financeSummary(careerA, organizationId)
        val b = store.financeSummary(careerB, organizationId)
        assertTrue(a.incomeUsd > b.incomeUsd)
        assertEquals(10_000L, a.debtUsd)
        assertEquals(0L, b.debtUsd)
        store.close()
    }

    @Test
    fun retirementCreatesStaffPathAndReleasesPlayer() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val playerId = db.rawQuery("SELECT id FROM players WHERE is_active=1 ORDER BY id LIMIT 1", null).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        val store = Stage7SystemsStore(context)
        store.retirePlayer(careerId, playerId, 28, "Retired after final season", "STAFF")
        assertEquals(0, db.rawQuery("SELECT is_active FROM players WHERE id=?", arrayOf(playerId)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM staff WHERE id=?", arrayOf("retired-staff:$careerId:$playerId")).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM player_retirements WHERE career_id=? AND player_id=?", arrayOf(careerId.toString(), playerId)).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='PLAYER_RETIRED'", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) } > 0)
        store.close()
    }

    @Test
    fun rosterRetirementUsesCareerDateAndRejectsForeignTeamMembership() {
        val context = context()
        val (careerId, organizationId) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val now = System.currentTimeMillis()
        val managerId = "retirement-manager:$careerId"
        db.insertOrThrow("manager_profiles", null, ContentValues().apply {
            put("id", managerId); put("display_name", "Retirement QA Manager"); put("country_id", "ID")
            put("background_key", "BALANCED"); put("difficulty", "Medium")
        })
        db.insertOrThrow("career_context", null, ContentValues().apply {
            put("career_id", careerId); put("manager_id", managerId); put("career_mode", "TAKE_JOB")
            put("current_organization_id", organizationId); put("employment_status", "EMPLOYED")
            put("background_key", "BALANCED"); put("background_effects_json", "{}")
            put("board_confidence", 50); put("creation_step", 2); put("created_at", now)
        })
        db.insertOrThrow("save_slots", null, ContentValues().apply {
            put("save_id", "career-$careerId"); put("career_id", careerId); put("display_name", "Retirement QA")
            put("database_package_version", "bundled"); put("engine_version", "stage7-test")
            put("ruleset_snapshot_version", "baseline"); put("current_date", java.time.LocalDate.now().toString())
            put("season_number", 1); put("last_saved_at", now); put("archive_status", "ACTIVE")
        })
        val teamId = db.rawQuery(
            "SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1",
            arrayOf(organizationId)
        ).use { assertTrue(it.moveToFirst()); it.getString(0) }
        val playerStore = PlayerManagementStore(context)
        val playerId = playerStore.createPlayer("Retirement QA Player", "2000-01-01", "ID", "mid")
        playerStore.signPlayer(careerId, teamId, playerId, 1_000L, 2)
        val gameDate = java.time.LocalDate.parse(Stage7SystemsStore(context).use { it.currentGameDate(careerId) })
        val expectedAge = java.time.Period.between(java.time.LocalDate.parse("2000-01-01"), gameDate).years
        playerStore.retirePlayer(careerId, teamId, playerId, "End of competitive career", "MEDIA")
        val retired = db.rawQuery(
            "SELECT age_at_retirement,post_retirement_path FROM player_retirements WHERE career_id=? AND player_id=?",
            arrayOf(careerId.toString(), playerId)
        ).use {
            assertTrue(it.moveToFirst())
            it.getInt(0) to it.getString(1)
        }
        assertEquals(expectedAge, retired.first)
        assertEquals("MEDIA", retired.second)
        assertEquals(1, db.rawQuery(
            "SELECT COUNT(*) FROM retired_media_profiles WHERE career_id=? AND player_id=?",
            arrayOf(careerId.toString(), playerId)
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(0, db.rawQuery(
            "SELECT is_active FROM players WHERE id=?", arrayOf(playerId)
        ).use { it.moveToFirst(); it.getInt(0) })
        val foreignTeam = db.rawQuery(
            "SELECT id FROM teams WHERE organization_id<>? AND is_active=1 LIMIT 1",
            arrayOf(organizationId)
        ).use { assertTrue(it.moveToFirst()); it.getString(0) }
        assertThrows(IllegalArgumentException::class.java) {
            playerStore.retirePlayer(careerId, foreignTeam, playerId, "Invalid cross-team retirement", "RETIRED")
        }
        playerStore.close()
    }

    @Test
    fun youthIntakeCreatesRealNationalityMatchedPlayersAndIsSeasonIdempotent() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val result = store.generateRegeneratedPlayers(careerId, 10, 123456L)
        assertEquals(10, result.total)
        assertEquals(9, result.local)
        assertEquals(1, result.professionalCountry)
        assertEquals(0, result.noProfessionalLeague)
        val db = GameDatabase(context).readableDatabase
        assertEquals(10, db.rawQuery("SELECT COUNT(*) FROM players WHERE id LIKE 'regen:$careerId:%' AND is_fictional=1 AND is_active=1", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(10, db.rawQuery("SELECT COUNT(*) FROM player_citizenships c JOIN players p ON p.id=c.player_id WHERE p.id LIKE 'regen:$careerId:%' AND c.is_primary=1 AND c.country_id=p.nationality_country_id", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM regen_generation_log WHERE career_id=? AND season_number=?", arrayOf(careerId.toString(), result.seasonNumber.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertThrows(IllegalArgumentException::class.java) { store.generateRegeneratedPlayers(careerId, 10, 123456L) }
        store.close()
    }

    @Test
    fun youthIntakeUsesExactNinetySevenThreeOriginDistributionAtHundredPlayers() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val result = store.generateRegeneratedPlayers(careerId, 100, 987654321L)
        assertEquals(100, result.total)
        assertEquals(90, result.local)
        assertEquals(7, result.professionalCountry)
        assertEquals(3, result.noProfessionalLeague)
        val db = GameDatabase(context).readableDatabase
        assertEquals(100, db.rawQuery(
            "SELECT COUNT(*) FROM players WHERE id LIKE 'regen:$careerId:%' AND is_fictional=1 AND is_active=1",
            null
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(90, db.rawQuery(
            "SELECT local_count FROM regen_generation_log WHERE career_id=?",
            arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(7, db.rawQuery(
            "SELECT pro_country_count FROM regen_generation_log WHERE career_id=?",
            arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(3, db.rawQuery(
            "SELECT no_pro_country_count FROM regen_generation_log WHERE career_id=?",
            arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) })
        store.close()
    }

    @Test
    fun seededWorldTickPersistsLedgerNewsAndHistory() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val result = store.advanceWorldTick(careerId, "2026-12-16", 734_991L)
        assertTrue(result.processedOrganizations > 0)
        val simulatedAt = java.time.LocalDate.parse("2026-12-16")
            .atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val db = GameDatabase(context).readableDatabase
        assertEquals(simulatedAt, db.rawQuery(
            "SELECT MIN(occurred_at) FROM finance_ledger WHERE career_id=? AND category='OPERATING'",
            arrayOf(careerId.toString())
        ).use { assertTrue(it.moveToFirst()); it.getLong(0) })
        assertEquals(simulatedAt, db.rawQuery(
            "SELECT occurred_at FROM world_history_events WHERE career_id=? AND event_type='WORLD_TICK' ORDER BY created_at DESC LIMIT 1",
            arrayOf(careerId.toString())
        ).use { assertTrue(it.moveToFirst()); it.getLong(0) })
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
    fun aiWorldTickMaintainsSeparateFirstTeamAndAcademyStaff() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val target = Triple("000qa-ai-org", "000qa-ai-first", "000qa-ai-academy")
        db.insertOrThrow("organizations", null, ContentValues().apply {
            put("id", target.first); put("name", "QA AI Organization"); put("is_fictional", 1)
        })
        db.insertOrThrow("teams", null, ContentValues().apply {
            put("id", target.second); put("organization_id", target.first); put("name", "QA AI First"); put("team_type", "FIRST"); put("is_active", 1)
        })
        db.insertOrThrow("teams", null, ContentValues().apply {
            put("id", target.third); put("organization_id", target.first); put("name", "QA AI Academy"); put("team_type", "ACADEMY"); put("is_active", 1)
        })
        val now = java.time.LocalDate.parse("2026-12-16").atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", target.first); put("cash_balance_usd", 10_000_000)
            put("insolvency_days", 0); put("status", "ACTIVE"); put("last_review_at", now); put("updated_at", now)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        db.insertWithOnConflict("organization_ai_profiles", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", target.first); put("academy_investment", 90)
            put("coach_stability", 80); put("board_patience", 50); put("transfer_aggressiveness", 10)
            put("updated_at", now)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        listOf("000qa-ai-head-coach-a", "000qa-ai-head-coach-b").forEachIndexed { index, id ->
            db.insertOrThrow("staff", null, ContentValues().apply {
                put("id", id); put("display_name", "QA AI Coach $index"); put("specialization", "HEAD_COACH"); put("is_fictional", 1)
            })
        }
        val store = Stage7SystemsStore(context)
        store.advanceWorldTick(careerId, "2026-12-16", 556677L)
        val academyHire = db.rawQuery(
            "SELECT payload_json FROM world_history_events WHERE career_id=? AND event_type='AI_STAFF_HIRED'",
            arrayOf(careerId.toString())
        ).use { cur ->
            var found = false
            while (cur.moveToNext()) if (JSONObject(cur.getString(0)).optString("teamType") == "ACADEMY") found = true
            found
        }
        assertTrue(academyHire)
        assertTrue(db.rawQuery(
            "SELECT COUNT(*) FROM team_staff WHERE team_id=? AND role='HEAD_COACH' AND ends_at IS NULL",
            arrayOf(target.third)
        ).use { it.moveToFirst(); it.getInt(0) } > 0)
        store.close()
    }

    @Test
    fun worldTickIsIdempotentForTheSameCareerDateEvenWithDifferentSeed() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val first = store.advanceWorldTick(careerId, "2026-12-16", 734_991L)
        val db = GameDatabase(context).readableDatabase
        val ledgerAfterFirst = db.rawQuery("SELECT COUNT(*) FROM finance_ledger WHERE career_id=?", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) }
        val second = store.advanceWorldTick(careerId, "2026-12-16", 123L)
        val ledgerAfterSecond = db.rawQuery("SELECT COUNT(*) FROM finance_ledger WHERE career_id=?", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(first.tickId, second.tickId)
        assertEquals(first.seed, second.seed)
        assertEquals(ledgerAfterFirst, ledgerAfterSecond)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM world_ticks WHERE career_id=? AND tick_date='2026-12-16'", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        store.close()
    }

    @Test
    fun debtInterestAndSponsorTargetsSettleIntoTheLedger() {
        val context = context()
        val (careerId, orgId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val start = 1_800_000_000_000L
        val debtId = store.createDebt(careerId, orgId, "Bank", 100_000, 500, 5_000, start, start + 800L * 86_400_000L)
        assertEquals(5_000L, store.accrueDebtInterest(careerId, debtId, start + 365L * 86_400_000L))
        assertEquals(99_000L, store.payDebt(careerId, debtId, 6_000, start + 366L * 86_400_000L))
        val dealId = store.addSponsorDeal(careerId, orgId, "Sponsor QA", 120_000, 10_000, "TOP_FOUR", 4, start, start + 365L * 86_400_000L, 2_000)
        assertEquals(8_000L, store.settleSponsorPeriod(careerId, dealId, start, start + 30L * 86_400_000L, false))
        val summary = store.financeSummary(careerId, orgId)
        assertTrue(summary.expenseUsd >= 7_000L)
        assertTrue(summary.incomeUsd >= 20_000L)
        store.close()
    }

    @Test
    fun debtRestructuringPersistsRevisedPaymentScheduleAndNews() {
        val context = context()
        val (careerId, organizationId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val start = 1_800_000_000_000L
        val debtId = store.createDebt(
            careerId, organizationId, "Restructuring Bank", 250_000L, 750, 8_000L,
            start, start + 365L * 86_400_000L
        )
        val revisedMaturity = start + 730L * 86_400_000L
        store.restructureDebt(careerId, debtId, 4_000L, revisedMaturity, start + 30L * 86_400_000L)
        val db = GameDatabase(context).readableDatabase
        val terms = db.rawQuery(
            "SELECT payment_usd,maturity_at,status FROM organization_debts WHERE career_id=? AND id=?",
            arrayOf(careerId.toString(), debtId)
        ).use {
            assertTrue(it.moveToFirst())
            Triple(it.getLong(0), it.getLong(1), it.getString(2))
        }
        assertEquals(4_000L, terms.first)
        assertEquals(revisedMaturity, terms.second)
        assertEquals("RESTRUCTURED", terms.third)
        assertEquals(1, db.rawQuery(
            "SELECT COUNT(*) FROM world_news WHERE career_id=? AND source_event_id=? AND headline='Debt restructuring approved'",
            arrayOf(careerId.toString(), debtId)
        ).use { it.moveToFirst(); it.getInt(0) })
        assertThrows(IllegalArgumentException::class.java) {
            store.restructureDebt(careerId, debtId, 0L, revisedMaturity, start + 30L * 86_400_000L)
        }
        store.close()
    }

    @Test
    fun completedSponsorDealCanRenewItsExistingTerms() {
        val context = context()
        val (careerId, orgId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val start = 1_700_000_000_000L
        val end = start + 30L * 86_400_000L
        val original = store.addSponsorDeal(careerId, orgId, "Renewable Sponsor", 120_000, 5_000,
            "TOP_FOUR", 4, start, end, 2_000)
        store.settleSponsorPeriod(careerId, original, start, end, true)
        val renewed = store.renewSponsorDeal(careerId, original, end, 365L)
        val db = GameDatabase(context).readableDatabase
        val row = db.rawQuery(
            "SELECT sponsor_name,annual_value_usd,target_type,target_value,starts_at,ends_at,status FROM sponsor_deals WHERE id=?",
            arrayOf(renewed)
        ).use {
            assertTrue(it.moveToFirst())
            listOf(it.getString(0), it.getLong(1).toString(), it.getString(2), it.getInt(3).toString(),
                it.getLong(4).toString(), it.getLong(5).toString(), it.getString(6))
        }
        assertEquals("Renewable Sponsor", row[0])
        assertEquals("120000", row[1])
        assertEquals("TOP_FOUR", row[2])
        assertEquals("4", row[3])
        assertEquals((end + 1L).toString(), row[4])
        assertEquals((end + 1L + 365L * 86_400_000L).toString(), row[5])
        assertEquals("ACTIVE", row[6])
        store.close()
    }

    @Test
    fun sponsorBreachPenaltyAndRenewalArePersisted() {
        val context = context()
        val (careerId, orgId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val start = 1_800_000_000_000L
        val first = store.addSponsorDeal(careerId, orgId, "Sponsor Lifecycle", 120_000, 5_000, "TOP_FOUR", 4, start, start + 30L * 86_400_000L, 2_000)
        assertEquals(2_000L, store.terminateSponsorDeal(careerId, first, true, start + 10L * 86_400_000L))
        val second = store.addSponsorDeal(careerId, orgId, "Sponsor Renewal", 120_000, 0, "PLAYOFFS", 1, start, start + 30L * 86_400_000L, 1_000)
        val renewed = store.renewSponsorDeal(careerId, second, 180_000, "CHAMPION", 1, start + 31L * 86_400_000L, start + 396L * 86_400_000L, 5_000, 3_000)
        val db = GameDatabase(context).readableDatabase
        assertEquals("BREACHED", db.rawQuery("SELECT status FROM sponsor_deals WHERE id=?", arrayOf(first)).use { it.moveToFirst(); it.getString(0) })
        assertEquals("ACTIVE", db.rawQuery("SELECT status FROM sponsor_deals WHERE id=?", arrayOf(renewed)).use { it.moveToFirst(); it.getString(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE event_type='SPONSOR_TERMINATED' AND career_id=?", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(store.financeSummary(careerId, orgId).expenseUsd >= 2_000L)
        store.close()
    }

    @Test
    fun insolvencyAtNinetyDaysTriggersBankruptcyAndReleasesRoster() {
        val context = context()
        val (careerId, orgId) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        db.insertOrThrow("organization_financial_status", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", orgId); put("cash_balance_usd", -100); put("insolvency_days", 89)
            put("status", "WARNING"); put("last_review_at", 1_800_000_000_000L); put("updated_at", 1_800_000_000_000L)
        })
        val store = Stage7SystemsStore(context)
        store.advanceWorldTick(careerId, "2026-12-16", 991_337L)
        assertEquals("BANKRUPT", db.rawQuery("SELECT status FROM organization_financial_status WHERE career_id=? AND organization_id=?", arrayOf(careerId.toString(), orgId)).use { it.moveToFirst(); it.getString(0) })
        assertEquals(0, db.rawQuery("SELECT COUNT(*) FROM teams WHERE organization_id=? AND is_active=1", arrayOf(orgId)).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE event_type='ORGANIZATION_BANKRUPTCY' AND career_id=?", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) } > 0)
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun debtPaymentCannotOverpayPrincipal() {
        val context = context()
        val (careerId, orgId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val now = System.currentTimeMillis()
        val debtId = store.createDebt(careerId, orgId, "Test lender", 100_000, 500, 10_000, now, now + 86_400_000)
        assertEquals(60_000L, store.payDebt(careerId, debtId, 40_000))
        assertThrows(IllegalArgumentException::class.java) { store.payDebt(careerId, debtId, 70_000) }
        store.close()
    }

    @Test
    fun saveArchiveIsCareerScopedChecksummedAndRestorable() {
        val context = context()
        val (careerId, organizationId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("save-$careerId", careerId, "Stage 7 QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        store.postFinanceTransaction(careerId, organizationId, "QA-1", "SPONSORSHIP", 100_000, "INCOME", "Before snapshot")
        val archive = ByteArrayOutputStream()
        store.exportSaveArchive(careerId, archive)
        store.postFinanceTransaction(careerId, organizationId, "QA-2", "SPONSORSHIP", 50_000, "INCOME", "After snapshot")
        assertEquals(150_000L, store.financeSummary(careerId, organizationId).incomeUsd)
        // Simulate restoring the archive on a fresh local installation with no matching career slot.
        val oldDb = GameDatabase(context)
        oldDb.writableDatabase
        store.close()
        oldDb.close()

        // Restore into a genuinely clean local database, not merely a deleted career row.
        context.deleteDatabase(GameDatabase.DATABASE_NAME)
        val freshDb = GameDatabase(context)
        freshDb.writableDatabase
        freshDb.close()
        val restoredStore = Stage7SystemsStore(context)
        val restored = restoredStore.restoreSaveArchive(ByteArrayInputStream(archive.toByteArray()))
        assertEquals("save-$careerId", restored.saveId)
        assertEquals(100_000L, restoredStore.financeSummary(careerId, organizationId).incomeUsd)
        assertEquals(1, GameDatabase(context).readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_catalog WHERE career_id=?", arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(restored.checksumSha256.matches(Regex("^[0-9a-f]{64}$")))
        assertTrue(restoredStore.verifyDatabaseIntegrity().isEmpty())
        restoredStore.close()
    }


    @Test
    fun seasonEvaluationBuildsAwardsRecordsAndHistoryFromRealMatchRows() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val teams = db.rawQuery("SELECT id FROM teams WHERE is_active=1 ORDER BY id LIMIT 2", null).use {
            assertTrue(it.moveToFirst()); val first = it.getString(0); assertTrue(it.moveToNext()); first to it.getString(0)
        }
        db.insertOrThrow("competitions", null, ContentValues().apply {
            put("id", "qa-season-competition"); put("name", "QA Season Competition")
            put("tier", "PRO"); put("is_active", 1)
        })
        db.insertOrThrow("competition_rules", null, ContentValues().apply {
            put("id", "qa-season-rule"); put("competition_id", "qa-season-competition")
            put("rules_version", "1.0"); put("rules_json", "{}"); put("content_hash", "a".repeat(64)); put("is_official", 1)
        })
        db.insertOrThrow("competition_seasons", null, ContentValues().apply {
            put("id", "qa-season-season"); put("competition_id", "qa-season-competition")
            put("season_label", "QA 2026"); put("rule_snapshot_id", "qa-season-rule")
        })
        db.insertOrThrow("stages", null, ContentValues().apply {
            put("id", "qa-season-stage"); put("season_id", "qa-season-season")
            put("name", "Regular Season"); put("stage_order", 1); put("format_key", "ROUND_ROBIN")
        })
        db.insertOrThrow("fixtures", null, ContentValues().apply {
            put("id", "qa-season-fixture"); put("stage_id", "qa-season-stage")
            put("home_team_id", teams.first); put("away_team_id", teams.second)
            put("scheduled_at", System.currentTimeMillis()); put("status", "COMPLETED")
        })
        val fixtureId = "qa-season-fixture"
        val playerId = db.rawQuery("SELECT id FROM players WHERE is_active=1 ORDER BY id LIMIT 1", null).use { assertTrue(it.moveToFirst()); it.getString(0) }
        val heroId = db.rawQuery("SELECT id FROM heroes WHERE is_active=1 ORDER BY id LIMIT 1", null).use { assertTrue(it.moveToFirst()); it.getString(0) }
        val now = System.currentTimeMillis()
        db.insertOrThrow("match_series", null, ContentValues().apply {
            put("id", "qa-season-series"); put("fixture_id", fixtureId); putNull("bracket_node_id")
            putNull("national_event_match_id"); putNull("national_bracket_node_id"); put("career_id", careerId)
            put("home_team_id", teams.first); put("away_team_id", teams.second); put("winner_team_id", teams.first)
            put("best_of", 3); put("home_wins", 2); put("away_wins", 0); put("seed", 77)
            put("engine_version", "test"); put("ruleset_version", "test"); put("input_snapshot_json", "{}"); put("created_at", now)
        })
        repeat(3) { index ->
            val gameId = "qa-season-game-$index"
            db.insertOrThrow("match_games", null, ContentValues().apply {
                put("id", gameId); put("series_id", "qa-season-series"); put("game_number", index + 1)
                put("seed", index.toLong()); put("winner_team_id", teams.first); put("duration_minutes", 20)
                put("home_score", 10); put("away_score", 4); put("created_at", now + index)
            })
            db.insertOrThrow("match_player_stats", null, ContentValues().apply {
                put("game_id", gameId); put("player_id", playerId); put("team_id", teams.first); put("hero_id", heroId)
                put("kills", 8 + index); put("deaths", 1); put("assists", 10); put("gold", 12000)
                put("damage", 40000); put("rating", 90 + index)
            })
        }
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("season-$careerId", careerId, "Season QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        assertEquals(3, store.evaluateSeasonHistory(careerId))
        assertEquals(3, db.rawQuery("SELECT COUNT(*) FROM world_awards WHERE career_id=?", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(2, db.rawQuery("SELECT COUNT(*) FROM world_records WHERE career_id=? AND entity_id=?", arrayOf(careerId.toString(), playerId)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='SEASON_HISTORY_EVALUATED'", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(3, store.seasonAwards(careerId).size)
        assertEquals(2, store.careerRecords(careerId).size)
        assertTrue(store.recentHistory(careerId).any { it.eventType == "SEASON_HISTORY_EVALUATED" })
        store.inductHallOfFame(careerId, "PLAYER", playerId, 95.0, "{}", "QA induction")
        assertEquals(1, store.hallOfFame(careerId).size)
        store.recordRivalryMeeting(careerId, teams.first, teams.second, teams.first, true, 90)
        assertEquals(1, store.careerRivalries(careerId).size)
        store.close()
    }


    @Test
    fun worldTickSignsEligibleFreeAgentWithinOrganizationCashReserve() {
        val context = context()
        val (careerId, organizationId) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val teamId = db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1", arrayOf(organizationId)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        val roleId = db.rawQuery("SELECT id FROM game_roles ORDER BY sort_order LIMIT 1", null).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        val countryId = db.rawQuery("SELECT country_id FROM organizations WHERE id=?", arrayOf(organizationId)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        db.delete("team_roster_memberships", "team_id=?", arrayOf(teamId))
        db.delete("team_staff", "team_id=?", arrayOf(teamId))
        db.execSQL("UPDATE staff_contract_terms SET terminated_at=? WHERE organization_id=? AND terminated_at IS NULL", arrayOf(System.currentTimeMillis(), organizationId))
        db.insertOrThrow("staff", null, ContentValues().apply {
            put("id", "ai-qa-headcoach"); put("display_name", "QA Head Coach"); put("specialization", "HEAD_COACH")
            put("country_id", countryId); put("is_fictional", 1)
        })
        db.delete("player_attributes", "player_id<>?", arrayOf("ai-qa-free-agent"))
        db.insertOrThrow("players", null, ContentValues().apply {
            put("id", "ai-qa-free-agent"); put("display_name", "QA Free Agent"); put("birth_date", "2004-01-01")
            put("nationality_country_id", countryId); put("primary_role_id", roleId); put("is_active", 1); put("is_fictional", 1)
        })
        listOf("mechanics", "game_sense", "communication", "decision_making").forEach { key ->
            db.insertOrThrow("player_attributes", null, ContentValues().apply { put("player_id", "ai-qa-free-agent"); put("attribute_key", key); put("value", 85) })
        }
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT id FROM organizations", null).use { cur ->
            while (cur.moveToNext()) db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
                put("career_id", careerId); put("organization_id", cur.getString(0)); put("cash_balance_usd", 0)
                put("insolvency_days", 0); put("status", "ACTIVE"); put("last_review_at", now); put("updated_at", now)
            }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        }
        db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", organizationId); put("cash_balance_usd", 10_000_000)
            put("insolvency_days", 0); put("status", "ACTIVE"); put("last_review_at", now); put("updated_at", now)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        db.insertWithOnConflict("organization_ai_profiles", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", organizationId); put("transfer_aggressiveness", 100)
            put("youth_preference", 100); put("board_patience", 20); put("updated_at", now)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("ai-save-$careerId", careerId, "AI QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        store.advanceWorldTick(careerId, "2026-12-16", 12345L)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM team_roster_memberships WHERE player_id='ai-qa-free-agent' AND team_id=? AND left_at IS NULL", arrayOf(teamId)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM contracts WHERE player_id='ai-qa-free-agent' AND organization_id=?", arrayOf(organizationId)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='AI_PLAYER_SIGNED'", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(db.rawQuery("SELECT COUNT(*) FROM team_staff ts JOIN staff s ON s.id=ts.staff_id WHERE ts.team_id=? AND ts.role='HEAD_COACH' AND ts.ends_at IS NULL", arrayOf(teamId)).use { it.moveToFirst(); it.getInt(0) } >= 1)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='AI_STAFF_HIRED'", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        store.close()
    }


    @Test
    fun careerRunsWorldSimulationAcrossAllSixtySeasonsThenArchivesAndStops() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val startDate = java.time.LocalDate.parse("2026-12-16")
        store.registerSaveSlot("full-run-$careerId", careerId, "Full 60 Season QA", "bundled", "stage7-world-v1", "baseline", startDate.toString(), 1)
        // Keep this test focused on season-boundary snapshots, not daily autosave cadence.
        store.setAutosaveFrequency(careerId, "OFF")
        val db = GameDatabase(context).readableDatabase

        // Run a deterministic world tick in every season, then persist its season boundary.
        // This covers the real world/finance/history path as well as the 60-season archive.
        for (season in 1..60) {
            val tickDate = startDate.plusDays((season - 1L) * 182L)
            val tick = store.advanceWorldTick(careerId, tickDate.toString(), 9_000L + season)
            assertTrue("Season $season must process active organizations", tick.processedOrganizations > 0)
            if (season < 60) {
                assertEquals(season + 1, store.completeCareerSeason(careerId))
                assertEquals(
                    "ACTIVE",
                    db.rawQuery("SELECT archive_status FROM save_slots WHERE career_id=?", arrayOf(careerId.toString()))
                        .use { it.moveToFirst(); it.getString(0) }
                )
            } else {
                assertEquals(60, store.completeCareerSeason(careerId))
            }
        }

        assertEquals(
            "ARCHIVED",
            db.rawQuery("SELECT archive_status FROM save_slots WHERE career_id=?", arrayOf(careerId.toString()))
                .use { it.moveToFirst(); it.getString(0) }
        )
        assertEquals(
            60,
            db.rawQuery("SELECT COUNT(*) FROM world_ticks WHERE career_id=? AND status='COMPLETED'", arrayOf(careerId.toString()))
                .use { it.moveToFirst(); it.getInt(0) }
        )
        assertEquals(
            60,
            db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='WORLD_TICK'", arrayOf(careerId.toString()))
                .use { it.moveToFirst(); it.getInt(0) }
        )
        assertEquals(
            59,
            db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='SEASON_ADVANCED'", arrayOf(careerId.toString()))
                .use { it.moveToFirst(); it.getInt(0) }
        )
        assertEquals(
            1,
            db.rawQuery("SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='CAREER_ARCHIVED'", arrayOf(careerId.toString()))
                .use { it.moveToFirst(); it.getInt(0) }
        )
        assertEquals(
            60,
            db.rawQuery("SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf("full-run-$careerId"))
                .use { it.moveToFirst(); it.getInt(0) }
        )
        assertTrue("The 60-season run must retain finance ledger history", db.rawQuery(
            "SELECT COUNT(*) FROM finance_ledger WHERE career_id=?", arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) > 0 })
        assertTrue("Database integrity must remain clean after the long run", store.verifyDatabaseIntegrity().isEmpty())
        assertThrows(IllegalArgumentException::class.java) { store.advanceWorldTick(careerId, "2087-12-16", 9L) }
        assertThrows(IllegalArgumentException::class.java) { store.generateRegeneratedPlayers(careerId, 1, 9L) }
        store.close()
    }


    @Test
    fun worldTickPersistsNextGameDateAndRejectsCalendarRewind() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("calendar-$careerId", careerId, "Calendar QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        val first = store.advanceWorldTick(careerId, "2026-12-16", 20261216L)
        val repeated = store.advanceWorldTick(careerId, "2026-12-16", 1L)
        assertEquals(first.tickId, repeated.tickId)
        assertEquals(first.seed, repeated.seed)
        assertEquals("2026-12-17", store.currentGameDate(careerId))
        assertThrows(IllegalArgumentException::class.java) { store.advanceWorldTick(careerId, "2026-12-15", 20261215L) }
        store.close()
    }


    @Test
    fun androidDatabaseEditorExportsValidatedCommunityPackageZip() {
        val context = context()
        val db = GameDatabase(context).writableDatabase
        val sourceId = "package:stage7-export-qa"
        db.insertOrThrow("data_sources", null, ContentValues().apply {
            put("source_id", sourceId); put("source_name", "Stage 7 Export QA"); put("license_id", "CC-BY-4.0")
            put("retrieved_at", System.currentTimeMillis()); put("notes", "QA package export")
        })
        db.insertOrThrow("database_packages", null, ContentValues().apply {
            put("package_id", "stage7-export-qa"); put("version", "1.0.0"); put("content_schema_version", 1)
            put("min_game_version", "0.1.0"); putNull("max_game_version"); put("source_id", sourceId)
            put("license_id", "CC-BY-4.0"); put("checksum_sha256", "a".repeat(64)); put("author", "QA")
            put("created_at", System.currentTimeMillis()); put("is_active", 0)
        })
        val countryId = db.rawQuery("SELECT id FROM countries ORDER BY id LIMIT 1", null).use { assertTrue(it.moveToFirst()); it.getString(0) }
        db.insertOrThrow("organizations", null, ContentValues().apply {
            put("id", "stage7-export-org"); put("name", "Export QA Org"); put("country_id", countryId)
            put("founded_year", 2026); put("is_fictional", 1); put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("organizations", null, ContentValues().apply {
            put("id", "stage7-export-rival-org"); put("name", "Export Rival Org"); put("country_id", countryId)
            put("founded_year", 2026); put("is_fictional", 1); put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("facilities", null, ContentValues().apply {
            put("id", "stage7-export-facility"); put("organization_id", "stage7-export-org")
            put("facility_type", "TRAINING"); put("level", 2); put("condition_percent", 85)
            put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("news_items", null, ContentValues().apply {
            put("id", "stage7-export-news"); put("headline", "Exported history"); put("category", "WORLD")
            put("published_at", 1_800_000_000_000L); put("organization_id", "stage7-export-org")
            put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("rivalries", null, ContentValues().apply {
            put("id", "stage7-export-rivalry"); put("organization_a_id", "stage7-export-org")
            put("organization_b_id", "stage7-export-rival-org"); put("intensity", 70); put("is_permanent", 1)
            put("created_at", 1_800_000_000_000L); put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("awards", null, ContentValues().apply {
            put("id", "stage7-export-award"); put("name", "Export MVP"); put("recipient_type", "PLAYER")
            put("recipient_id", "export-player"); put("awarded_at", 1_800_000_000_000L)
            put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("hall_of_fame_entries", null, ContentValues().apply {
            put("id", "stage7-export-hof"); put("subject_type", "PLAYER"); put("subject_id", "export-player")
            put("category", "LEGEND"); put("score", 90.0); put("recorded_at", 1_800_000_000_000L)
            put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        db.insertOrThrow("records", null, ContentValues().apply {
            put("id", "stage7-export-record"); put("record_key", "MOST_WINS"); put("subject_type", "PLAYER")
            put("subject_id", "export-player"); put("value", 12.0); put("achieved_at", 1_800_000_000_000L)
            put("source_id", sourceId); put("package_id", "stage7-export-qa")
        })
        val store = Stage7SystemsStore(context)
        val archive = ByteArrayOutputStream()
        store.exportCommunityPackage("stage7-export-qa", archive)
        val decoded = CommunityPackageArchiveReader.read(ByteArrayInputStream(archive.toByteArray()))
        val root = JSONObject(decoded.json)
        assertEquals("stage7-export-qa", root.getJSONObject("manifest").getString("package_id"))
        assertEquals(2, root.getJSONArray("organizations").length())
        assertEquals(1, root.getJSONArray("facilities").length())
        assertEquals(1, root.getJSONArray("news_items").length())
        assertEquals(1, root.getJSONArray("rivalries").length())
        assertEquals(1, root.getJSONArray("awards").length())
        assertEquals(1, root.getJSONArray("hall_of_fame_entries").length())
        assertEquals(1, root.getJSONArray("records").length())
        assertFalse(root.has("competition_rules"))
        assertFalse(root.has("team_slots"))
        store.close()
    }


    @Test
    fun communityPackageImportsFacilitiesAndHistoricalEntitiesWithProvenance() {
        val context = context()
        val store = Stage7SystemsStore(context)
        val json = JSONObject()
            .put("manifest", JSONObject()
                .put("package_id", "stage7-history-import-qa")
                .put("version", "1.0.0")
                .put("content_schema_version", 1)
                .put("min_game_version", "0.1.0")
                .put("license_id", "CC0-1.0")
                .put("source_name", "Stage 7 history import QA"))
            .put("organizations", org.json.JSONArray()
                .put(JSONObject().put("id", "history-org-a").put("name", "History Org A"))
                .put(JSONObject().put("id", "history-org-b").put("name", "History Org B")))
            .put("facilities", org.json.JSONArray().put(JSONObject()
                .put("id", "history-facility").put("organization_id", "history-org-a")
                .put("facility_type", "TRAINING").put("level", 2).put("condition_percent", 85)))
            .put("news_items", org.json.JSONArray().put(JSONObject()
                .put("id", "history-news").put("headline", "Historical package news")
                .put("category", "WORLD").put("published_at", 1_800_000_000_000L)
                .put("organization_id", "history-org-a")))
            .put("rivalries", org.json.JSONArray().put(JSONObject()
                .put("id", "history-rivalry").put("organization_a_id", "history-org-a")
                .put("organization_b_id", "history-org-b").put("intensity", 75)
                .put("is_permanent", true).put("created_at", 1_800_000_000_000L)))
            .put("awards", org.json.JSONArray().put(JSONObject()
                .put("id", "history-award").put("name", "Season MVP").put("recipient_type", "PLAYER")
                .put("recipient_id", "history-player").put("awarded_at", 1_800_000_000_000L)))
            .put("hall_of_fame_entries", org.json.JSONArray().put(JSONObject()
                .put("id", "history-hof").put("subject_type", "PLAYER").put("subject_id", "history-player")
                .put("category", "LEGEND").put("score", 95.0).put("recorded_at", 1_800_000_000_000L)))
            .put("records", org.json.JSONArray().put(JSONObject()
                .put("id", "history-record").put("record_key", "MOST_WINS").put("subject_type", "PLAYER")
                .put("subject_id", "history-player").put("value", 12.0).put("achieved_at", 1_800_000_000_000L)))
            .toString()
        val archive = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("package.json"))
            zip.write(json.toByteArray(Charsets.UTF_8)); zip.closeEntry()
        }
        val result = store.importCommunityPackage(ByteArrayInputStream(archive.toByteArray()))
        assertEquals(1, result.importedCounts["facilities"])
        assertEquals(1, result.importedCounts["news_items"])
        assertEquals(1, result.importedCounts["rivalries"])
        assertEquals(1, result.importedCounts["awards"])
        assertEquals(1, result.importedCounts["hall_of_fame_entries"])
        assertEquals(1, result.importedCounts["records"])
        val db = GameDatabase(context).readableDatabase
        listOf("facilities", "news_items", "rivalries", "awards", "hall_of_fame_entries", "records").forEach { table ->
            assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM \"$table\" WHERE package_id=?", arrayOf("stage7-history-import-qa")).use { it.moveToFirst(); it.getInt(0) })
        }
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun androidDatabaseEditorCanReplaceUnusedInstalledPackageAndPreserveActivation() {
        val context = context()
        val store = Stage7SystemsStore(context)
        fun archive(version: String, organizationName: String, facilityLevel: Int): ByteArray {
            val json = JSONObject()
                .put("manifest", JSONObject()
                    .put("package_id", "stage7-replace-qa")
                    .put("version", version)
                    .put("content_schema_version", 1)
                    .put("min_game_version", "0.1.0")
                    .put("license_id", "CC0-1.0")
                    .put("source_name", "Stage 7 replacement QA"))
                .put("organizations", org.json.JSONArray().put(JSONObject()
                    .put("id", "replace-qa-org").put("name", organizationName)))
                .put("facilities", org.json.JSONArray().put(JSONObject()
                    .put("id", "replace-qa-facility").put("organization_id", "replace-qa-org")
                    .put("facility_type", "TRAINING").put("level", facilityLevel).put("condition_percent", 90)))
                .toString()
            return ByteArrayOutputStream().also { output ->
                java.util.zip.ZipOutputStream(output).use { zip ->
                    zip.putNextEntry(java.util.zip.ZipEntry("package.json"))
                    zip.write(json.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }.toByteArray()
        }

        store.importCommunityPackage(ByteArrayInputStream(archive("1.0.0", "Original Package Org", 2)))
        store.activateCommunityPackage("stage7-replace-qa")
        val updated = store.importCommunityPackage(
            ByteArrayInputStream(archive("1.1.0", "Updated Package Org", 4)),
            replaceExisting = true
        )
        assertEquals("1.1.0", updated.version)
        val db = GameDatabase(context).readableDatabase
        db.rawQuery(
            "SELECT p.version,p.is_active,o.name,f.level FROM database_packages p JOIN organizations o ON o.package_id=p.package_id JOIN facilities f ON f.package_id=p.package_id WHERE p.package_id=?",
            arrayOf("stage7-replace-qa")
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("1.1.0", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertEquals("Updated Package Org", cursor.getString(2))
            assertEquals(4, cursor.getInt(3))
        }
        assertTrue(java.io.File(context.filesDir, "community-packages/stage7-replace-qa/package.json").isFile)
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun tournamentPrizeUsesLockedSeasonSplitAndUpdatesPlayerMotivation() {
        val context = context()
        val store = Stage7SystemsStore(context)
        val (careerId, organizationId) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val teamId = db.rawQuery(
            "SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1 ORDER BY id LIMIT 1",
            arrayOf(organizationId)
        ).use { assertTrue(it.moveToFirst()); it.getString(0) }
        val existingRosterPlayer = db.rawQuery(
            "SELECT player_id FROM team_roster_memberships WHERE team_id=? AND left_at IS NULL ORDER BY joined_at LIMIT 1",
            arrayOf(teamId)
        ).use { if (it.moveToFirst()) it.getString(0) else null }
        val playerId = existingRosterPlayer ?: db.rawQuery("SELECT id FROM players ORDER BY id LIMIT 1", null).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        db.insertWithOnConflict("player_development_profiles", null, ContentValues().apply {
            put("player_id", playerId); put("potential", 70); put("motivation", 50)
            put("morale", 50); put("confidence", 50); put("fatigue", 0); put("burnout", 0)
            put("health", 100); put("personality_key", "BALANCED"); put("updated_at", 1L)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        if (existingRosterPlayer == null) {
            db.insertOrThrow("team_roster_memberships", null, ContentValues().apply {
                put("id", "prize-split-membership"); put("team_id", teamId); put("player_id", playerId)
                put("joined_at", 1L); put("membership_type", "PERMANENT"); put("source", "CAREER")
            })
        }
        store.setPrizeSplitProfile(careerId, organizationId, 60, 20)
        val locked = store.lockSeasonPrizeSplit(careerId, organizationId, 1)
        assertEquals(60, locked.lockedPlayerPercent)
        assertEquals(20, locked.lockedStaffPercent)
        store.setPrizeSplitProfile(careerId, organizationId, 10, 10)
        val profile = store.prizeSplitProfile(careerId, organizationId)
        assertEquals(10, profile.playerPercent)
        assertEquals(10, profile.staffPercent)
        assertEquals(60, profile.lockedPlayerPercent)
        assertEquals(20, profile.lockedStaffPercent)

        val result = store.settleTournamentPrize(careerId, organizationId, 1, "MPL-S1-FINAL", 1_000_000L, 100L)
        assertEquals(600_000L, result.playerPayoutUsd)
        assertEquals(200_000L, result.staffPayoutUsd)
        assertEquals(200_000L, result.retainedUsd)
        assertEquals(60, result.playerPercent)
        assertEquals(20, result.staffPercent)
        val motivation = db.rawQuery(
            "SELECT morale,motivation FROM player_development_profiles WHERE player_id=?", arrayOf(playerId)
        ).use { assertTrue(it.moveToFirst()); it.getInt(0) to it.getInt(1) }
        assertEquals(51, motivation.first)
        assertEquals(52, motivation.second)
        assertEquals(1, db.rawQuery(
            "SELECT COUNT(*) FROM prize_distribution_events WHERE career_id=? AND source_id='MPL-S1-FINAL'",
            arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery(
            "SELECT COUNT(*) FROM world_history_events WHERE career_id=? AND event_type='PRIZE_DISTRIBUTION'",
            arrayOf(careerId.toString())
        ).use { it.moveToFirst(); it.getInt(0) })
        assertThrows(IllegalArgumentException::class.java) {
            store.settleTournamentPrize(careerId, organizationId, 1, "MPL-S1-FINAL", 1_000_000L, 101L)
        }
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun duplicatedCommunityPackageCanBeImportedAlongsideItsSource() {
        val context = context()
        val store = Stage7SystemsStore(context)
        val source = JSONObject()
            .put("manifest", JSONObject().put("package_id", "duplicate-source")
                .put("version", "1.0.0").put("content_schema_version", 1)
                .put("min_game_version", "0.1.0").put("license_id", "CC0-1.0").put("source_name", "Duplicate QA"))
            .put("organizations", org.json.JSONArray().put(JSONObject().put("id", "dup-org").put("name", "Duplicate Org")))
            .put("teams", org.json.JSONArray().put(JSONObject().put("id", "dup-team").put("name", "Duplicate Team")
                .put("team_type", "FIRST").put("organization_id", "dup-org")))
            .put("players", org.json.JSONArray().put(JSONObject().put("id", "dup-player").put("display_name", "Duplicate Player")))
            .put("player_attributes", org.json.JSONArray().put(JSONObject().put("player_id", "dup-player")
                .put("attribute_key", "mechanics").put("value", 80)))
            .put("facilities", org.json.JSONArray().put(JSONObject().put("id", "dup-facility")
                .put("organization_id", "dup-org").put("facility_type", "TRAINING").put("level", 1).put("condition_percent", 90)))
        fun archive(json: String): ByteArray {
            val output = ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(output).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("package.json")); zip.write(json.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
            return output.toByteArray()
        }
        store.importCommunityPackage(ByteArrayInputStream(archive(source.toString())))
        val duplicateJson = store.duplicateCommunityPackageJson(source.toString(), "duplicate-copy")
        val duplicateRoot = JSONObject(duplicateJson)
        val duplicateOrgId = duplicateRoot.getJSONArray("organizations").getJSONObject(0).getString("id")
        val duplicateTeam = duplicateRoot.getJSONArray("teams").getJSONObject(0)
        val duplicatePlayerId = duplicateRoot.getJSONArray("players").getJSONObject(0).getString("id")
        assertNotEquals("dup-org", duplicateOrgId)
        assertEquals(duplicateOrgId, duplicateTeam.getString("organization_id"))
        assertNotEquals("dup-player", duplicatePlayerId)
        store.importCommunityPackage(ByteArrayInputStream(archive(duplicateJson)))
        val db = GameDatabase(context).readableDatabase
        assertEquals(2, db.rawQuery("SELECT COUNT(*) FROM organizations WHERE id IN ('dup-org',?)", arrayOf(duplicateOrgId)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(2, db.rawQuery("SELECT COUNT(*) FROM teams WHERE organization_id IN ('dup-org',?)", arrayOf(duplicateOrgId)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(2, db.rawQuery("SELECT COUNT(*) FROM player_attributes WHERE player_id IN ('dup-player',?)", arrayOf(duplicatePlayerId)).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun failedCommunityPackageImportRollsBackDatabaseAndStagedAssets() {
        val context = context()
        val store = Stage7SystemsStore(context)
        val json = JSONObject()
            .put("manifest", JSONObject()
                .put("package_id", "atomic-failure-qa")
                .put("version", "1.0.0")
                .put("content_schema_version", 1)
                .put("min_game_version", "0.1.0")
                .put("license_id", "CC0-1.0")
                .put("source_name", "Atomic QA"))
            .put("organizations", org.json.JSONArray().put(JSONObject().put("id", "missing-name-org")))
            .toString()
        val archive = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("package.json"))
            zip.write(json.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry("assets/logo.png"))
            zip.write(byteArrayOf(1, 2, 3, 4)); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.importCommunityPackage(ByteArrayInputStream(archive.toByteArray()))
        }
        assertEquals(0, GameDatabase(context).readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM database_packages WHERE package_id='atomic-failure-qa'", null
        ).use { it.moveToFirst(); it.getInt(0) })
        assertFalse(java.io.File(context.filesDir, "community-packages/atomic-failure-qa").exists())
        val packageRoot = java.io.File(context.filesDir, "community-packages")
        assertTrue(packageRoot.listFiles()?.none { it.name.startsWith(".atomic-failure-qa-staging-") } != false)
        store.close()
    }

    @Test
    fun androidDatabaseEditorValidationPreviewDoesNotInstallPackage() {
        val context = context()
        val store = Stage7SystemsStore(context)
        val json = JSONObject()
            .put("manifest", JSONObject()
                .put("package_id", "preview-only-qa")
                .put("version", "1.0.0")
                .put("content_schema_version", 1)
                .put("min_game_version", "0.1.0")
                .put("license_id", "CC0-1.0")
                .put("source_name", "Preview QA"))
            .put("organizations", org.json.JSONArray())
            .toString()
        val archive = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("package.json"))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        val before = GameDatabase(context).readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM database_packages WHERE package_id='preview-only-qa'", null
        ).use { it.moveToFirst(); it.getInt(0) }
        val preview = store.validateCommunityPackage(ByteArrayInputStream(archive.toByteArray()))
        assertEquals("preview-only-qa", preview.packageId)
        val after = GameDatabase(context).readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM database_packages WHERE package_id='preview-only-qa'", null
        ).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(before, after)
        store.close()
    }

    @Test
    fun unchangedSaveSnapshotIsDeduplicated() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("dedupe-$careerId", careerId, "Dedupe QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        val first = store.createSaveSnapshot(careerId, true)
        val second = store.createSaveSnapshot(careerId, true)
        assertEquals(first.snapshotId, second.snapshotId)
        val count = GameDatabase(context).readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf("dedupe-$careerId")
        ).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(1, count)
        store.close()
    }

    @Test
    fun weeklyAutosaveUsesInGameCalendarAndRespectsConfiguredCadence() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("weekly-$careerId", careerId, "Weekly QA", "bundled", "stage7-world-v1", "baseline", "2026-01-01", 1)
        store.setAutosaveFrequency(careerId, "WEEKLY")
        store.createSaveSnapshot(careerId)
        val db = GameDatabase(context).readableDatabase
        val before = db.rawQuery("SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf("weekly-$careerId")).use { it.moveToFirst(); it.getInt(0) }
        store.advanceWorldTick(careerId, "2026-01-02", 1L)
        val afterTwoDays = db.rawQuery("SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf("weekly-$careerId")).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(before, afterTwoDays)
        store.advanceWorldTick(careerId, "2026-01-08", 2L)
        val afterWeek = db.rawQuery("SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf("weekly-$careerId")).use { it.moveToFirst(); it.getInt(0) }
        assertTrue(afterWeek > afterTwoDays)
        store.close()
    }


    @Test
    fun aiCanCompleteBudgetedBuyoutTransferFromAnotherOrganization() {
        val context = context()
        val (careerId, destinationOrg) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val sourceOrg = db.rawQuery("SELECT id FROM organizations WHERE id<>? ORDER BY id LIMIT 1", arrayOf(destinationOrg)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        val destinationTeam = db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1", arrayOf(destinationOrg)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        val sourceTeam = db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1", arrayOf(sourceOrg)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        val roleId = db.rawQuery("SELECT id FROM game_roles ORDER BY sort_order LIMIT 1", null).use { assertTrue(it.moveToFirst()); it.getString(0) }
        val countryId = db.rawQuery("SELECT country_id FROM organizations WHERE id=?", arrayOf(sourceOrg)).use { assertTrue(it.moveToFirst()); it.getString(0) }
        db.delete("team_roster_memberships", "team_id=?", arrayOf(destinationTeam))
        db.delete("player_attributes", "player_id<>?", arrayOf("ai-buyout-player"))
        db.insertOrThrow("players", null, ContentValues().apply {
            put("id", "ai-buyout-player"); put("display_name", "AI Buyout Player"); put("birth_date", "2004-01-01")
            put("nationality_country_id", countryId); put("primary_role_id", roleId); put("is_active", 1); put("is_fictional", 1)
        })
        listOf("mechanics", "game_sense", "communication", "decision_making").forEach { key ->
            db.insertOrThrow("player_attributes", null, ContentValues().apply { put("player_id", "ai-buyout-player"); put("attribute_key", key); put("value", 85) })
        }
        db.insertOrThrow("team_roster_memberships", null, ContentValues().apply {
            put("id", "ai-buyout-source-roster"); put("team_id", sourceTeam); put("player_id", "ai-buyout-player")
            put("joined_at", 1_700_000_000_000L); putNull("left_at"); put("membership_type", "PERMANENT"); put("source", "QA")
        })
        db.insertOrThrow("contracts", null, ContentValues().apply {
            put("id", "ai-buyout-source-contract"); put("player_id", "ai-buyout-player"); put("organization_id", sourceOrg)
            put("starts_at", 1_700_000_000_000L); put("ends_at", System.currentTimeMillis() + 365L * 86_400_000L)
            put("salary_usd", 100_000); put("buyout_usd", 100_000)
        })
        db.insertOrThrow("player_contract_terms", null, ContentValues().apply {
            put("contract_id", "ai-buyout-source-contract"); put("contract_seasons", 1); put("status", "ACTIVE"); put("signed_at", 1_700_000_000_000L)
        })
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT id FROM organizations", null).use { cur ->
            while (cur.moveToNext()) db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
                put("career_id", careerId); put("organization_id", cur.getString(0)); put("cash_balance_usd", 0)
                put("insolvency_days", 0); put("status", "ACTIVE"); put("last_review_at", now); put("updated_at", now)
            }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        }
        db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", destinationOrg); put("cash_balance_usd", 10_000_000)
            put("insolvency_days", 0); put("status", "ACTIVE"); put("last_review_at", now); put("updated_at", now)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        db.insertWithOnConflict("organization_ai_profiles", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", destinationOrg); put("transfer_aggressiveness", 100)
            put("youth_preference", 100); put("board_patience", 20); put("updated_at", now)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("buyout-$careerId", careerId, "Buyout QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        store.advanceWorldTick(careerId, "2026-12-16", 445566L)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM transfers WHERE player_id='ai-buyout-player' AND from_organization_id=? AND to_organization_id=? AND fee_usd=100000", arrayOf(sourceOrg, destinationOrg)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM team_roster_memberships WHERE player_id='ai-buyout-player' AND team_id=? AND left_at IS NULL", arrayOf(destinationTeam)).use { it.moveToFirst(); it.getInt(0) })
        assertEquals("TERMINATED", db.rawQuery("SELECT status FROM player_contract_terms WHERE contract_id='ai-buyout-source-contract'", null).use { it.moveToFirst(); it.getString(0) })
        store.close()
    }


    @Test
    fun bankruptcyReplacesCareerSlotOnlyWithVerifiedEligibleRoster() {
        val context = context()
        val (careerId, _) = createCareer(context)
        val db = GameDatabase(context).writableDatabase
        val now = 1_800_000_000_000L
        val bankruptOrg = "qa-bankrupt-org"
        val replacementOrg = "qa-replacement-org"
        val bankruptTeam = "qa-bankrupt-team"
        val replacementTeam = "qa-replacement-team"
        db.insertOrThrow("organizations", null, ContentValues().apply {
            put("id", bankruptOrg); put("name", "Bankrupt QA Club"); put("country_id", "ID"); put("is_fictional", 1)
        })
        db.insertOrThrow("organizations", null, ContentValues().apply {
            put("id", replacementOrg); put("name", "Eligible QA Club"); put("country_id", "ID"); put("is_fictional", 1)
        })
        listOf(bankruptTeam to bankruptOrg, replacementTeam to replacementOrg).forEach { (teamId, orgId) ->
            db.insertOrThrow("teams", null, ContentValues().apply {
                put("id", teamId); put("organization_id", orgId); put("name", teamId)
                put("team_type", "FIRST"); put("is_active", 1)
            })
        }
        repeat(6) { index ->
            val playerId = "qa-replacement-player-$index"
            db.insertOrThrow("players", null, ContentValues().apply {
                put("id", playerId); put("display_name", "Eligible Player $index")
                put("birth_date", "2002-01-01"); put("nationality_country_id", "ID")
                put("primary_role_id", "mid"); put("is_active", 1); put("is_fictional", 1)
            })
            db.insertOrThrow("team_roster_memberships", null, ContentValues().apply {
                put("id", "qa-replacement-membership-$index"); put("team_id", replacementTeam)
                put("player_id", playerId); put("joined_at", now); putNull("left_at")
                put("membership_type", "PERMANENT"); put("source", "QA")
            })
        }
        db.insertOrThrow("competitions", null, ContentValues().apply {
            put("id", "qa-bankruptcy-competition"); put("name", "QA Professional League")
            put("tier", "PRO"); put("is_active", 1)
        })
        db.insertOrThrow("competition_rules", null, ContentValues().apply {
            put("id", "qa-bankruptcy-rule"); put("competition_id", "qa-bankruptcy-competition")
            put("rules_version", "1.0"); put("rules_json", "{}")
            put("content_hash", "a".repeat(64)); put("is_official", 1)
        })
        db.insertOrThrow("competition_format_profiles", null, ContentValues().apply {
            put("competition_id", "qa-bankruptcy-competition"); put("format_key", "LEAGUE")
            put("regular_legs", 1); put("regular_best_of", 3); put("verified", 1)
            put("source_url", "https://example.invalid/official"); put("rules_version", "1.0")
            put("updated_at", now)
        })
        db.insertOrThrow("competition_seasons", null, ContentValues().apply {
            put("id", "qa-bankruptcy-season"); put("competition_id", "qa-bankruptcy-competition")
            put("season_label", "QA 2026"); put("rule_snapshot_id", "qa-bankruptcy-rule")
            put("starts_at", "2026-01-01"); put("ends_at", "2026-12-31")
        })
        db.insertOrThrow("official_competition_slots", null, ContentValues().apply {
            put("id", "qa-bankruptcy-slot"); put("competition_id", "qa-bankruptcy-competition")
            put("slot_key", "qa-slot"); put("slot_label", "QA Slot"); put("organization_id", bankruptOrg)
            put("rules_version", "1.0"); put("source_hash", "b".repeat(64)); put("is_active", 1)
            put("eligibility_json", org.json.JSONObject().put("country_id", "ID").toString())
        })
        db.insertOrThrow("organization_financial_status", null, ContentValues().apply {
            put("career_id", careerId); put("organization_id", bankruptOrg); put("cash_balance_usd", -100)
            put("insolvency_days", 89); put("status", "WARNING"); put("last_review_at", now); put("updated_at", now)
        })
        val store = Stage7SystemsStore(context)
        store.advanceWorldTick(careerId, "2026-12-16", 912_771L)
        val replacement = db.rawQuery(
            "SELECT new_organization_id FROM career_slot_replacements WHERE career_id=? AND slot_id='qa-bankruptcy-slot'",
            arrayOf(careerId.toString())
        ).use { assertTrue(it.moveToFirst()); it.getString(0) }
        assertTrue(replacement != bankruptOrg)
        assertEquals("ID", db.rawQuery("SELECT country_id FROM organizations WHERE id=?", arrayOf(replacement)).use { assertTrue(it.moveToFirst()); it.getString(0) })
        val selectedReplacementTeam = db.rawQuery("SELECT id FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1", arrayOf(replacement)).use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        assertTrue(db.rawQuery("SELECT COUNT(*) FROM team_roster_memberships WHERE team_id=? AND left_at IS NULL", arrayOf(selectedReplacementTeam)).use {
            it.moveToFirst(); it.getInt(0) in 5..10
        })
        assertEquals(bankruptOrg, db.rawQuery(
            "SELECT organization_id FROM official_competition_slots WHERE id='qa-bankruptcy-slot'", null
        ).use { assertTrue(it.moveToFirst()); it.getString(0) })
        assertEquals(0, db.rawQuery(
            "SELECT is_active FROM teams WHERE id=?", arrayOf(bankruptTeam)
        ).use { assertTrue(it.moveToFirst()); it.getInt(0) })
        store.close()
    }

    @Test
    fun recoveryFallsBackToPreviousChecksumVerifiedSnapshot() {
        val context = context()
        val (careerId, organizationId) = createCareer(context)
        val store = Stage7SystemsStore(context)
        val saveId = "recovery-$careerId"
        store.registerSaveSlot(saveId, careerId, "Recovery QA", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        store.postFinanceTransaction(careerId, organizationId, "RECOVERY-1", "SPONSORSHIP", 100_000, "INCOME", "Known-good balance")
        val first = store.createSaveSnapshot(careerId, true)
        store.postFinanceTransaction(careerId, organizationId, "RECOVERY-2", "SPONSORSHIP", 50_000, "INCOME", "Uncommitted later balance")
        val second = store.createSaveSnapshot(careerId, true)
        val db = GameDatabase(context).writableDatabase
        val laterPaths = mutableListOf<String>()
        db.rawQuery(
            "SELECT snapshot_path FROM save_snapshots WHERE save_id=? AND id<>?",
            arrayOf(saveId, first.snapshotId)
        ).use { cursor -> while (cursor.moveToNext()) laterPaths += cursor.getString(0) }
        assertTrue(laterPaths.isNotEmpty())
        laterPaths.forEach { java.io.File(it).writeText("corrupted snapshot payload") }
        val recovered = store.recoverLatestKnownGoodSnapshot(careerId)
        assertEquals(saveId, recovered.saveId)
        assertEquals(100_000L, store.financeSummary(careerId, organizationId).incomeUsd)
        assertTrue(recovered.checksumSha256.matches(Regex("^[0-9a-f]{64}$")))
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        assertNotEquals(first.snapshotId, recovered.snapshotId)
        store.close()
    }

    @Test
    fun isolatedSaveSnapshotsRestoreIndependentGlobalWorldStateAndKeepCatalog() {
        val context = context()
        val (careerA, organizationId) = createCareer(context)
        val (careerB, _) = createCareer(context)
        val store = Stage7SystemsStore(context)
        store.registerSaveSlot("isolated-a-$careerA", careerA, "Isolated A", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        store.registerSaveSlot("isolated-b-$careerB", careerB, "Isolated B", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        val db = GameDatabase(context).writableDatabase
        val roleId = db.rawQuery("SELECT id FROM game_roles ORDER BY sort_order LIMIT 1", null).use { it.moveToFirst(); it.getString(0) }
        db.insertOrThrow("players", null, ContentValues().apply {
            put("id", "qa-isolation-player-a"); put("display_name", "Isolation QA A")
            put("nationality_country_id", "ID"); put("primary_role_id", roleId); put("is_active", 1); put("is_fictional", 1)
        })
        db.insertOrThrow("player_attributes", null, ContentValues().apply {
            put("player_id", "qa-isolation-player-a"); put("attribute_key", "mechanics"); put("value", 40)
        })
        val attribute = "qa-isolation-player-a" to "mechanics"
        db.update("player_attributes", ContentValues().apply { put("value", 23) },
            "player_id=? AND attribute_key=?", arrayOf(attribute.first, attribute.second))
        store.createSaveSnapshot(careerA, true)
        db.update("player_attributes", ContentValues().apply { put("value", 87) },
            "player_id=? AND attribute_key=?", arrayOf(attribute.first, attribute.second))
        store.createSaveSnapshot(careerB, true)

        store.recoverLatestKnownGoodSnapshot(careerA)
        val valueA = db.rawQuery(
            "SELECT value FROM player_attributes WHERE player_id=? AND attribute_key=?",
            arrayOf(attribute.first, attribute.second)
        ).use { assertTrue(it.moveToFirst()); it.getInt(0) }
        assertEquals(23, valueA)
        assertEquals(2, db.rawQuery("SELECT COUNT(*) FROM save_catalog", null).use { it.moveToFirst(); it.getInt(0) })

        store.recoverLatestKnownGoodSnapshot(careerB)
        val valueB = db.rawQuery(
            "SELECT value FROM player_attributes WHERE player_id=? AND attribute_key=?",
            arrayOf(attribute.first, attribute.second)
        ).use { assertTrue(it.moveToFirst()); it.getInt(0) }
        assertEquals(87, valueB)
        assertEquals(2, db.rawQuery("SELECT COUNT(*) FROM save_catalog", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM careers WHERE id=?", arrayOf(careerB.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }

    @Test
    fun startingAnotherCareerCanResetToBaselineWithoutDeletingExistingSaveArchives() {
        val context = context()
        val store = Stage7SystemsStore(context)
        assertTrue(store.ensureWorldBaseline())
        val (careerId, organizationId) = createCareer(context)
        val saveId = "baseline-save-$careerId"
        store.registerSaveSlot(saveId, careerId, "Baseline Save", "bundled", "stage7-world-v1", "baseline", "2026-12-16", 1)
        val db = GameDatabase(context).writableDatabase
        val roleId = db.rawQuery("SELECT id FROM game_roles ORDER BY sort_order LIMIT 1", null).use { it.moveToFirst(); it.getString(0) }
        db.insertOrThrow("players", null, ContentValues().apply {
            put("id", "qa-baseline-player"); put("display_name", "Baseline QA Player")
            put("nationality_country_id", "ID"); put("primary_role_id", roleId); put("is_active", 1); put("is_fictional", 1)
        })
        db.insertOrThrow("player_attributes", null, ContentValues().apply {
            put("player_id", "qa-baseline-player"); put("attribute_key", "mechanics"); put("value", 40)
        })
        val attribute = Triple("qa-baseline-player", "mechanics", 40)
        db.update("player_attributes", ContentValues().apply { put("value", 23) },
            "player_id=? AND attribute_key=?", arrayOf(attribute.first, attribute.second))
        store.createSaveSnapshot(careerId, true)
        db.update("player_attributes", ContentValues().apply { put("value", 91) },
            "player_id=? AND attribute_key=?", arrayOf(attribute.first, attribute.second))
        val packageJson = JSONObject()
            .put("manifest", JSONObject().put("package_id", "baseline-package-qa")
                .put("version", "1.0.0").put("content_schema_version", 1)
                .put("min_game_version", "0.1.0").put("license_id", "CC0-1.0").put("source_name", "Baseline package QA"))
            .put("organizations", org.json.JSONArray().put(JSONObject().put("id", "baseline-package-org").put("name", "Baseline Package Org")))
            .put("facilities", org.json.JSONArray().put(JSONObject().put("id", "baseline-package-facility")
                .put("organization_id", "baseline-package-org").put("facility_type", "TRAINING")
                .put("level", 2).put("condition_percent", 90)))
        val packageArchive = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(packageArchive).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("package.json"))
            zip.write(packageJson.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
        }
        store.importCommunityPackage(ByteArrayInputStream(packageArchive.toByteArray()))

        assertTrue(store.resetToWorldBaselineIfSavesExist())
        assertEquals(0, db.rawQuery("SELECT COUNT(*) FROM careers WHERE id=?", arrayOf(careerId.toString())).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM save_catalog WHERE save_id=?", arrayOf(saveId)).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(db.rawQuery("SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf(saveId)).use { it.moveToFirst(); it.getInt(0) } > 0)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM organizations WHERE id='baseline-package-org' AND package_id='baseline-package-qa'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM facilities WHERE id='baseline-package-facility' AND package_id='baseline-package-qa'", null).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(java.io.File(context.filesDir, "community-packages/baseline-package-qa/package.json").isFile)

        store.recoverLatestKnownGoodSnapshot(careerId)
        val restoredValue = db.rawQuery(
            "SELECT value FROM player_attributes WHERE player_id=? AND attribute_key=?",
            arrayOf(attribute.first, attribute.second)
        ).use { assertTrue(it.moveToFirst()); it.getInt(0) }
        assertEquals(23, restoredValue)
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM organizations WHERE id='baseline-package-org' AND package_id='baseline-package-qa'", null).use { it.moveToFirst(); it.getInt(0) })
        assertEquals(1, db.rawQuery("SELECT COUNT(*) FROM facilities WHERE id='baseline-package-facility' AND package_id='baseline-package-qa'", null).use { it.moveToFirst(); it.getInt(0) })
        assertTrue(store.verifyDatabaseIntegrity().isEmpty())
        store.close()
    }
}
