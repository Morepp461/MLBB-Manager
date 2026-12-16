package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.util.UUID

data class CareerStartOptions(
    val managerName: String,
    val birthDate: String?,
    val countryId: String?,
    val background: String,
    val difficulty: String,
    val mode: String,
    val primaryLanguageId: String = "id",
    val organizationId: String? = null,
    val organizationName: String? = null,
    val organizationShortName: String? = null,
    val organizationCountryId: String? = null,
    val organizationLogoUri: String? = null,
    val competitionId: String? = null,
    val slotId: String? = null,
    val ownerName: String? = null,
    val ownerPersonality: String = "BALANCED",
    val initialCapitalUsd: Long = 0,
    val boardTargetType: String = "TOP_HALF",
    val boardTargetValue: String = "Top half",
    val boardRationale: String = "Build a stable and competitive organization.",
    val firstTeamRosterTarget: Int = 6,
    val academyRosterTarget: Int = 6,
    val firstTeamStaffPlan: String = "Pending Stage 4",
    val academyStaffPlan: String = "Pending Stage 4",
    val initialSalaryUsd: Long = 0,
    val initialContractSeasons: Int = 1,
    val initialSigningBonusUsd: Long = 0,
    val initialPerformanceBonusUsd: Long = 0,
    val initialDismissalCompensationUsd: Long = 0
)

data class CareerOrganizationOption(val id: String, val name: String, val countryName: String, val ownerName: String?)
data class CareerCompetitionOption(val id: String, val name: String)
data class CareerSlotOption(val id: String, val label: String, val currentOrganization: String?)
data class CareerSaveSummary(val careerId: Long, val saveId: String, val displayName: String, val managerName: String, val organizationName: String, val currentDate: String, val seasonNumber: Int, val lastSavedAt: Long, val archiveStatus: String)
private data class OfficialSlotData(val competitionId: String, val organizationId: String?, val label: String, val eligibilityJson: String, val sourceHash: String)
data class CareerJobOffer(val id: String, val organizationName: String, val salaryUsd: Long, val expiresAt: Long, val contractSeasons: Int, val signingBonusUsd: Long, val performanceBonusUsd: Long, val dismissalCompensationUsd: Long)
data class CareerBoardDirective(val targetType: String,val targetValue: String,val rationale: String,val seasonNumber: Int,val status: String,val updatedAt: Long)
data class CareerHome(
    val careerId: Long,
    val managerName: String,
    val background: String,
    val difficulty: String,
    val mode: String,
    val employmentStatus: String,
    val organizationName: String?,
    val ownerName: String?,
    val boardConfidence: Int,
    val target: String?,
    val creationStep: Int,
    val firstTeamRosterTarget: Int?,
    val academyRosterTarget: Int?,
    val firstTeamStaffPlan: String?,
    val academyStaffPlan: String?,
    val globalReputation: Int,
    val regionalReputation: Int,
    val rosterBuilding: Int,
    val financeKnowledge: Int,
    val youthDevelopment: Int,
    val performanceKnowledge: Int,
    val activeSalaryUsd: Long?,
    val activeContractEndsAt: Long?,
    val activeContractSeasons: Int?,
    val activeSigningBonusUsd: Long?,
    val activePerformanceBonusUsd: Long?,
    val activeDismissalCompensationUsd: Long?,
    val tierReputation: Int,
    val birthDate: String?,
    val countryName: String?,
    val ownerPersonality: String?,
    val startingCapitalUsd: Long?,
    val organizationLogoUri: String?,
    val primaryLanguageName: String
)

class CareerManagementStore(context: Context) : GameDatabase(context) {
    private val appContext = context.applicationContext
    init { Stage3Schema.ensure(writableDatabase) }

    fun organizations(): List<CareerOrganizationOption> {
        val result = mutableListOf<CareerOrganizationOption>()
        readableDatabase.rawQuery(
            """SELECT o.id,o.name,COALESCE(c.name,'Unknown'),
               (SELECT ow.display_name FROM ownership_history oh JOIN owners ow ON ow.id=oh.owner_id
                WHERE oh.organization_id=o.id AND oh.ends_at IS NULL ORDER BY oh.starts_at DESC LIMIT 1)
               FROM organizations o LEFT JOIN countries c ON c.id=o.country_id
               WHERE EXISTS(SELECT 1 FROM teams t WHERE t.organization_id=o.id AND t.team_type='FIRST' AND t.is_active=1)
               ORDER BY o.name COLLATE NOCASE""", null
        ).use { c -> while (c.moveToNext()) result += CareerOrganizationOption(c.getString(0),c.getString(1),c.getString(2),c.getString(3)) }
        return result
    }

    fun competitions(): List<CareerCompetitionOption> {
        val result = mutableListOf<CareerCompetitionOption>()
        readableDatabase.rawQuery("SELECT id,name FROM competitions WHERE is_active=1 ORDER BY name",null)
            .use { c -> while(c.moveToNext()) result += CareerCompetitionOption(c.getString(0),c.getString(1)) }
        return result
    }

    fun slots(competitionId: String): List<CareerSlotOption> {
        val result = mutableListOf<CareerSlotOption>()
        readableDatabase.rawQuery(
            """SELECT s.id,s.slot_label,o.name FROM official_competition_slots s
               JOIN competitions cp ON cp.id=s.competition_id AND cp.is_active=1
               JOIN competition_rules r ON r.competition_id=s.competition_id
                 AND r.rules_version=s.rules_version AND r.is_official=1
               LEFT JOIN organizations o ON o.id=s.organization_id
               WHERE s.competition_id=? AND s.is_active=1 ORDER BY s.slot_label""",
            arrayOf(competitionId)
        ).use { c -> while(c.moveToNext()) result += CareerSlotOption(c.getString(0),c.getString(1),c.getString(2)) }
        return result
    }

    fun countries(): List<Pair<String,String>> {
        val result=mutableListOf<Pair<String,String>>()
        readableDatabase.rawQuery("SELECT id,name FROM countries ORDER BY name",null)
            .use { c -> while(c.moveToNext()) result += c.getString(0) to c.getString(1) }
        return result
    }

