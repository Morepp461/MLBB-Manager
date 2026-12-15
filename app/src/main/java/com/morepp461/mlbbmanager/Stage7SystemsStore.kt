package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.util.UUID
import kotlin.math.max

data class Stage7FinanceSummary(val balanceUsd: Long, val incomeUsd: Long, val expenseUsd: Long, val debtUsd: Long, val status: String)
data class Stage7TickResult(val tickId: String, val processedOrganizations: Int, val eventsCreated: Int, val seed: Long)
data class Stage7ValidationIssue(val path: String, val message: String)

/**
 * Career-scoped Stage 7 domain operations. All state transitions are transactional and
 * every generated world event records its seed and engine version for deterministic replay.
 */
class Stage7SystemsStore(context: Context) : AutoCloseable {
    private val helper = GameDatabase(context.applicationContext)
    private val engineVersion = "world-1"

    fun financeSummary(organizationId: String): Stage7FinanceSummary {
        val db = helper.readableDatabase
        val balance = db.rawQuery("SELECT COALESCE(SUM(CASE WHEN direction='INCOME' THEN amount_usd ELSE -amount_usd END),0) FROM finance_ledger WHERE organization_id=?", arrayOf(organizationId)).use { if (it.moveToFirst()) it.getLong(0) else 0L }
        val income = db.rawQuery("SELECT COALESCE(SUM(amount_usd),0) FROM finance_ledger WHERE organization_id=? AND direction='INCOME'", arrayOf(organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val expense = db.rawQuery("SELECT COALESCE(SUM(amount_usd),0) FROM finance_ledger WHERE organization_id=? AND direction='EXPENSE'", arrayOf(organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val debt = db.rawQuery("SELECT COALESCE(SUM(outstanding_usd),0) FROM organization_debts WHERE organization_id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED')", arrayOf(organizationId)).use { it.moveToFirst(); it.getLong(0) }
        val status = db.rawQuery("SELECT status FROM organization_financial_status WHERE organization_id=?", arrayOf(organizationId)).use { if (it.moveToFirst()) it.getString(0) else "ACTIVE" }
        return Stage7FinanceSummary(balance, income, expense, debt, status)
    }

    fun postFinanceTransaction(
        careerId: Long, organizationId: String, type: String, category: String,
        amountUsd: Long, direction: String, description: String, occurredAt: Long = System.currentTimeMillis(),
        referenceType: String? = null, referenceId: String? = null
    ): String {
        require(amountUsd > 0) { "Transaction amount must be positive" }
        require(direction == "INCOME" || direction == "EXPENSE") { "Invalid transaction direction" }
        require(type.isNotBlank() && category.isNotBlank() && description.isNotBlank())
        val db = helper.writableDatabase
        val id = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireCareerOrganization(db, careerId, organizationId)
            db.insertOrThrow("finance_ledger", null, ContentValues().apply {
                put("id", id); put("career_id", careerId); put("organization_id", organizationId)
                put("transaction_type", type); put("category", category); put("amount_usd", amountUsd)
                put("direction", direction); put("occurred_at", occurredAt); put("description", description)
                put("reference_type", referenceType); put("reference_id", referenceId)
            })
            val current = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE organization_id=?", arrayOf(organizationId)).use { if (it.moveToFirst()) it.getLong(0) else 0L }
            val next = if (direction == "INCOME") Math.addExact(current, amountUsd) else Math.subtractExact(current, amountUsd)
            db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
                put("organization_id", organizationId); put("cash_balance_usd", next)
                put("insolvency_days", if (next < 0) 1 else 0)
                put("status", if (next < 0) "WARNING" else "ACTIVE")
                put("last_review_at", occurredAt); put("updated_at", occurredAt)
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return id
    }

    fun createDebt(
        organizationId: String, lenderName: String, principalUsd: Long, annualInterestBps: Int,
        paymentUsd: Long, startsAt: Long, maturityAt: Long
    ): String {
        require(lenderName.isNotBlank() && principalUsd > 0 && paymentUsd >= 0)
        require(annualInterestBps in 0..100000 && maturityAt >= startsAt)
        val db = helper.writableDatabase
        val id = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireOrganization(db, organizationId)
            db.insertOrThrow("organization_debts", null, ContentValues().apply {
                put("id", id); put("organization_id", organizationId); put("lender_name", lenderName)
                put("principal_usd", principalUsd); put("outstanding_usd", principalUsd)
                put("annual_interest_bps", annualInterestBps); put("payment_usd", paymentUsd)
                put("starts_at", startsAt); put("maturity_at", maturityAt); put("status", "ACTIVE")
                put("last_interest_at", startsAt); put("created_at", System.currentTimeMillis())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return id
    }

    fun payDebt(debtId: String, amountUsd: Long, paidAt: Long = System.currentTimeMillis()): Long {
        require(amountUsd > 0)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val debt = db.rawQuery("SELECT outstanding_usd,organization_id FROM organization_debts WHERE id=? AND status IN ('ACTIVE','DELINQUENT','RESTRUCTURED')", arrayOf(debtId)).use {
                require(it.moveToFirst()) { "Debt is not active" }; it.getLong(0) to it.getString(1)
            }
            val principalPaid = minOf(amountUsd, debt.first)
            val interestPaid = amountUsd - principalPaid
            require(interestPaid == 0L) { "Payment exceeds outstanding principal; accrue interest before paying" }
            val remaining = debt.first - principalPaid
            db.insertOrThrow("debt_payments", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("debt_id", debtId); put("amount_usd", amountUsd)
                put("principal_usd", principalPaid); put("interest_usd", interestPaid); put("paid_at", paidAt)
            })
            db.update("organization_debts", ContentValues().apply {
                put("outstanding_usd", remaining); put("status", if (remaining == 0L) "PAID" else "ACTIVE")
            }, "id=?", arrayOf(debtId))
            db.setTransactionSuccessful()
            return remaining
        } finally { db.endTransaction() }
    }

    fun addSponsorDeal(
        organizationId: String, sponsorName: String, annualValueUsd: Long, signingBonusUsd: Long,
        targetType: String, targetValue: Int, startsAt: Long, endsAt: Long, penaltyUsd: Long = 0
    ): String {
        require(sponsorName.isNotBlank() && targetType.isNotBlank())
        require(annualValueUsd >= 0 && signingBonusUsd >= 0 && penaltyUsd >= 0 && endsAt >= startsAt)
        val db = helper.writableDatabase
        val id = UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            requireOrganization(db, organizationId)
            db.insertOrThrow("sponsor_deals", null, ContentValues().apply {
                put("id", id); put("organization_id", organizationId); put("sponsor_name", sponsorName)
                put("annual_value_usd", annualValueUsd); put("signing_bonus_usd", signingBonusUsd)
                put("target_type", targetType); put("target_value", targetValue); put("penalty_usd", penaltyUsd)
                put("starts_at", startsAt); put("ends_at", endsAt); put("status", "ACTIVE")
                put("created_at", System.currentTimeMillis())
            })
            if (signingBonusUsd > 0) {
                insertLedger(db, careerId, organizationId, id, "SPONSOR_SIGNING", "SPONSOR", signingBonusUsd, "INCOME", "Sponsor signing bonus", startsAt)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return id
    }

    /**
     * Processes one world date. AI choices use a career/date/seed-derived stream and only
     * legal, existing organizations are considered. It never mutates official rules or slots.
     */
    fun advanceWorldTick(careerId: Long, tickDate: String, seed: Long): Stage7TickResult {
        require(tickDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "Date must use YYYY-MM-DD" }
        val db = helper.writableDatabase
        val tickId = UUID.randomUUID().toString()
        var organizations = 0
        var events = 0
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            db.insertOrThrow("world_ticks", null, ContentValues().apply {
                put("id", tickId); put("career_id", careerId); put("tick_date", tickDate); put("seed", seed)
                put("engine_version", engineVersion); put("status", "STARTED"); put("created_at", System.currentTimeMillis())
            })
            val orgIds = mutableListOf<String>()
            db.rawQuery("SELECT DISTINCT o.id FROM organizations o JOIN teams t ON t.organization_id=o.id WHERE t.is_active=1 ORDER BY o.id", null).use { c -> while (c.moveToNext()) orgIds += c.getString(0) }
            var state = mixSeed(seed, careerId, tickDate)
            orgIds.forEach { orgId ->
                organizations++
                state = nextRandom(state)
                val cash = db.rawQuery("SELECT cash_balance_usd FROM organization_financial_status WHERE organization_id=?", arrayOf(orgId)).use { if (it.moveToFirst()) it.getLong(0) else 0L }
                val profile = db.rawQuery("SELECT financial_conservatism,academy_investment,board_patience FROM organization_ai_profiles WHERE organization_id=?", arrayOf(orgId)).use {
                    if (it.moveToFirst()) Triple(it.getInt(0), it.getInt(1), it.getInt(2)) else Triple(50, 50, 50)
                }
                val dailyCost = 100L + ((state ushr 8) % 5000L) + (profile.second * 10L)
                insertLedger(db, careerId, orgId, tickId, "WORLD_OPERATIONS", "OPERATING", dailyCost, "EXPENSE", "Daily AI organization operating costs", System.currentTimeMillis(), seed)
                val nextCash = cash - dailyCost
                val insolvencyDays = if (nextCash < 0) {
                    db.rawQuery("SELECT insolvency_days FROM organization_financial_status WHERE organization_id=?", arrayOf(orgId)).use { if (it.moveToFirst()) it.getInt(0) + 1 else 1 }
                } else 0
                val status = when { insolvencyDays >= 90 -> "BANKRUPT"; insolvencyDays >= 30 -> "RESTRUCTURING"; nextCash < 0 -> "WARNING"; else -> "ACTIVE" }
                db.insertWithOnConflict("organization_financial_status", null, ContentValues().apply {
                    put("organization_id", orgId); put("cash_balance_usd", nextCash); put("insolvency_days", insolvencyDays)
                    put("status", status); put("last_review_at", System.currentTimeMillis()); put("updated_at", System.currentTimeMillis())
                }, SQLiteDatabase.CONFLICT_REPLACE)
                if (status == "WARNING" || status == "RESTRUCTURING" || status == "BANKRUPT") {
                    val title = if (status == "BANKRUPT") "Financial crisis: organization enters bankruptcy review" else "Financial warning: organization under budget pressure"
                    insertNews(db, careerId, orgId, "FINANCE", title, "The organization's operating balance is below zero. Status: $status.", 100, false, tickId)
                    events++
                } else if ((state and 7L) == 0L) {
                    insertNews(db, careerId, orgId, "WORLD", "Organization review completed", "AI management reviewed its roster, staff and financial priorities.", 100, false, tickId)
                    events++
                }
                if (profile.first < 0) error("Unreachable profile state")
            }
            db.update("world_ticks", ContentValues().apply {
                put("status", "COMPLETED"); put("event_count", events); put("completed_at", System.currentTimeMillis())
            }, "id=?", arrayOf(tickId))
            db.insertOrThrow("world_history_events", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("event_type", "WORLD_TICK")
                put("entity_type", "CAREER"); put("entity_id", careerId.toString()); put("occurred_at", System.currentTimeMillis())
                put("title", "World tick $tickDate"); put("payload_json", "{\"seed\":$seed,\"organizations\":$organizations,\"events\":$events}")
                put("seed", seed); put("engine_version", engineVersion); put("created_at", System.currentTimeMillis())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return Stage7TickResult(tickId, organizations, events, seed)
    }

    fun recordRivalryMeeting(careerId: Long, teamA: String, teamB: String, winner: String?, isFinal: Boolean, importance: Int = 50): Int {
        require(teamA != teamB && importance in 0..100)
        val a = minOf(teamA, teamB); val b = maxOf(teamA, teamB)
        require(winner == null || winner == teamA || winner == teamB)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val existing = db.rawQuery("SELECT id,intensity,meetings,finals,team_a_wins,team_b_wins FROM world_rivalries WHERE career_id=? AND team_a_id=? AND team_b_id=?", arrayOf(careerId.toString(), a, b)).use {
                if (it.moveToFirst()) arrayOf(it.getString(0),it.getInt(1).toString(),it.getInt(2).toString(),it.getInt(3).toString(),it.getInt(4).toString(),it.getInt(5).toString()) else null
            }
            val id = existing?.get(0) ?: UUID.randomUUID().toString()
            val meetings = (existing?.get(2)?.toInt() ?: 0) + 1
            val finals = (existing?.get(3)?.toInt() ?: 0) + if (isFinal) 1 else 0
            val aWins = (existing?.get(4)?.toInt() ?: 0) + if (winner == a) 1 else 0
            val bWins = (existing?.get(5)?.toInt() ?: 0) + if (winner == b) 1 else 0
            val intensity = (existing?.get(1)?.toInt() ?: 0).let { minOf(100, it + max(1, importance / 10) + if (isFinal) 8 else 0) }
            db.insertWithOnConflict("world_rivalries", null, ContentValues().apply {
                put("id", id); put("career_id", careerId); put("team_a_id", a); put("team_b_id", b)
                put("rivalry_type", "DYNAMIC"); put("intensity", intensity); put("meetings", meetings)
                put("finals", finals); put("team_a_wins", aWins); put("team_b_wins", bWins)
                put("last_met_at", System.currentTimeMillis()); put("created_at", System.currentTimeMillis()); put("updated_at", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
            return intensity
        } finally { db.endTransaction() }
    }

    fun retirePlayer(careerId: Long, playerId: String, age: Int, reason: String, postRetirementPath: String = "RETIRED") {
        require(age >= 0 && reason.isNotBlank())
        require(postRetirementPath in setOf("RETIRED", "STAFF", "MEDIA"))
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            requireCareer(db, careerId)
            val exists = db.rawQuery("SELECT 1 FROM players WHERE id=?", arrayOf(playerId)).use { it.moveToFirst() }
            require(exists) { "Player not found" }
            db.insertOrThrow("player_retirements", null, ContentValues().apply {
                put("player_id", playerId); put("career_id", careerId); put("retired_at", System.currentTimeMillis())
                put("age_at_retirement", age); put("reason", reason); put("post_retirement_path", postRetirementPath)
            })
            db.update("players", ContentValues().apply { put("is_active", 0) }, "id=?", arrayOf(playerId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun registerSaveSlot(saveId: String, careerId: Long, displayName: String, packageVersion: String, engine: String, rulesetVersion: String, currentDate: String?, season: Int) {
        require(saveId.isNotBlank() && displayName.isNotBlank() && season in 1..60)
        val db = helper.writableDatabase
        db.insertOrThrow("save_slots", null, ContentValues().apply {
            put("save_id", saveId); put("career_id", careerId); put("display_name", displayName)
            put("database_package_version", packageVersion); put("engine_version", engine)
            put("ruleset_snapshot_version", rulesetVersion); put("current_date", currentDate)
            put("season_number", season); put("last_saved_at", System.currentTimeMillis())
            put("archive_status", if (season == 60) "ARCHIVED" else "ACTIVE")
        })
    }

    fun validateEditorRecords(records: List<Map<String, String?>>): List<Stage7ValidationIssue> {
        val issues = mutableListOf<Stage7ValidationIssue>()
        val ids = mutableSetOf<String>()
        records.forEachIndexed { index, row ->
            val id = row["id"].orEmpty()
            if (id.isBlank()) issues += Stage7ValidationIssue("records[$index].id", "Stable id is required")
            else if (!ids.add(id)) issues += Stage7ValidationIssue("records[$index].id", "Duplicate id: $id")
            row.forEach { (key, value) ->
                if (key.isBlank()) issues += Stage7ValidationIssue("records[$index]", "Blank field name")
                if (value != null && value.length > 10000) issues += Stage7ValidationIssue("records[$index].$key", "Field exceeds 10000 characters")
            }
            if (row.keys.any { it.contains("competition_rule", true) || it.contains("slot_count", true) || it.contains("qualification_slot", true) }) {
                issues += Stage7ValidationIssue("records[$index]", "Competition rules and official slot counts are immutable")
            }
        }
        return issues
    }

    fun verifyDatabaseIntegrity(): List<String> = helper.verifyIntegrity()

    private fun requireCareerOrganization(db: SQLiteDatabase, careerId: Long, organizationId: String) {
        requireCareer(db, careerId); requireOrganization(db, organizationId)
    }
    private fun requireCareer(db: SQLiteDatabase, careerId: Long) {
        require(db.rawQuery("SELECT 1 FROM careers WHERE id=?", arrayOf(careerId.toString())).use { it.moveToFirst() }) { "Career not found" }
    }
    private fun requireOrganization(db: SQLiteDatabase, organizationId: String) {
        require(db.rawQuery("SELECT 1 FROM organizations WHERE id=?", arrayOf(organizationId)).use { it.moveToFirst() }) { "Organization not found" }
    }
    private fun insertLedger(db: SQLiteDatabase, careerId: Long, orgId: String, ref: String, type: String, category: String, amount: Long, direction: String, description: String, at: Long, seed: Long? = null) {
        db.insertOrThrow("finance_ledger", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("organization_id", orgId)
            put("transaction_type", type); put("category", category); put("amount_usd", amount)
            put("direction", direction); put("occurred_at", at); put("description", description)
            put("reference_type", "WORLD_EVENT"); put("reference_id", ref); if (seed != null) put("event_seed", seed)
        })
    }
    private fun insertNews(db: SQLiteDatabase, careerId: Long, orgId: String, category: String, headline: String, body: String, confidence: Int, rumor: Boolean, eventId: String) {
        db.insertOrThrow("world_news", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString()); put("career_id", careerId); put("organization_id", orgId)
            put("category", category); put("headline", headline); put("body", body); put("occurred_at", System.currentTimeMillis())
            put("confidence", confidence); put("is_rumor", if (rumor) 1 else 0); put("source_event_id", eventId)
        })
    }
    private fun mixSeed(seed: Long, careerId: Long, date: String): Long {
        var value = seed xor (careerId * -7046029254386353131L)
        date.forEach { value = (value xor it.code.toLong()) * -4658895280553007687L }
        return if (value == 0L) 1L else value
    }
    private fun nextRandom(value: Long): Long = value * 6364136223846793005L + 1442695040888963407L

    override fun close() = helper.close()
}
