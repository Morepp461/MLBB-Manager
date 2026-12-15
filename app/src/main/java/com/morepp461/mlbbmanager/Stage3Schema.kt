package com.morepp461.mlbbmanager

import android.database.sqlite.SQLiteDatabase

/**
 * Stage 3 schema extension. Kept as a single idempotent migration so existing v2
 * careers and world data are preserved.
 */
internal object Stage3Schema {
    fun ensure(db: SQLiteDatabase) {
        val statements = listOf(
            """CREATE TABLE IF NOT EXISTS career_context(
                career_id INTEGER PRIMARY KEY,
                manager_id TEXT NOT NULL UNIQUE,
                career_mode TEXT NOT NULL CHECK(career_mode IN ('TAKE_JOB','CREATE_ORGANIZATION','UNEMPLOYED')),
                current_organization_id TEXT,
                employment_status TEXT NOT NULL CHECK(employment_status IN ('EMPLOYED','UNEMPLOYED','DISMISSED','RESIGNED')),
                background_key TEXT NOT NULL,
                background_effects_json TEXT NOT NULL,
                board_confidence INTEGER NOT NULL DEFAULT 50 CHECK(board_confidence BETWEEN 0 AND 100),
                creation_step INTEGER NOT NULL DEFAULT 2 CHECK(creation_step IN (1,2)),
                created_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(manager_id) REFERENCES manager_profiles(id),
                FOREIGN KEY(current_organization_id) REFERENCES organizations(id)
            )""",
            """CREATE TABLE IF NOT EXISTS manager_reputation(
                manager_id TEXT PRIMARY KEY,
                global_score INTEGER NOT NULL CHECK(global_score BETWEEN 0 AND 100),
                regional_score INTEGER NOT NULL CHECK(regional_score BETWEEN 0 AND 100),
                tier_score INTEGER NOT NULL CHECK(tier_score BETWEEN 0 AND 100),
                roster_building INTEGER NOT NULL CHECK(roster_building BETWEEN 0 AND 100),
                finance INTEGER NOT NULL CHECK(finance BETWEEN 0 AND 100),
                youth_development INTEGER NOT NULL CHECK(youth_development BETWEEN 0 AND 100),
                performance INTEGER NOT NULL CHECK(performance BETWEEN 0 AND 100),
                FOREIGN KEY(manager_id) REFERENCES manager_profiles(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS manager_language_profiles(
                manager_id TEXT NOT NULL,
                language_id TEXT NOT NULL,
                proficiency TEXT NOT NULL DEFAULT 'FLUENT' CHECK(proficiency IN ('BASIC','WORKING','FLUENT','NATIVE')),
                is_primary INTEGER NOT NULL DEFAULT 1 CHECK(is_primary IN (0,1)),
                PRIMARY KEY(manager_id,language_id),
                FOREIGN KEY(manager_id) REFERENCES manager_profiles(id) ON DELETE CASCADE,
                FOREIGN KEY(language_id) REFERENCES languages(id)
            )""",
            """CREATE TABLE IF NOT EXISTS manager_regional_reputation(
                manager_id TEXT NOT NULL,
                region_id TEXT NOT NULL,
                score INTEGER NOT NULL CHECK(score BETWEEN 0 AND 100),
                updated_at INTEGER NOT NULL,
                PRIMARY KEY(manager_id,region_id),
                FOREIGN KEY(manager_id) REFERENCES manager_profiles(id) ON DELETE CASCADE,
                FOREIGN KEY(region_id) REFERENCES regions(id)
            )""",
            """CREATE TABLE IF NOT EXISTS manager_tier_reputation(
                manager_id TEXT NOT NULL,
                competition_tier TEXT NOT NULL,
                score INTEGER NOT NULL CHECK(score BETWEEN 0 AND 100),
                updated_at INTEGER NOT NULL,
                PRIMARY KEY(manager_id,competition_tier),
                FOREIGN KEY(manager_id) REFERENCES manager_profiles(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS career_organization_boards(
                id TEXT PRIMARY KEY,
                career_id INTEGER NOT NULL,
                organization_id TEXT NOT NULL,
                owner_id TEXT,
                confidence INTEGER NOT NULL CHECK(confidence BETWEEN 0 AND 100),
                patience INTEGER NOT NULL CHECK(patience BETWEEN 0 AND 100),
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id),
                FOREIGN KEY(owner_id) REFERENCES owners(id),
                UNIQUE(career_id,organization_id)
            )""",
            """CREATE TABLE IF NOT EXISTS official_competition_slots(
                id TEXT PRIMARY KEY,
                competition_id TEXT NOT NULL,
                slot_key TEXT NOT NULL,
                slot_label TEXT NOT NULL,
                organization_id TEXT,
                rules_version TEXT NOT NULL,
                source_hash TEXT NOT NULL,
                is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)),
                eligibility_json TEXT NOT NULL DEFAULT '{}',
                FOREIGN KEY(competition_id) REFERENCES competitions(id),
                FOREIGN KEY(organization_id) REFERENCES organizations(id),
                UNIQUE(competition_id,slot_key,rules_version)
            )""",
            """CREATE TABLE IF NOT EXISTS career_slot_replacements(
                id TEXT PRIMARY KEY,
                career_id INTEGER NOT NULL,
                slot_id TEXT NOT NULL,
                competition_id TEXT NOT NULL,
                new_organization_id TEXT NOT NULL,
                replaced_organization_id TEXT,
                replaced_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(slot_id) REFERENCES official_competition_slots(id),
                FOREIGN KEY(competition_id) REFERENCES competitions(id),
                FOREIGN KEY(new_organization_id) REFERENCES organizations(id),
                FOREIGN KEY(replaced_organization_id) REFERENCES organizations(id),
                UNIQUE(career_id,slot_id)
            )""",
            """CREATE TABLE IF NOT EXISTS organization_board_targets(
                id TEXT PRIMARY KEY,
                career_id INTEGER NOT NULL,
                organization_id TEXT NOT NULL,
                season_number INTEGER NOT NULL CHECK(season_number BETWEEN 1 AND 60),
                target_type TEXT NOT NULL,
                target_value TEXT NOT NULL,
                rationale TEXT NOT NULL,
                status TEXT NOT NULL CHECK(status IN ('ACTIVE','ACHIEVED','FAILED','SUPERSEDED')),
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id)
            )""",
            """CREATE TABLE IF NOT EXISTS owner_profiles(
                owner_id TEXT PRIMARY KEY,
                personality_key TEXT NOT NULL,
                FOREIGN KEY(owner_id) REFERENCES owners(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS organization_startup_profiles(
                organization_id TEXT PRIMARY KEY,
                initial_capital_usd INTEGER NOT NULL CHECK(initial_capital_usd>0),
                created_at INTEGER NOT NULL,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS organization_branding(
                organization_id TEXT PRIMARY KEY,
                logo_uri TEXT,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(organization_id) REFERENCES organizations(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS organization_creation_steps(
                career_id INTEGER PRIMARY KEY,
                organization_id TEXT NOT NULL,
                identity_step_status TEXT NOT NULL CHECK(identity_step_status IN ('COMPLETE')),
                roster_staff_step_status TEXT NOT NULL CHECK(roster_staff_step_status IN ('PENDING_STAGE_4','IN_PROGRESS','COMPLETE')),
                first_team_id TEXT NOT NULL,
                academy_team_id TEXT NOT NULL,
                owner_id TEXT NOT NULL,
                first_team_roster_target INTEGER NOT NULL DEFAULT 6 CHECK(first_team_roster_target BETWEEN 6 AND 10),
                academy_roster_target INTEGER NOT NULL DEFAULT 6 CHECK(academy_roster_target BETWEEN 6 AND 10),
                first_team_staff_plan TEXT NOT NULL DEFAULT 'Pending Stage 4',
                academy_staff_plan TEXT NOT NULL DEFAULT 'Pending Stage 4',
                created_at INTEGER NOT NULL,
                FOREIGN KEY(career_id) REFERENCES careers(id) ON DELETE CASCADE,
                FOREIGN KEY(organization_id) REFERENCES organizations(id),
                FOREIGN KEY(first_team_id) REFERENCES teams(id),
                FOREIGN KEY(academy_team_id) REFERENCES teams(id),
                FOREIGN KEY(owner_id) REFERENCES owners(id)
            )""",
            """CREATE TABLE IF NOT EXISTS job_offer_terms(
                offer_id TEXT PRIMARY KEY,
                contract_seasons INTEGER NOT NULL CHECK(contract_seasons BETWEEN 1 AND 6),
                signing_bonus_usd INTEGER NOT NULL DEFAULT 0 CHECK(signing_bonus_usd>=0),
                performance_bonus_usd INTEGER NOT NULL DEFAULT 0 CHECK(performance_bonus_usd>=0),
                dismissal_compensation_usd INTEGER NOT NULL DEFAULT 0 CHECK(dismissal_compensation_usd>=0),
                bonus_conditions_json TEXT NOT NULL DEFAULT '{}',
                FOREIGN KEY(offer_id) REFERENCES job_offers(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS manager_contract_terms(
                contract_id TEXT PRIMARY KEY,
                contract_seasons INTEGER NOT NULL CHECK(contract_seasons BETWEEN 1 AND 6),
                signing_bonus_usd INTEGER NOT NULL DEFAULT 0 CHECK(signing_bonus_usd>=0),
                performance_bonus_usd INTEGER NOT NULL DEFAULT 0 CHECK(performance_bonus_usd>=0),
                dismissal_compensation_usd INTEGER NOT NULL DEFAULT 0 CHECK(dismissal_compensation_usd>=0),
                bonus_conditions_json TEXT NOT NULL DEFAULT '{}',
                FOREIGN KEY(contract_id) REFERENCES manager_contracts(id) ON DELETE CASCADE
            )""",
            """CREATE TABLE IF NOT EXISTS manager_contract_settlements(
                id TEXT PRIMARY KEY,
                contract_id TEXT NOT NULL,
                manager_id TEXT NOT NULL,
                organization_id TEXT NOT NULL,
                settlement_type TEXT NOT NULL CHECK(settlement_type IN ('DISMISSAL_COMPENSATION')),
                amount_usd INTEGER NOT NULL CHECK(amount_usd>=0),
                reason TEXT NOT NULL,
                paid_at INTEGER NOT NULL,
                FOREIGN KEY(contract_id) REFERENCES manager_contracts(id),
                FOREIGN KEY(manager_id) REFERENCES manager_profiles(id),
                FOREIGN KEY(organization_id) REFERENCES organizations(id)
            )""",
            "CREATE INDEX IF NOT EXISTS idx_career_context_org ON career_context(current_organization_id,employment_status)",
            "CREATE INDEX IF NOT EXISTS idx_career_boards_career ON career_organization_boards(career_id,organization_id)",
            "CREATE INDEX IF NOT EXISTS idx_board_target_career ON organization_board_targets(career_id,season_number,status)",
            "CREATE INDEX IF NOT EXISTS idx_official_slots_competition ON official_competition_slots(competition_id,is_active)"
        )
        statements.forEach(db::execSQL)
        db.execSQL(
            "INSERT OR IGNORE INTO migration_history(version,description,applied_at,checksum) VALUES(4,?,?,?)",
            arrayOf("GM career and organization management", System.currentTimeMillis(), "stage3-career-org-v2")
        )
    }
}