    fun languages(): List<Pair<String,String>> {
        val result=mutableListOf<Pair<String,String>>()
        readableDatabase.rawQuery("SELECT id,name FROM languages ORDER BY name",null)
            .use { c -> while(c.moveToNext()) result += c.getString(0) to c.getString(1) }
        return result
    }

    fun startCareer(options: CareerStartOptions): CareerHome {
        require(options.managerName.trim().length in 1..80) { "GM name must contain 1–80 characters." }
        require(options.difficulty in DIFFICULTIES) { "Unsupported difficulty." }
        require(options.background in BACKGROUNDS) { "Unsupported GM background." }
        require(options.mode in MODES) { "Unsupported career start mode." }
        if(options.mode!="UNEMPLOYED") {
            require(options.initialSalaryUsd>0 && options.initialContractSeasons in 1..6) { "An employed career requires a salary and a 1–6 season GM contract." }
            require(options.initialSigningBonusUsd>=0 && options.initialPerformanceBonusUsd>=0 && options.initialDismissalCompensationUsd>=0) { "Contract bonuses and compensation cannot be negative." }
        }
        val gmBirthDate=requireNotNull(options.birthDate) { "GM birth date is required." }
        val parsedBirthDate=runCatching { java.time.LocalDate.parse(gmBirthDate) }.getOrElse { throw IllegalArgumentException("Birth date must use YYYY-MM-DD.") }
        require(!parsedBirthDate.isAfter(java.time.LocalDate.now())) { "GM birth date cannot be in the future." }
        val gmCountry=requireNotNull(options.countryId) { "GM nationality is required." }
        require(exists(readableDatabase,"SELECT 1 FROM countries WHERE id=?",arrayOf(gmCountry))) { "Unknown GM country." }
        require(exists(readableDatabase,"SELECT 1 FROM languages WHERE id=?",arrayOf(options.primaryLanguageId))) { "Unknown GM primary language." }
        Stage7SystemsStore(appContext).use { it.resetToWorldBaselineIfSavesExist() }
        val db=writableDatabase
        db.beginTransaction()
        try {
            val now=System.currentTimeMillis()
            val managerId=id("gm")
            val effects=backgroundEffects(options.background)
            db.insertOrThrow("manager_profiles",null,ContentValues().apply {
                put("id",managerId); put("display_name",options.managerName.trim())
                put("birth_date",options.birthDate); put("country_id",options.countryId)
                put("background_key",options.background); put("difficulty",options.difficulty)
            })
            db.insertOrThrow("manager_language_profiles",null,ContentValues().apply {
                put("manager_id",managerId); put("language_id",options.primaryLanguageId); put("proficiency","FLUENT"); put("is_primary",1)
            })
            val reputation=backgroundStats(options.background)
            db.insertOrThrow("manager_reputation",null,ContentValues().apply {
                put("manager_id",managerId); put("global_score",reputation[0]); put("regional_score",reputation[1])
                put("tier_score",reputation[2]); put("roster_building",reputation[3]); put("finance",reputation[4])
                put("youth_development",reputation[5]); put("performance",reputation[6])
            })
            val homeRegion=options.countryId?.let { queryString(db,"SELECT region_id FROM countries WHERE id=?",arrayOf(it)) }
            if(homeRegion!=null) db.insertOrThrow("manager_regional_reputation",null,ContentValues().apply {
                put("manager_id",managerId); put("region_id",homeRegion); put("score",reputation[1]); put("updated_at",now)
            })
            db.rawQuery("SELECT DISTINCT tier FROM competitions WHERE is_active=1",null).use { tiers ->
                while(tiers.moveToNext()) db.insertOrThrow("manager_tier_reputation",null,ContentValues().apply {
                    put("manager_id",managerId); put("competition_tier",tiers.getString(0))
                    put("score",reputation[2]); put("updated_at",now)
                })
            }
            var organizationId: String?=null
            var organizationName: String?=null
            var creationStep=2
            var createdTeams: Pair<String,String>? = null
            var createdOwnerId: String? = null
            var selectedSlotData: OfficialSlotData? = null
            var selectedSlotId: String? = null
            when(options.mode) {
                "TAKE_JOB" -> {
                    val selected=requireNotNull(options.organizationId) { "Select an active organization." }
                    require(!exists(db,"SELECT 1 FROM career_context WHERE current_organization_id=? AND employment_status='EMPLOYED' LIMIT 1",arrayOf(selected))) {
                        "This organization is already assigned to another active career save. Choose another organization to keep career worlds isolated."
                    }
                    organizationName=queryString(db,"SELECT name FROM organizations WHERE id=? AND EXISTS(SELECT 1 FROM teams WHERE organization_id=? AND team_type='FIRST' AND is_active=1)",arrayOf(selected,selected))
                        ?: error("Selected organization is not available for a new career.")
                    organizationId=selected
                }
                "CREATE_ORGANIZATION" -> {
                    val name=options.organizationName?.trim().orEmpty()
                    require(name.length in 2..100) { "Organization name must contain 2–100 characters." }
                    require(options.ownerName?.trim()?.length?.let { it in 1..80 } == true) { "Owner name must contain 1–80 characters." }
                    require(options.boardTargetType in BOARD_TARGETS && options.boardTargetValue.isNotBlank() && options.boardRationale.isNotBlank()) { "A valid owner/board target is required." }
                    require(options.ownerPersonality in OWNER_PERSONALITIES && options.initialCapitalUsd>0) { "Select a valid owner personality and positive starting capital." }
                    require(options.organizationLogoUri==null || android.net.Uri.parse(options.organizationLogoUri).scheme in setOf("content","file")) { "Organization logo must be a local image reference." }
                    require(options.firstTeamRosterTarget in 6..10 && options.academyRosterTarget in 6..10) { "First team and academy roster plans must each be 6–10 players." }
                    require(options.firstTeamStaffPlan.isNotBlank() && options.academyStaffPlan.isNotBlank()) { "Separate first-team and academy staff plans are required." }
                    val country=requireNotNull(options.organizationCountryId ?: options.countryId) { "Select the organization's country." }
                    require(exists(db,"SELECT 1 FROM countries WHERE id=?",arrayOf(country))) { "Unknown country." }
                    val competition=requireNotNull(options.competitionId) { "Select a competition." }
                    require(exists(db,"SELECT 1 FROM competitions WHERE id=? AND is_active=1",arrayOf(competition))) { "Competition is not active." }
                    val slot=requireNotNull(options.slotId) { "Select an official competition slot." }
                    val slotData=db.rawQuery(
                        """SELECT s.competition_id,s.organization_id,s.slot_label,s.eligibility_json,s.source_hash FROM official_competition_slots s
                           JOIN competition_rules r ON r.competition_id=s.competition_id
                             AND r.rules_version=s.rules_version AND r.is_official=1
                           WHERE s.id=? AND s.is_active=1""",
                        arrayOf(slot)
                    ).use { c -> if(c.moveToFirst()) OfficialSlotData(c.getString(0),if(c.isNull(1)) null else c.getString(1),c.getString(2),c.getString(3),c.getString(4)) else null }
                        ?: error("The selected official slot is no longer available.")
                    require(slotData.competitionId==competition) { "The selected slot does not belong to this competition." }
                    require(slotData.label.isNotBlank()) { "Official slot label is invalid." }
                    require(slotData.sourceHash.matches(Regex("(?i)^[0-9a-f]{64}$"))) { "Official slot source hash is invalid." }
                    val eligibility=JSONObject(slotData.eligibilityJson)
                    val requiredCountry=eligibility.optString("required_country_id").takeIf { it.isNotBlank() }
                    require(requiredCountry==null || requiredCountry==country) { "The organization does not meet this slot's country eligibility." }
                    val allowedCountries=eligibility.optJSONArray("allowed_country_ids")
                    if(allowedCountries!=null && allowedCountries.length()>0) {
                        require((0 until allowedCountries.length()).any { allowedCountries.optString(it)==country }) { "The organization's country is not eligible for this slot." }
                    }
                    val requiredRegion=eligibility.optString("required_region_id").takeIf { it.isNotBlank() }
                    val organizationRegion=queryString(db,"SELECT region_id FROM countries WHERE id=?",arrayOf(country))
                    require(requiredRegion==null || requiredRegion==organizationRegion) { "The organization does not meet this slot's regional affiliation." }
                    val allowedRegions=eligibility.optJSONArray("allowed_region_ids")
                    if(allowedRegions!=null && allowedRegions.length()>0) {
                        require(organizationRegion!=null && (0 until allowedRegions.length()).any { allowedRegions.optString(it)==organizationRegion }) { "The organization's region is not affiliated with this slot." }
                    }
                    val now=System.currentTimeMillis()
                    organizationId=id("org")
                    organizationName=name
                    db.insertOrThrow("organizations",null,ContentValues().apply {
                        put("id",organizationId); put("name",name); put("short_name",options.organizationShortName?.trim()?.takeIf{it.isNotEmpty()})
                        put("country_id",country); put("founded_year",java.time.Year.now().value); put("is_fictional",1)
                    })
                    val ownerId=id("owner")
                    db.insertOrThrow("owners",null,ContentValues().apply { put("id",ownerId); put("display_name",options.ownerName.trim()); put("country_id",country) })
                    db.insertOrThrow("owner_profiles",null,ContentValues().apply {
                        put("owner_id",ownerId); put("personality_key",options.ownerPersonality)
                    })
                    db.insertOrThrow("organization_startup_profiles",null,ContentValues().apply {
                        put("organization_id",organizationId); put("initial_capital_usd",options.initialCapitalUsd); put("created_at",now)
                    })
                    db.insertOrThrow("organization_branding",null,ContentValues().apply {
                        put("organization_id",organizationId); put("logo_uri",options.organizationLogoUri); put("created_at",now)
                    })
                    db.insertOrThrow("ownership_history",null,ContentValues().apply {
                        put("id",id("ownership")); put("organization_id",organizationId); put("owner_id",ownerId)
                        put("starts_at",now); put("share_percent",100.0)
                    })
                    val firstTeam=id("team")
                    val academyTeam=id("team")
                    db.insertOrThrow("teams",null,ContentValues().apply { put("id",firstTeam); put("organization_id",organizationId); put("name","$name"); put("team_type","FIRST"); put("country_id",country); put("is_active",1) })
                    db.insertOrThrow("teams",null,ContentValues().apply { put("id",academyTeam); put("organization_id",organizationId); put("name","$name Academy"); put("team_type","ACADEMY"); put("country_id",country); put("is_active",1) })
                    selectedSlotData=slotData
                    selectedSlotId=slot
                    createdTeams=firstTeam to academyTeam
                    createdOwnerId=ownerId
                    creationStep=2
                }
                "UNEMPLOYED" -> { organizationName=null }
            }
            val careerOrgLabel=organizationName ?: "Unemployed"
            val careerId=db.insertOrThrow("careers",null,ContentValues().apply {
                put("manager_name",options.managerName.trim()); put("organization_name",careerOrgLabel)
                put("difficulty",options.difficulty); put("created_at",now)
            })
            if(options.mode=="CREATE_ORGANIZATION") {
                val slotData=requireNotNull(selectedSlotData)
                val slot=requireNotNull(selectedSlotId)
                val teams=requireNotNull(createdTeams)
                val owner=requireNotNull(createdOwnerId)
                db.insertOrThrow("career_slot_replacements",null,ContentValues().apply {
                    put("id",id("slot-replacement")); put("career_id",careerId); put("slot_id",slot)
                    put("competition_id",slotData.competitionId); put("new_organization_id",organizationId)
                    put("replaced_organization_id",slotData.organizationId); put("replaced_at",now)
                })
                db.insertOrThrow("organization_creation_steps",null,ContentValues().apply {
                    put("career_id",careerId); put("organization_id",organizationId); put("identity_step_status","COMPLETE")
                    put("roster_staff_step_status","PENDING_STAGE_4"); put("first_team_id",teams.first)
                    put("academy_team_id",teams.second); put("owner_id",owner)
                    put("first_team_roster_target",options.firstTeamRosterTarget); put("academy_roster_target",options.academyRosterTarget)
                    put("first_team_staff_plan",options.firstTeamStaffPlan.trim()); put("academy_staff_plan",options.academyStaffPlan.trim()); put("created_at",now)
                })

            }
            val activePackageVersion=queryString(db,"SELECT version FROM database_packages WHERE is_active=1 ORDER BY created_at DESC LIMIT 1", emptyArray()) ?: "bundled"
            val rulesetSnapshot=selectedSlotId?.let { "slot:$it" } ?: "baseline"
            val saveDisplayName = options.managerName.trim() + " - " + careerOrgLabel
            db.insertOrThrow("save_slots",null,ContentValues().apply {
                put("save_id","career-$careerId"); put("career_id",careerId)
                put("display_name",saveDisplayName)
                put("database_package_version",activePackageVersion); put("engine_version","stage7-world-v1")
                put("ruleset_snapshot_version",rulesetSnapshot); put("current_date",java.time.LocalDate.now().toString())
                put("season_number",1); put("last_saved_at",now); put("archive_status","ACTIVE")
            })
            db.insertOrThrow("save_catalog",null,ContentValues().apply {
                put("save_id","career-$careerId"); put("career_id",careerId); put("display_name",saveDisplayName)
                put("manager_name",options.managerName.trim()); put("organization_name",careerOrgLabel)
                put("current_date",java.time.LocalDate.now().toString()); put("season_number",1)
                put("last_saved_at",now); put("archive_status","ACTIVE")
            })
            db.insertOrThrow("career_context",null,ContentValues().apply {
                put("career_id",careerId); put("manager_id",managerId); put("career_mode",options.mode)
                put("current_organization_id",organizationId); put("employment_status",if(organizationId==null) "UNEMPLOYED" else "EMPLOYED")
                put("background_key",options.background); put("background_effects_json",effects)
                put("board_confidence",difficultyBoardConfidence(options.difficulty)); put("creation_step",creationStep); put("created_at",now)
            })
            if(organizationId!=null) {
                val contractId=id("gm-contract")
                val contractStart=now
                db.insertOrThrow("manager_contracts",null,ContentValues().apply {
                    put("id",contractId); put("manager_id",managerId); put("organization_id",organizationId)
                    put("starts_at",contractStart); putNull("ends_at"); put("salary_usd",options.initialSalaryUsd)
                })
                db.insertOrThrow("manager_contract_terms",null,ContentValues().apply {
                    put("contract_id",contractId); put("contract_seasons",options.initialContractSeasons)
                    put("signing_bonus_usd",options.initialSigningBonusUsd)
                    put("performance_bonus_usd",options.initialPerformanceBonusUsd)
                    put("dismissal_compensation_usd",options.initialDismissalCompensationUsd)
                })
            }
            if(organizationId!=null) {
                val currentOwnerId=createdOwnerId ?: queryString(db,
                    "SELECT owner_id FROM ownership_history WHERE organization_id=? AND ends_at IS NULL ORDER BY starts_at DESC LIMIT 1",
                    arrayOf(organizationId))
                db.insertOrThrow("career_organization_boards",null,ContentValues().apply {
                    put("id",id("board")); put("career_id",careerId); put("organization_id",organizationId)
                    put("owner_id",currentOwnerId); put("confidence",difficultyBoardConfidence(options.difficulty))
                    put("patience",when(options.difficulty) { "Noob" -> 80; "Medium" -> 60; "Proplayer" -> 40; else -> 25 })
                    put("created_at",now); put("updated_at",now)
                })
            }
            if(organizationId!=null) {
                db.insertOrThrow("organization_board_targets",null,ContentValues().apply {
                    put("id",id("target")); put("career_id",careerId); put("organization_id",organizationId)
                    put("season_number",1); put("target_type",options.boardTargetType); put("target_value",options.boardTargetValue)
                    put("rationale",options.boardRationale); put("status","ACTIVE"); put("created_at",now); put("updated_at",now)
                })
            }
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","CAREER_STARTED")
                put("occurred_at",now); put("payload_json","""{"mode":"${options.mode}","background":"${options.background}","difficulty":"${options.difficulty}"}""")
            })
            db.setTransactionSuccessful()
            return home(db,careerId)
        } finally { db.endTransaction() }
    }

    fun careerSaves(): List<CareerSaveSummary> {
        val result = mutableListOf<CareerSaveSummary>()
        readableDatabase.rawQuery(
            """SELECT career_id,save_id,display_name,manager_name,organization_name,
                      current_date,season_number,last_saved_at,archive_status
               FROM save_catalog ORDER BY last_saved_at DESC,career_id DESC""",
            null
        ).use { cur ->
            while (cur.moveToNext()) result += CareerSaveSummary(
                cur.getLong(0),cur.getString(1),cur.getString(2),cur.getString(3),cur.getString(4),
                cur.getString(5),cur.getInt(6),cur.getLong(7),cur.getString(8)
            )
        }
        return result
    }

    fun loadCareer(careerId: Long): CareerHome {
        val catalog = readableDatabase.rawQuery(
            "SELECT save_id FROM save_catalog WHERE career_id=?", arrayOf(careerId.toString())
        ).use { if (it.moveToFirst()) it.getString(0) else null }
        require(catalog != null) { "Career save was not found in the local save catalog." }
        val snapshotCount = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf(catalog)
        ).use { it.moveToFirst(); it.getInt(0) }
        if (snapshotCount > 0) Stage7SystemsStore(appContext).use { it.recoverLatestKnownGoodSnapshot(careerId) }
        require(exists(readableDatabase, "SELECT 1 FROM career_context WHERE career_id=?", arrayOf(careerId.toString()))) {
            "Career snapshot could not restore its manager profile."
        }
        val now = System.currentTimeMillis()
        writableDatabase.update("save_catalog", ContentValues().apply { put("last_saved_at", now) }, "career_id=?", arrayOf(careerId.toString()))
        writableDatabase.update("save_slots", ContentValues().apply { put("last_saved_at", now) }, "career_id=?", arrayOf(careerId.toString()))
        return home(readableDatabase, careerId)
    }

    fun resumeMostRecentCareer(): CareerHome? {
        val selected = readableDatabase.rawQuery(
            "SELECT career_id,save_id FROM save_catalog ORDER BY last_saved_at DESC,career_id DESC LIMIT 1", null
        ).use { if (it.moveToFirst()) it.getLong(0) to it.getString(1) else null } ?: return null
        val snapshotCount = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM save_snapshots WHERE save_id=?", arrayOf(selected.second)
        ).use { it.moveToFirst(); it.getInt(0) }
        if (snapshotCount > 0) Stage7SystemsStore(appContext).use { it.recoverLatestKnownGoodSnapshot(selected.first) }
        require(exists(readableDatabase, "SELECT 1 FROM career_context WHERE career_id=?", arrayOf(selected.first.toString()))) {
            "The most recent career has no recoverable manager profile."
        }
        val now = System.currentTimeMillis()
        writableDatabase.update("save_catalog", ContentValues().apply { put("last_saved_at", now) }, "career_id=?", arrayOf(selected.first.toString()))
        writableDatabase.update("save_slots", ContentValues().apply { put("last_saved_at", now) }, "career_id=?", arrayOf(selected.first.toString()))
        return home(readableDatabase, selected.first)
    }

    fun home(): CareerHome? {
        val id=readableDatabase.rawQuery("SELECT career_id FROM save_catalog ORDER BY last_saved_at DESC,career_id DESC LIMIT 1",null).use { if(it.moveToFirst()) it.getLong(0) else null } ?: return null
        return if (exists(readableDatabase, "SELECT 1 FROM career_context WHERE career_id=?", arrayOf(id.toString()))) home(readableDatabase,id) else null
    }

    private fun expireJobOffers(db: SQLiteDatabase, now: Long) {
        db.execSQL("UPDATE job_offers SET status='EXPIRED' WHERE status='PENDING' AND expires_at<?",arrayOf(now))
        db.execSQL("""UPDATE job_applications SET status='EXPIRED'
            WHERE status='OFFERED' AND EXISTS(
                SELECT 1 FROM job_offers jo
                WHERE jo.manager_id=job_applications.manager_id
                  AND jo.organization_id=job_applications.organization_id
                  AND jo.status='EXPIRED'
            )""")
    }

    fun applyForJob(careerId: Long, organizationId: String) {
        val db=writableDatabase; db.beginTransaction()
        try {
            expireJobOffers(db,System.currentTimeMillis())
            val manager=queryString(db,"SELECT manager_id FROM career_context WHERE career_id=? AND employment_status IN ('UNEMPLOYED','RESIGNED','DISMISSED')",arrayOf(careerId.toString()))
                ?: error("Only an unemployed GM can apply for a job.")
            require(exists(db,"SELECT 1 FROM organizations o WHERE o.id=? AND EXISTS(SELECT 1 FROM teams t WHERE t.organization_id=o.id AND t.team_type='FIRST' AND t.is_active=1)",arrayOf(organizationId))) { "Organization is not hiring or unavailable." }
            require(!exists(db,"SELECT 1 FROM job_applications WHERE manager_id=? AND organization_id=? AND status IN ('PENDING','OFFERED')",arrayOf(manager,organizationId))) { "An active application already exists for this organization." }
            val applicationId=id("application")
            val appliedAt=System.currentTimeMillis()
            db.insertOrThrow("job_applications",null,ContentValues().apply {
                put("id",applicationId); put("manager_id",manager); put("organization_id",organizationId)
                put("applied_at",appliedAt); put("status","PENDING")
            })
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","JOB_APPLICATION_SUBMITTED")
                put("occurred_at",appliedAt); put("payload_json",JSONObject().put("application_id",applicationId).put("organization_id",organizationId).toString())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun issueJobOffer(careerId: Long, applicationId: String, salaryUsd: Long, expiresAt: Long, contractSeasons: Int = 1, signingBonusUsd: Long = 0, performanceBonusUsd: Long = 0, dismissalCompensationUsd: Long = 0): String {
        require(salaryUsd > 0 && signingBonusUsd >= 0 && performanceBonusUsd >= 0 && dismissalCompensationUsd >= 0) { "Contract compensation cannot be negative." }
        require(contractSeasons in 1..6) { "GM contracts must last 1–6 seasons." }
        require(expiresAt > System.currentTimeMillis()) { "Offer expiry must be in the future." }
        val db=writableDatabase; db.beginTransaction()
        try {
            val manager=queryString(db,"SELECT manager_id FROM career_context WHERE career_id=?",arrayOf(careerId.toString()))
                ?: error("Career not found.")
            val organization=db.rawQuery("SELECT organization_id FROM job_applications WHERE id=? AND manager_id=? AND status='PENDING'",arrayOf(applicationId,manager))
                .use { if(it.moveToFirst()) it.getString(0) else null } ?: error("Pending application not found.")
            val offerId=id("job-offer")
            db.insertOrThrow("job_offers",null,ContentValues().apply {
                put("id",offerId); put("manager_id",manager); put("organization_id",organization)
                put("offered_at",System.currentTimeMillis()); put("expires_at",expiresAt)
                put("salary_usd",salaryUsd); put("status","PENDING")
            })
            db.insertOrThrow("job_offer_terms",null,ContentValues().apply {
                put("offer_id",offerId); put("contract_seasons",contractSeasons)
                put("signing_bonus_usd",signingBonusUsd); put("performance_bonus_usd",performanceBonusUsd)
                put("dismissal_compensation_usd",dismissalCompensationUsd)
            })
            db.execSQL("UPDATE job_applications SET status='OFFERED' WHERE id=?",arrayOf(applicationId))
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","JOB_OFFER_RECEIVED")
                put("occurred_at",System.currentTimeMillis()); put("payload_json",JSONObject().put("offer_id",offerId).put("application_id",applicationId).toString())
            })
            db.setTransactionSuccessful()
            return offerId
        } finally { db.endTransaction() }
    }

    fun pendingJobOffers(careerId: Long): List<CareerJobOffer> {
        val db=writableDatabase
        db.beginTransaction()
        try {
            expireJobOffers(db,System.currentTimeMillis())
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        val manager=queryString(readableDatabase,"SELECT manager_id FROM career_context WHERE career_id=?",arrayOf(careerId.toString())) ?: return emptyList()
        val result=mutableListOf<CareerJobOffer>()
        readableDatabase.rawQuery(
            """SELECT jo.id,o.name,jo.salary_usd,jo.expires_at,COALESCE(jt.contract_seasons,1),
               COALESCE(jt.signing_bonus_usd,0),COALESCE(jt.performance_bonus_usd,0),COALESCE(jt.dismissal_compensation_usd,0)
               FROM job_offers jo JOIN organizations o ON o.id=jo.organization_id
               LEFT JOIN job_offer_terms jt ON jt.offer_id=jo.id
               WHERE jo.manager_id=? AND jo.status='PENDING' AND jo.expires_at>=?
               ORDER BY jo.offered_at DESC""",arrayOf(manager,System.currentTimeMillis().toString())
        ).use { c -> while(c.moveToNext()) result += CareerJobOffer(c.getString(0),c.getString(1),c.getLong(2),c.getLong(3),c.getInt(4),c.getLong(5),c.getLong(6),c.getLong(7)) }
        return result
    }

    fun acceptJobOffer(careerId: Long, offerId: String) {
        val db=writableDatabase; db.beginTransaction()
        try {
            expireJobOffers(db,System.currentTimeMillis())
            val context=db.rawQuery("SELECT manager_id,employment_status FROM career_context WHERE career_id=?",arrayOf(careerId.toString())).use {
                if(it.moveToFirst()) it.getString(0) to it.getString(1) else null
            } ?: error("Career not found.")
            require(context.second in setOf("UNEMPLOYED","RESIGNED","DISMISSED")) { "GM must be unemployed to accept a new offer." }
            val offer=db.rawQuery("""SELECT jo.organization_id,jo.salary_usd,jo.expires_at,jo.status,
                COALESCE(jt.contract_seasons,1),COALESCE(jt.signing_bonus_usd,0),
                COALESCE(jt.performance_bonus_usd,0),COALESCE(jt.dismissal_compensation_usd,0)
                FROM job_offers jo LEFT JOIN job_offer_terms jt ON jt.offer_id=jo.id
                WHERE jo.id=? AND jo.manager_id=?""",arrayOf(offerId,context.first)).use {
                if(it.moveToFirst()) arrayOf(it.getString(0),it.getLong(1).toString(),it.getLong(2).toString(),it.getString(3),
                    it.getLong(4).toString(),it.getLong(5).toString(),it.getLong(6).toString(),it.getLong(7).toString()) else null
            } ?: error("Job offer not found.")
            require(offer[3]=="PENDING" && offer[2]!!.toLong()>=System.currentTimeMillis()) { "Job offer has expired or is no longer active." }
            require(exists(db,"SELECT 1 FROM organizations o WHERE o.id=? AND EXISTS(SELECT 1 FROM teams t WHERE t.organization_id=o.id AND t.team_type='FIRST' AND t.is_active=1)",arrayOf(offer[0]!!))) { "The organization is no longer active." }
            db.execSQL("UPDATE job_offers SET status='ACCEPTED' WHERE id=?",arrayOf(offerId))
            db.execSQL("UPDATE job_offers SET status='DECLINED' WHERE manager_id=? AND id<>? AND status='PENDING'",arrayOf(context.first,offerId))
            db.execSQL("UPDATE job_applications SET status=CASE WHEN organization_id=? THEN 'ACCEPTED' ELSE 'CLOSED' END WHERE manager_id=? AND status IN ('PENDING','OFFERED')",arrayOf(offer[0],context.first))
            db.execSQL("UPDATE career_context SET current_organization_id=?,employment_status='EMPLOYED' WHERE career_id=?",arrayOf(offer[0],careerId))
            db.execSQL("UPDATE careers SET organization_name=(SELECT name FROM organizations WHERE id=?) WHERE id=?",arrayOf(offer[0],careerId))
            val contractId=id("gm-contract")
            val contractStart=System.currentTimeMillis()
            db.insertOrThrow("manager_contracts",null,ContentValues().apply {
                put("id",contractId); put("manager_id",context.first); put("organization_id",offer[0])
                put("starts_at",contractStart); putNull("ends_at"); put("salary_usd",offer[1]!!.toLong())
            })
            db.insertOrThrow("manager_contract_terms",null,ContentValues().apply {
                put("contract_id",contractId); put("contract_seasons",offer[4]!!.toInt())
                put("signing_bonus_usd",offer[5]!!.toLong()); put("performance_bonus_usd",offer[6]!!.toLong())
                put("dismissal_compensation_usd",offer[7]!!.toLong())
            })
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","JOB_OFFER_ACCEPTED")
                put("occurred_at",System.currentTimeMillis()); put("payload_json","""{"offer_id":"$offerId"}""")
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun resign(careerId: Long) {
        val db=writableDatabase; db.beginTransaction()
        try {
            val manager=queryString(db,"SELECT manager_id FROM career_context WHERE career_id=? AND employment_status='EMPLOYED'",arrayOf(careerId.toString()))
                ?: error("No active GM position to resign from.")
            db.execSQL("UPDATE manager_contracts SET ends_at=? WHERE manager_id=? AND ends_at IS NULL",arrayOf(System.currentTimeMillis(),manager))
            db.execSQL("UPDATE career_context SET current_organization_id=NULL,employment_status='RESIGNED' WHERE career_id=?",arrayOf(careerId))
            db.execSQL("UPDATE careers SET organization_name='Unemployed' WHERE id=?",arrayOf(careerId))
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","GM_RESIGNED")
                put("occurred_at",System.currentTimeMillis()); put("payload_json","{}")
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun dismiss(careerId: Long, reason: String) {
        require(reason.isNotBlank()) { "Dismissal reason is required." }
        val db=writableDatabase; db.beginTransaction()
        try {
            val manager=queryString(db,"SELECT manager_id FROM career_context WHERE career_id=? AND employment_status='EMPLOYED'",arrayOf(careerId.toString()))
                ?: error("No active GM appointment to dismiss.")
            val now=System.currentTimeMillis()
            val activeContract=db.rawQuery("""SELECT mc.id,mc.organization_id,COALESCE(mt.dismissal_compensation_usd,0)
                FROM manager_contracts mc LEFT JOIN manager_contract_terms mt ON mt.contract_id=mc.id
                WHERE mc.manager_id=? AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1""",arrayOf(manager)).use {
                if(it.moveToFirst()) Triple(it.getString(0),it.getString(1),it.getLong(2)) else null
            }
            if(activeContract!=null) db.insertOrThrow("manager_contract_settlements",null,ContentValues().apply {
                put("id",id("settlement")); put("contract_id",activeContract.first); put("manager_id",manager)
                put("organization_id",activeContract.second); put("settlement_type","DISMISSAL_COMPENSATION")
                put("amount_usd",activeContract.third); put("reason",reason.trim()); put("paid_at",now)
            })
            db.execSQL("UPDATE manager_contracts SET ends_at=? WHERE manager_id=? AND ends_at IS NULL",arrayOf(now,manager))
            db.execSQL("UPDATE career_context SET current_organization_id=NULL,employment_status='DISMISSED' WHERE career_id=?",arrayOf(careerId))
            db.execSQL("UPDATE careers SET organization_name='Unemployed' WHERE id=?",arrayOf(careerId))
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","GM_DISMISSED")
                put("occurred_at",now); put("payload_json",JSONObject().put("reason",reason).toString())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun setRegionalReputation(careerId: Long, regionId: String, score: Int) {
        require(score in 0..100 && exists(readableDatabase,"SELECT 1 FROM regions WHERE id=?",arrayOf(regionId))) { "Invalid regional reputation value or region." }
        val manager=queryString(readableDatabase,"SELECT manager_id FROM career_context WHERE career_id=?",arrayOf(careerId.toString()))
            ?: error("Career not found.")
        writableDatabase.insertWithOnConflict("manager_regional_reputation",null,ContentValues().apply {
            put("manager_id",manager); put("region_id",regionId); put("score",score); put("updated_at",System.currentTimeMillis())
        },SQLiteDatabase.CONFLICT_REPLACE)
        writableDatabase.execSQL("UPDATE manager_reputation SET regional_score=(SELECT CAST(AVG(score) AS INTEGER) FROM manager_regional_reputation WHERE manager_id=?) WHERE manager_id=?",arrayOf(manager,manager))
        writableDatabase.execSQL("""UPDATE manager_reputation SET regional_score=?
            WHERE manager_id=? AND EXISTS(
                SELECT 1 FROM manager_profiles mp JOIN countries co ON co.id=mp.country_id
                WHERE mp.id=? AND co.region_id=?
            )""",arrayOf(score,manager,manager,regionId))
    }

    fun setTierReputation(careerId: Long, competitionTier: String, score: Int) {
        require(score in 0..100 && exists(readableDatabase,"SELECT 1 FROM competitions WHERE tier=? AND is_active=1",arrayOf(competitionTier.trim().uppercase()))) { "Unknown competition tier or invalid reputation." }
        val manager=queryString(readableDatabase,"SELECT manager_id FROM career_context WHERE career_id=?",arrayOf(careerId.toString()))
            ?: error("Career not found.")
        writableDatabase.insertWithOnConflict("manager_tier_reputation",null,ContentValues().apply {
            put("manager_id",manager); put("competition_tier",competitionTier.trim().uppercase())
            put("score",score); put("updated_at",System.currentTimeMillis())
        },SQLiteDatabase.CONFLICT_REPLACE)
        writableDatabase.execSQL("UPDATE manager_reputation SET tier_score=(SELECT CAST(AVG(score) AS INTEGER) FROM manager_tier_reputation WHERE manager_id=?) WHERE manager_id=?",arrayOf(manager,manager))
    }

    fun boardDirectives(careerId: Long): List<CareerBoardDirective> {
        val result=mutableListOf<CareerBoardDirective>()
        readableDatabase.rawQuery(
            """SELECT target_type,target_value,rationale,season_number,status,updated_at
               FROM organization_board_targets WHERE career_id=? ORDER BY created_at DESC,rowid DESC""",
            arrayOf(careerId.toString())
        ).use { c -> while(c.moveToNext()) result += CareerBoardDirective(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getString(4),c.getLong(5)) }
        return result
    }

    fun updateBoardTarget(careerId: Long, targetType: String, targetValue: String, rationale: String, seasonNumber: Int = 1) {
        require(targetType in BOARD_TARGETS) { "Unsupported board target." }
        require(seasonNumber in 1..60) { "Season number must be between 1 and 60." }
        require(targetValue.isNotBlank() && rationale.isNotBlank()) { "Target and rationale are required." }
        val db=writableDatabase; db.beginTransaction()
        try {
            val org=queryString(db,"SELECT current_organization_id FROM career_context WHERE career_id=? AND employment_status='EMPLOYED'",arrayOf(careerId.toString()))
                ?: error("A board directive requires an active organization.")
            db.execSQL("UPDATE organization_board_targets SET status='SUPERSEDED',updated_at=? WHERE career_id=? AND status='ACTIVE'",arrayOf(System.currentTimeMillis(),careerId))
            db.insertOrThrow("organization_board_targets",null,ContentValues().apply {
                put("id",id("target")); put("career_id",careerId); put("organization_id",org)
                put("season_number",seasonNumber); put("target_type",targetType); put("target_value",targetValue)
                put("rationale",rationale); put("status","ACTIVE"); put("created_at",System.currentTimeMillis()); put("updated_at",System.currentTimeMillis())
            })
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","BOARD_TARGET_CHANGED")
                put("occurred_at",System.currentTimeMillis())
                put("payload_json",JSONObject().put("season_number",seasonNumber).put("target_type",targetType).put("target_value",targetValue).put("rationale",rationale).toString())
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    private fun home(db: SQLiteDatabase, careerId: Long): CareerHome {
        return db.rawQuery(
            """SELECT c.id,c.manager_name,c.difficulty,cc.background_key,cc.career_mode,cc.employment_status,
               o.name,cc.board_confidence,bt.target_value,cc.creation_step,
               (SELECT ow.display_name FROM ownership_history oh JOIN owners ow ON ow.id=oh.owner_id
                WHERE oh.organization_id=o.id AND oh.ends_at IS NULL ORDER BY oh.starts_at DESC LIMIT 1),
               cs.first_team_roster_target,cs.academy_roster_target,cs.first_team_staff_plan,cs.academy_staff_plan,
               mr.global_score,mr.regional_score,mr.roster_building,mr.finance,mr.youth_development,mr.performance,
               (SELECT mc.salary_usd FROM manager_contracts mc WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1),
               (SELECT mc.ends_at FROM manager_contracts mc WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1),
               (SELECT mt.contract_seasons FROM manager_contracts mc JOIN manager_contract_terms mt ON mt.contract_id=mc.id WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1),
               (SELECT mt.signing_bonus_usd FROM manager_contracts mc JOIN manager_contract_terms mt ON mt.contract_id=mc.id WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1),
               (SELECT mt.performance_bonus_usd FROM manager_contracts mc JOIN manager_contract_terms mt ON mt.contract_id=mc.id WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1),
               (SELECT mt.dismissal_compensation_usd FROM manager_contracts mc JOIN manager_contract_terms mt ON mt.contract_id=mc.id WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1),
               mr.tier_score,
               (SELECT mp.birth_date FROM manager_profiles mp WHERE mp.id=cc.manager_id),
               (SELECT co.name FROM manager_profiles mp LEFT JOIN countries co ON co.id=mp.country_id WHERE mp.id=cc.manager_id),
               (SELECT op.personality_key FROM ownership_history oh JOIN owner_profiles op ON op.owner_id=oh.owner_id WHERE oh.organization_id=o.id AND oh.ends_at IS NULL ORDER BY oh.starts_at DESC LIMIT 1),
               (SELECT sp.initial_capital_usd FROM organization_startup_profiles sp WHERE sp.organization_id=o.id),
               (SELECT ob.logo_uri FROM organization_branding ob WHERE ob.organization_id=o.id),
               (SELECT l.name FROM manager_language_profiles ml JOIN languages l ON l.id=ml.language_id WHERE ml.manager_id=cc.manager_id AND ml.is_primary=1 LIMIT 1)
               FROM careers c JOIN career_context cc ON cc.career_id=c.id
               JOIN manager_reputation mr ON mr.manager_id=cc.manager_id
               LEFT JOIN organizations o ON o.id=cc.current_organization_id
               LEFT JOIN organization_board_targets bt ON bt.career_id=c.id AND bt.status='ACTIVE'
               LEFT JOIN organization_creation_steps cs ON cs.career_id=c.id
               WHERE c.id=? ORDER BY bt.created_at DESC LIMIT 1""",arrayOf(careerId.toString())
        ).use { c ->
            check(c.moveToFirst()) { "Career context is missing." }
            CareerHome(c.getLong(0),c.getString(1),c.getString(3),c.getString(2),c.getString(4),c.getString(5),
                if(c.isNull(6)) null else c.getString(6),if(c.isNull(10)) null else c.getString(10),
                c.getInt(7),if(c.isNull(8)) null else c.getString(8),c.getInt(9),
                if(c.isNull(11)) null else c.getInt(11),if(c.isNull(12)) null else c.getInt(12),
                if(c.isNull(13)) null else c.getString(13),if(c.isNull(14)) null else c.getString(14),
                c.getInt(15),c.getInt(16),c.getInt(17),c.getInt(18),c.getInt(19),c.getInt(20),
                if(c.isNull(21)) null else c.getLong(21),if(c.isNull(22)) null else c.getLong(22),
                if(c.isNull(23)) null else c.getInt(23),if(c.isNull(24)) null else c.getLong(24),
                if(c.isNull(25)) null else c.getLong(25),if(c.isNull(26)) null else c.getLong(26),
                c.getInt(27),if(c.isNull(28)) null else c.getString(28),if(c.isNull(29)) null else c.getString(29),
                if(c.isNull(30)) null else c.getString(30),if(c.isNull(31)) null else c.getLong(31),
                if(c.isNull(32)) null else c.getString(32),c.getString(33))
        }
    }

    private fun backgroundEffects(background: String): String = when(background) {
        "BEGINNER" -> """{"starting_reputation":5,"knowledge":"GENERAL","network":"LOCAL"}"""
        "FORMER_PRO" -> """{"starting_reputation":18,"knowledge":"PERFORMANCE","network":"PRO"}"""
        "FORMER_COACH" -> """{"starting_reputation":16,"knowledge":"TACTICS","network":"PRO"}"""
        "ANALYST" -> """{"starting_reputation":14,"knowledge":"ANALYSIS","network":"REGIONAL"}"""
        else -> """{"starting_reputation":20,"knowledge":"MANAGEMENT","network":"REGIONAL"}"""
    }

    private fun backgroundStats(background: String): IntArray = when(background) {
        "BEGINNER" -> intArrayOf(5,5,5,15,15,15,15)
        "FORMER_PRO" -> intArrayOf(18,20,20,25,10,15,45)
        "FORMER_COACH" -> intArrayOf(16,18,18,30,15,25,40)
        "ANALYST" -> intArrayOf(14,16,14,30,30,20,25)
        else -> intArrayOf(20,22,22,40,40,40,35)
    }

    private fun difficultyBoardConfidence(difficulty: String): Int = when(difficulty) {
        "Noob" -> 70; "Medium" -> 55; "Proplayer" -> 42; else -> 30
    }

    private fun id(prefix: String)= "$prefix:${UUID.randomUUID()}"
    private fun exists(db: SQLiteDatabase, sql: String, args: Array<String>) =
        db.rawQuery(sql,args).use { it.moveToFirst() }
    private fun queryString(db: SQLiteDatabase, sql: String, args: Array<String>): String? =
        db.rawQuery(sql,args).use { if(it.moveToFirst() && !it.isNull(0)) it.getString(0) else null }

    companion object {
        val DIFFICULTIES=setOf("Noob","Medium","Proplayer","God")
        val BACKGROUNDS=setOf("BEGINNER","FORMER_PRO","FORMER_COACH","ANALYST","EXPERIENCED_MANAGER")
        val MODES=setOf("TAKE_JOB","CREATE_ORGANIZATION","UNEMPLOYED")
        val BOARD_TARGETS=setOf("SURVIVE","TOP_HALF","PLAYOFFS","CHAMPIONSHIP","DEVELOPMENT")
        val OWNER_PERSONALITIES=setOf("BALANCED","AMBITIOUS","PATIENT","STRICT","INVESTOR","DEVELOPMENT_FOCUSED")
    }
}
