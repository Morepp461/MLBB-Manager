package com.morepp461.mlbbmanager

import android.database.sqlite.SQLiteDatabase

/**
 * Stage 7 additive world, finance, history, save metadata and editor schema.
 * Immutable competition rules and official slot tables are intentionally untouched.
 */
internal object Stage7Schema {
    fun ensure(db: SQLiteDatabase) {
        val statements = listOf(
            """CREATE TABLE IF NOT EXISTS organization_ai_profiles(
                career_id INTEGER NOT NULL, organization_id TEXT NOT NULL,
                transfer_aggressiveness INTEGER NOT NULL DEFAULT 50 CHECK(transfer_aggressiveness BETWEEN 0 AND 100),
                youth_preference INTEGER NOT NULL DEFAULT 50 CHECK(youth_preference BETWEEN 0 AND 100),
                superstar_preference INTEGER NOT NULL DEFAULT 50 CHECK(superstar_preference BETWEEN 0 AND 100),
                financial_conservatism INTEGER NOT NULL DEFAULT 50 CHECK(financial_conservatism BETWEEN 0 AND 100),
                coach_stability INTEGER NOT NULL DEFAULT 50 CHECK(coach_stability BETWEEN 0 AND 100),
                academy_investment INTEGER NOT NULL DEFAULT 50 CHECK(academy_investment BETWEEN 0 AND 100),
                risk_tolerance INTEGER NOT NULL DEFAULT 50 CHECK(risk_tolerance BETWEEN 0 AND 100),
                domestic_preference INTEGER NOT NULL DEFAULT 50 CHECK(domestic_preference BETWEEN 0 AND 100),
                board_patience INTEGER NOT NULL DEFAULT 50 CHECK(board_patience BETWEEN 0 AND 100),
                rng_state INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY(career_id,organization_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS world_ticks(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, tick_date TEXT NOT NULL,
                seed INTEGER NOT NULL, engine_version TEXT NOT NULL, status TEXT NOT NULL
                    CHECK(status IN ('STARTED','COMPLETED','FAILED')),
                event_count INTEGER NOT NULL DEFAULT 0 CHECK(event_count>=0),
                created_at INTEGER NOT NULL, completed_at INTEGER,
                UNIQUE(career_id,tick_date),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS organization_prize_splits(
                career_id INTEGER NOT NULL, organization_id TEXT NOT NULL,
                player_percent INTEGER NOT NULL DEFAULT 50 CHECK(player_percent BETWEEN 0 AND 100),
                staff_percent INTEGER NOT NULL DEFAULT 10 CHECK(staff_percent BETWEEN 0 AND 100),
                updated_at INTEGER NOT NULL,
                PRIMARY KEY(career_id,organization_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
                CHECK(player_percent + staff_percent <= 100)
            )""",
            """CREATE TABLE IF NOT EXISTS season_prize_splits(
                career_id INTEGER NOT NULL, organization_id TEXT NOT NULL, season_number INTEGER NOT NULL CHECK(season_number BETWEEN 1 AND 60),
                player_percent INTEGER NOT NULL CHECK(player_percent BETWEEN 0 AND 100),
                staff_percent INTEGER NOT NULL CHECK(staff_percent BETWEEN 0 AND 100),
                locked_at INTEGER NOT NULL,
                PRIMARY KEY(career_id,organization_id,season_number),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
                CHECK(player_percent + staff_percent <= 100)
            )""",
            """CREATE TABLE IF NOT EXISTS prize_distribution_events(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, organization_id TEXT NOT NULL,
                season_number INTEGER NOT NULL CHECK(season_number BETWEEN 1 AND 60),
                source_id TEXT NOT NULL, prize_usd INTEGER NOT NULL CHECK(prize_usd>0),
                player_payout_usd INTEGER NOT NULL CHECK(player_payout_usd>=0),
                staff_payout_usd INTEGER NOT NULL CHECK(staff_payout_usd>=0),
                organization_retained_usd INTEGER NOT NULL CHECK(organization_retained_usd>=0),
                occurred_at INTEGER NOT NULL, UNIQUE(career_id,source_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS finance_ledger(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, organization_id TEXT NOT NULL,
                transaction_type TEXT NOT NULL, category TEXT NOT NULL,
                amount_usd INTEGER NOT NULL CHECK(amount_usd>0),
                direction TEXT NOT NULL CHECK(direction IN ('INCOME','EXPENSE')),
                occurred_at INTEGER NOT NULL, description TEXT NOT NULL,
                reference_type TEXT, reference_id TEXT, event_seed INTEGER,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id)
            )""",
            """CREATE TABLE IF NOT EXISTS organization_debts(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, organization_id TEXT NOT NULL, lender_name TEXT NOT NULL,
                principal_usd INTEGER NOT NULL CHECK(principal_usd>0),
                outstanding_usd INTEGER NOT NULL CHECK(outstanding_usd>=0 AND outstanding_usd<=principal_usd),
                accrued_interest_usd INTEGER NOT NULL DEFAULT 0 CHECK(accrued_interest_usd>=0),
                annual_interest_bps INTEGER NOT NULL CHECK(annual_interest_bps BETWEEN 0 AND 100000),
                payment_usd INTEGER NOT NULL CHECK(payment_usd>=0),
                starts_at INTEGER NOT NULL, maturity_at INTEGER NOT NULL,
                status TEXT NOT NULL CHECK(status IN ('ACTIVE','DELINQUENT','RESTRUCTURED','PAID','DEFAULTED')),
                last_interest_at INTEGER NOT NULL, created_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id),
                CHECK(maturity_at>=starts_at)
            )""",
            """CREATE TABLE IF NOT EXISTS debt_payments(
                id TEXT PRIMARY KEY, debt_id TEXT NOT NULL, amount_usd INTEGER NOT NULL CHECK(amount_usd>0),
                principal_usd INTEGER NOT NULL CHECK(principal_usd>=0),
                interest_usd INTEGER NOT NULL CHECK(interest_usd>=0),
                paid_at INTEGER NOT NULL,
                FOREIGN KEY(debt_id) REFERENCES organization_debts(id) ON DELETE CASCADE,
                CHECK(amount_usd=principal_usd+interest_usd)
            )""",
            """CREATE TABLE IF NOT EXISTS sponsor_deals(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, organization_id TEXT NOT NULL, sponsor_name TEXT NOT NULL,
                annual_value_usd INTEGER NOT NULL CHECK(annual_value_usd>=0),
                signing_bonus_usd INTEGER NOT NULL DEFAULT 0 CHECK(signing_bonus_usd>=0),
                target_type TEXT NOT NULL, target_value INTEGER NOT NULL DEFAULT 0,
                penalty_usd INTEGER NOT NULL DEFAULT 0 CHECK(penalty_usd>=0),
                starts_at INTEGER NOT NULL, ends_at INTEGER NOT NULL,
                status TEXT NOT NULL CHECK(status IN ('ACTIVE','COMPLETED','TERMINATED','BREACHED')),
                source_note TEXT, created_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id),
                CHECK(ends_at>=starts_at)
            )""",
            """CREATE TABLE IF NOT EXISTS sponsor_settlements(
                id TEXT PRIMARY KEY, deal_id TEXT NOT NULL, period_start INTEGER NOT NULL, period_end INTEGER NOT NULL,
                gross_payment_usd INTEGER NOT NULL CHECK(gross_payment_usd>=0),
                penalty_usd INTEGER NOT NULL CHECK(penalty_usd>=0),
                net_payment_usd INTEGER NOT NULL CHECK(net_payment_usd>=0),
                target_achieved INTEGER NOT NULL CHECK(target_achieved IN (0,1)),
                settled_at INTEGER NOT NULL, UNIQUE(deal_id,period_start,period_end),
                FOREIGN KEY(deal_id) REFERENCES sponsor_deals(id) ON DELETE CASCADE,
                CHECK(period_end>=period_start), CHECK(net_payment_usd=gross_payment_usd-penalty_usd)
            )""",
            """CREATE TABLE IF NOT EXISTS organization_financial_status(
                career_id INTEGER NOT NULL, organization_id TEXT NOT NULL, cash_balance_usd INTEGER NOT NULL DEFAULT 0,
                insolvency_days INTEGER NOT NULL DEFAULT 0 CHECK(insolvency_days>=0),
                status TEXT NOT NULL DEFAULT 'ACTIVE'
                    CHECK(status IN ('ACTIVE','WARNING','RESTRUCTURING','BANKRUPT','DISSOLVED')),
                last_review_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
                PRIMARY KEY(career_id,organization_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS world_news(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, organization_id TEXT,
                category TEXT NOT NULL, headline TEXT NOT NULL, body TEXT NOT NULL,
                occurred_at INTEGER NOT NULL, confidence INTEGER NOT NULL DEFAULT 100 CHECK(confidence BETWEEN 0 AND 100),
                is_rumor INTEGER NOT NULL DEFAULT 0 CHECK(is_rumor IN (0,1)),
                source_event_id TEXT, is_read INTEGER NOT NULL DEFAULT 0 CHECK(is_read IN (0,1)),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id)
            )""",
            """CREATE TABLE IF NOT EXISTS world_rivalries(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, team_a_id TEXT NOT NULL, team_b_id TEXT NOT NULL,
                rivalry_type TEXT NOT NULL CHECK(rivalry_type IN ('DYNAMIC','CURATED_PERMANENT')),
                intensity INTEGER NOT NULL DEFAULT 0 CHECK(intensity BETWEEN 0 AND 100),
                meetings INTEGER NOT NULL DEFAULT 0 CHECK(meetings>=0),
                finals INTEGER NOT NULL DEFAULT 0 CHECK(finals>=0),
                team_a_wins INTEGER NOT NULL DEFAULT 0 CHECK(team_a_wins>=0),
                team_b_wins INTEGER NOT NULL DEFAULT 0 CHECK(team_b_wins>=0),
                last_met_at INTEGER, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
                UNIQUE(career_id,team_a_id,team_b_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(team_a_id) REFERENCES teams(id), FOREIGN KEY(team_b_id) REFERENCES teams(id),
                CHECK(team_a_id<team_b_id)
            )""",
            """CREATE TABLE IF NOT EXISTS world_history_events(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, event_type TEXT NOT NULL,
                entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, occurred_at INTEGER NOT NULL,
                season_number INTEGER, title TEXT NOT NULL, payload_json TEXT NOT NULL,
                seed INTEGER, engine_version TEXT NOT NULL, created_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS world_awards(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, season_number INTEGER NOT NULL,
                award_key TEXT NOT NULL, recipient_type TEXT NOT NULL, recipient_id TEXT NOT NULL,
                score REAL NOT NULL, rationale TEXT NOT NULL, created_at INTEGER NOT NULL,
                UNIQUE(career_id,season_number,award_key,recipient_type,recipient_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS world_hall_of_fame(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, entity_type TEXT NOT NULL,
                entity_id TEXT NOT NULL, inducted_at INTEGER NOT NULL, score REAL NOT NULL,
                criteria_json TEXT NOT NULL, rationale TEXT NOT NULL,
                UNIQUE(career_id,entity_type,entity_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS world_records(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, record_key TEXT NOT NULL,
                entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, value REAL NOT NULL,
                achieved_at INTEGER NOT NULL, season_number INTEGER, evidence_event_id TEXT,
                UNIQUE(career_id,record_key,entity_type,entity_id,achieved_at),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS player_retirements(
                player_id TEXT NOT NULL, career_id INTEGER NOT NULL, retired_at INTEGER NOT NULL,
                age_at_retirement INTEGER NOT NULL CHECK(age_at_retirement>=0),
                reason TEXT NOT NULL, post_retirement_path TEXT NOT NULL DEFAULT 'RETIRED'
                    CHECK(post_retirement_path IN ('RETIRED','STAFF','MEDIA')),
                PRIMARY KEY(career_id,player_id),
                FOREIGN KEY(player_id) REFERENCES players(id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS retired_media_profiles(
                career_id INTEGER NOT NULL, player_id TEXT NOT NULL, display_name TEXT NOT NULL,
                country_id TEXT, popularity INTEGER NOT NULL DEFAULT 50 CHECK(popularity BETWEEN 1 AND 100),
                created_at INTEGER NOT NULL, PRIMARY KEY(career_id,player_id),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(player_id) REFERENCES players(id)
            )""",
            """CREATE TABLE IF NOT EXISTS regen_generation_log(
                id TEXT PRIMARY KEY, career_id INTEGER NOT NULL, season_number INTEGER NOT NULL CHECK(season_number BETWEEN 1 AND 100), generated_at INTEGER NOT NULL,
                seed INTEGER NOT NULL, local_count INTEGER NOT NULL DEFAULT 0 CHECK(local_count>=0),
                pro_country_count INTEGER NOT NULL DEFAULT 0 CHECK(pro_country_count>=0),
                no_pro_country_count INTEGER NOT NULL DEFAULT 0 CHECK(no_pro_country_count>=0),
                engine_version TEXT NOT NULL, UNIQUE(career_id,season_number),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS save_slots(
                save_id TEXT PRIMARY KEY, career_id INTEGER NOT NULL UNIQUE, display_name TEXT NOT NULL,
                database_package_version TEXT NOT NULL, engine_version TEXT NOT NULL,
                ruleset_snapshot_version TEXT NOT NULL, current_date TEXT, season_number INTEGER NOT NULL DEFAULT 1,
                playtime_seconds INTEGER NOT NULL DEFAULT 0 CHECK(playtime_seconds>=0),
                checksum_sha256 TEXT, last_saved_at INTEGER NOT NULL,
                autosave_frequency TEXT NOT NULL DEFAULT 'DAILY'
                    CHECK(autosave_frequency IN ('DAILY','WEEKLY','FORTNIGHTLY','OFF')),
                archive_status TEXT NOT NULL DEFAULT 'ACTIVE'
                    CHECK(archive_status IN ('ACTIVE','ARCHIVED','RECOVERY_REQUIRED')),
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS world_baselines(
                id INTEGER PRIMARY KEY CHECK(id=1), snapshot_path TEXT NOT NULL,
                checksum_sha256 TEXT NOT NULL CHECK(length(checksum_sha256)=64),
                schema_version INTEGER NOT NULL, database_package_version TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )""",
            """CREATE TABLE IF NOT EXISTS save_catalog(
                save_id TEXT PRIMARY KEY, career_id INTEGER NOT NULL UNIQUE,
                display_name TEXT NOT NULL, manager_name TEXT NOT NULL DEFAULT '',
                organization_name TEXT NOT NULL DEFAULT 'Unemployed', current_date TEXT NOT NULL DEFAULT '',
                season_number INTEGER NOT NULL DEFAULT 1, last_saved_at INTEGER NOT NULL,
                archive_status TEXT NOT NULL DEFAULT 'ACTIVE'
                    CHECK(archive_status IN ('ACTIVE','ARCHIVED','RECOVERY_REQUIRED'))
            )""",
            """CREATE TABLE IF NOT EXISTS save_snapshots(
                id TEXT PRIMARY KEY, save_id TEXT NOT NULL, snapshot_path TEXT NOT NULL,
                checksum_sha256 TEXT NOT NULL CHECK(length(checksum_sha256)=64),
                schema_version INTEGER NOT NULL, created_at INTEGER NOT NULL,
                is_known_good INTEGER NOT NULL DEFAULT 0 CHECK(is_known_good IN (0,1)),
                FOREIGN KEY(save_id) REFERENCES save_catalog(save_id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS save_event_log(
                id TEXT PRIMARY KEY, save_id TEXT NOT NULL, event_type TEXT NOT NULL,
                occurred_at INTEGER NOT NULL, payload_json TEXT NOT NULL,
                FOREIGN KEY(save_id) REFERENCES save_catalog(save_id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS editor_package_revisions(
                id TEXT PRIMARY KEY, package_id TEXT NOT NULL, revision_number INTEGER NOT NULL,
                parent_revision_id TEXT, checksum_sha256 TEXT NOT NULL CHECK(length(checksum_sha256)=64),
                manifest_json TEXT NOT NULL, validation_json TEXT NOT NULL,
                created_at INTEGER NOT NULL, author TEXT NOT NULL,
                UNIQUE(package_id,revision_number),
                FOREIGN KEY(package_id) REFERENCES database_packages(package_id),
                FOREIGN KEY(parent_revision_id) REFERENCES editor_package_revisions(id)
            )""",
            "CREATE INDEX IF NOT EXISTS idx_world_ticks_career_date ON world_ticks(career_id,tick_date)",
            "CREATE INDEX IF NOT EXISTS idx_finance_ledger_org_time ON finance_ledger(career_id,organization_id,occurred_at)",
            "CREATE INDEX IF NOT EXISTS idx_prize_distribution_season ON prize_distribution_events(career_id,organization_id,season_number)",
            "CREATE INDEX IF NOT EXISTS idx_world_news_career_time ON world_news(career_id,occurred_at)",
            "CREATE INDEX IF NOT EXISTS idx_world_history_entity ON world_history_events(career_id,entity_type,entity_id,occurred_at)",
            "CREATE INDEX IF NOT EXISTS idx_save_snapshots_recent ON save_snapshots(save_id,created_at DESC)"
        )
        statements.forEach(db::execSQL)
        // Move save history off the active-world career rows so inactive save slots
        // and their recovery chains survive switching the active world database state.
        db.execSQL("""INSERT OR IGNORE INTO save_catalog(
            save_id,career_id,display_name,manager_name,organization_name,current_date,season_number,last_saved_at,archive_status
        ) SELECT ss.save_id,ss.career_id,ss.display_name,COALESCE(mp.display_name,''),
            COALESCE(o.name,'Unemployed'),COALESCE(ss.current_date,''),ss.season_number,ss.last_saved_at,ss.archive_status
          FROM save_slots ss LEFT JOIN career_context cc ON cc.career_id=ss.career_id
          LEFT JOIN manager_profiles mp ON mp.id=cc.manager_id
          LEFT JOIN organizations o ON o.id=cc.current_organization_id""")
        rebuildSaveHistoryTable(db, "save_snapshots", """CREATE TABLE save_snapshots(
            id TEXT PRIMARY KEY, save_id TEXT NOT NULL, snapshot_path TEXT NOT NULL,
            checksum_sha256 TEXT NOT NULL CHECK(length(checksum_sha256)=64),
            schema_version INTEGER NOT NULL, created_at INTEGER NOT NULL,
            is_known_good INTEGER NOT NULL DEFAULT 0 CHECK(is_known_good IN (0,1)),
            FOREIGN KEY(save_id) REFERENCES save_catalog(save_id) ON DELETE CASCADE
        )""")
        rebuildSaveHistoryTable(db, "save_event_log", """CREATE TABLE save_event_log(
            id TEXT PRIMARY KEY, save_id TEXT NOT NULL, event_type TEXT NOT NULL,
            occurred_at INTEGER NOT NULL, payload_json TEXT NOT NULL,
            FOREIGN KEY(save_id) REFERENCES save_catalog(save_id) ON DELETE CASCADE
        )""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_save_snapshots_recent ON save_snapshots(save_id,created_at DESC)")
        // Community packages may own editable historical metadata and facilities. These
        // nullable ownership columns preserve all pre-existing bundled rows during upgrade.
        listOf("facilities", "news_items", "rivalries", "awards", "hall_of_fame_entries", "records").forEach { table ->
            ensureColumn(db, table, "source_id", "TEXT REFERENCES data_sources(source_id)")
            ensureColumn(db, table, "package_id", "TEXT REFERENCES database_packages(package_id)")
        }
    }

    private fun ensureColumn(db: SQLiteDatabase, table: String, column: String, definition: String) {
        val exists = db.rawQuery("PRAGMA table_info(\"$table\")", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(1) == column) found = true
            found
        }
        if (!exists) db.execSQL("ALTER TABLE \"$table\" ADD COLUMN \"$column\" $definition")
    }

    private fun rebuildSaveHistoryTable(db: SQLiteDatabase, table: String, createSql: String) {
        val referencesActiveSlot = db.rawQuery("PRAGMA foreign_key_list(\"$table\")", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(2) == "save_slots") found = true
            found
        }
        if (!referencesActiveSlot) return
        val legacy = "${table}_legacy_v14"
        db.execSQL("DROP TABLE IF EXISTS \"$legacy\"")
        db.execSQL("ALTER TABLE \"$table\" RENAME TO \"$legacy\"")
        db.execSQL(createSql)
        db.execSQL("INSERT OR IGNORE INTO \"$table\" SELECT * FROM \"$legacy\"")
        db.execSQL("DROP TABLE \"$legacy\"")
    }
}
