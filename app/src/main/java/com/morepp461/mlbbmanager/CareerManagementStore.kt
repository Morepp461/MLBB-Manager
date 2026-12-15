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
    val organizationId: String? = null,
    val organizationName: String? = null,
    val organizationShortName: String? = null,
    val competitionId: String? = null,
    val slotId: String? = null,
    val ownerName: String? = null,
    val boardTargetType: String = "TOP_HALF",
    val boardTargetValue: String = "Top half",
    val boardRationale: String = "Build a stable and competitive organization.",
    val firstTeamRosterTarget: Int = 6,
    val academyRosterTarget: Int = 6,
    val firstTeamStaffPlan: String = "Pending Stage 4",
    val academyStaffPlan: String = "Pending Stage 4",
    val firstTeamPlayerIds: List<String> = emptyList(),
    val academyPlayerIds: List<String> = emptyList(),
    val firstTeamStaffIds: List<String> = emptyList(),
    val academyStaffIds: List<String> = emptyList(),
    val initialSalaryUsd: Long = 0,
    val initialContractSeasons: Int = 1,
    val initialSigningBonusUsd: Long = 0,
    val initialPerformanceBonusUsd: Long = 0,
    val initialDismissalCompensationUsd: Long = 0
)

data class CareerOrganizationOption(val id: String, val name: String, val countryName: String, val ownerName: String?)
data class CareerCompetitionOption(val id: String, val name: String)
data class CareerSlotOption(val id: String, val label: String, val currentOrganization: String?)
private data class OfficialSlotData(val competitionId: String, val organizationId: String?, val label: String, val eligibilityJson: String)
data class CareerJobOffer(val id: String, val organizationName: String, val salaryUsd: Long, val expiresAt: Long, val contractSeasons: Int, val signingBonusUsd: Long, val performanceBonusUsd: Long, val dismissalCompensationUsd: Long)
data class CareerPlayerOption(val id: String, val name: String, val roleName: String, val age: Int?)
data class CareerStaffOption(val id: String, val name: String, val specialization: String)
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
    val activeDismissalCompensationUsd: Long?
)

class CareerManagementStore(context: Context) : GameDatabase(context) {
    init { Stage3Schema.ensure(writableDatabase) }

    fun organizations(): List<CareerOrganizationOption> {
        val result = mutableListOf<CareerOrganizationOption>()
        readableDatabase.rawQuery(
            """SELECT o.id,o.name,COALESCE(c.name,'Unknown'),
               (SELECT ow.display_name FROM ownership_history oh JOIN owners ow ON ow.id=oh.owner_id
                WHERE oh.organization_id=o.id AND oh.ends_at IS NULL ORDER BY oh.starts_at DESC LIMIT 1)
               FROM organizations o LEFT JOIN countries c ON c.id=o.country_id
               WHERE EXISTS(SELECT 1 FROM teams t WHERE t.organization_id=o.id AND t.is_active=1)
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
               JOIN competition_rules r ON r.competition_id=s.competition_id
                 AND r.rules_version=s.rules_version AND r.is_official=1
               LEFT JOIN organizations o ON o.id=s.organization_id
               WHERE s.competition_id=? AND s.is_active=1 ORDER BY s.slot_label""",
            arrayOf(competitionId)
        ).use { c -> while(c.moveToNext()) result += CareerSlotOption(c.getString(0),c.getString(1),c.getString(2)) }
        return result
    }

    fun availablePlayers(): List<CareerPlayerOption> {
        val now=System.currentTimeMillis()
        val result=mutableListOf<CareerPlayerOption>()
        readableDatabase.rawQuery(
            """SELECT p.id,p.display_name,COALESCE(r.name,'Flex'),p.birth_date
               FROM players p LEFT JOIN game_roles r ON r.id=p.primary_role_id
               WHERE p.is_active=1
                 AND NOT EXISTS(SELECT 1 FROM roster_registrations rr WHERE rr.player_id=p.id AND rr.released_at IS NULL)
                 AND NOT EXISTS(SELECT 1 FROM contracts c WHERE c.player_id=p.id AND c.starts_at<=? AND c.ends_at>=?)
                 AND NOT EXISTS(SELECT 1 FROM loans l WHERE l.player_id=p.id AND l.starts_at<=? AND l.ends_at>=?)
               ORDER BY p.display_name COLLATE NOCASE""",
            arrayOf(now.toString(),now.toString(),now.toString(),now.toString())
        ).use { c -> while(c.moveToNext()) {
            val age=if(c.isNull(3)) null else runCatching { java.time.Period.between(java.time.LocalDate.parse(c.getString(3)),java.time.LocalDate.now()).years }.getOrNull()
            result += CareerPlayerOption(c.getString(0),c.getString(1),c.getString(2),age)
        } }
        return result
    }

    fun availableStaff(): List<CareerStaffOption> {
        val now=System.currentTimeMillis()
        val result=mutableListOf<CareerStaffOption>()
        readableDatabase.rawQuery(
            """SELECT s.id,s.display_name,s.specialization FROM staff s
               WHERE NOT EXISTS(SELECT 1 FROM team_staff ts WHERE ts.staff_id=s.id
                 AND ts.starts_at<=? AND (ts.ends_at IS NULL OR ts.ends_at>=?))
               ORDER BY s.display_name COLLATE NOCASE""",arrayOf(now.toString(),now.toString())
        ).use { c -> while(c.moveToNext()) result += CareerStaffOption(c.getString(0),c.getString(1),c.getString(2)) }
        return result
    }

    fun countries(): List<Pair<String,String>> {
        val result=mutableListOf<Pair<String,String>>()
        readableDatabase.rawQuery("SELECT id,name FROM countries ORDER BY name",null)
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
        require(options.birthDate == null || runCatching { java.time.LocalDate.parse(options.birthDate) }.isSuccess) { "Birth date must use YYYY-MM-DD." }
        require(options.countryId == null || exists(readableDatabase,"SELECT 1 FROM countries WHERE id=?",arrayOf(options.countryId))) { "Unknown GM country." }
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
            val reputation=backgroundStats(options.background)
            db.insertOrThrow("manager_reputation",null,ContentValues().apply {
                put("manager_id",managerId); put("global_score",reputation[0]); put("regional_score",reputation[1])
                put("tier_score",reputation[2]); put("roster_building",reputation[3]); put("finance",reputation[4])
                put("youth_development",reputation[5]); put("performance",reputation[6])
            })
            var organizationId: String?=null
            var organizationName: String?=null
            var creationStep=2
            var createdTeams: Pair<String,String>? = null
            var createdOwnerId: String? = null
            var selectedSlotData: OfficialSlotData? = null
            var selectedSlotId: String? = null
            var selectedSeasonId: String? = null
            when(options.mode) {
                "TAKE_JOB" -> {
                    val selected=requireNotNull(options.organizationId) { "Select an active organization." }
                    organizationName=queryString(db,"SELECT name FROM organizations WHERE id=? AND EXISTS(SELECT 1 FROM teams WHERE organization_id=? AND is_active=1)",arrayOf(selected,selected))
                        ?: error("Selected organization is not available for a new career.")
                    organizationId=selected
                }
                "CREATE_ORGANIZATION" -> {
                    val name=options.organizationName?.trim().orEmpty()
                    require(name.length in 2..100) { "Organization name must contain 2–100 characters." }
                    require(!options.ownerName.isNullOrBlank()) { "Owner name is required." }
                    require(options.boardTargetType in BOARD_TARGETS && options.boardTargetValue.isNotBlank() && options.boardRationale.isNotBlank()) { "A valid owner/board target is required." }
                    require(options.firstTeamPlayerIds.size in 6..10 && options.academyPlayerIds.size in 6..10) { "First team and academy must each select 6–10 players." }
                    require((options.firstTeamPlayerIds + options.academyPlayerIds).distinct().size == options.firstTeamPlayerIds.size + options.academyPlayerIds.size) { "A player cannot be registered to both teams." }
                    require(options.firstTeamStaffIds.isNotEmpty() && options.academyStaffIds.isNotEmpty()) { "First team and academy must each have their own staff." }
                    require((options.firstTeamStaffIds + options.academyStaffIds).distinct().size == options.firstTeamStaffIds.size + options.academyStaffIds.size) { "Academy staff must be separate from first-team staff." }
                    require(options.firstTeamStaffPlan.isNotBlank() && options.academyStaffPlan.isNotBlank()) { "Separate staff plans are required for first team and academy." }
                    val country=requireNotNull(options.countryId) { "Select the organization's country." }
                    require(exists(db,"SELECT 1 FROM countries WHERE id=?",arrayOf(country))) { "Unknown country." }
                    val competition=requireNotNull(options.competitionId) { "Select a competition." }
                    require(exists(db,"SELECT 1 FROM competitions WHERE id=? AND is_active=1",arrayOf(competition))) { "Competition is not active." }
                    val slot=requireNotNull(options.slotId) { "Select an official competition slot." }
                    val slotData=db.rawQuery(
                        """SELECT s.competition_id,s.organization_id,s.slot_label,s.eligibility_json FROM official_competition_slots s
                           JOIN competition_rules r ON r.competition_id=s.competition_id
                             AND r.rules_version=s.rules_version AND r.is_official=1
                           WHERE s.id=? AND s.is_active=1""",
                        arrayOf(slot)
                    ).use { c -> if(c.moveToFirst()) OfficialSlotData(c.getString(0),if(c.isNull(1)) null else c.getString(1),c.getString(2),c.getString(3)) else null }
                        ?: error("The selected official slot is no longer available.")
                    require(slotData.competitionId==competition) { "The selected slot does not belong to this competition." }
                    require(slotData.label.isNotBlank()) { "Official slot label is invalid." }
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
                    val seasonId=queryString(db,"SELECT id FROM competition_seasons WHERE competition_id=? ORDER BY COALESCE(starts_at,'') DESC,id DESC LIMIT 1",arrayOf(competition))
                        ?: error("The selected competition has no season snapshot for roster registration.")
                    val now=System.currentTimeMillis()
                    options.firstTeamPlayerIds.forEach { playerId ->
                        require(isAvailablePlayer(db,playerId,now)) { "A selected first-team player is no longer available." }
                    }
                    options.academyPlayerIds.forEach { playerId ->
                        require(isAvailablePlayer(db,playerId,now)) { "A selected academy player is no longer available." }
                        val birthDate=queryString(db,"SELECT birth_date FROM players WHERE id=?",arrayOf(playerId))
                            ?: error("Every academy player must have a verified birth date.")
                        val age=java.time.Period.between(java.time.LocalDate.parse(birthDate),java.time.LocalDate.now()).years
                        require(age in 13..19) { "Academy players must be between 13 and 19 years old." }
                    }
                    options.firstTeamStaffIds.forEach { staffId ->
                        require(isAvailableStaff(db,staffId,now)) { "A selected first-team staff member is no longer available." }
                    }
                    options.academyStaffIds.forEach { staffId ->
                        require(isAvailableStaff(db,staffId,now)) { "A selected academy staff member is no longer available." }
                    }
                    selectedSeasonId=seasonId
                    organizationId=id("org")
                    organizationName=name
                    db.insertOrThrow("organizations",null,ContentValues().apply {
                        put("id",organizationId); put("name",name); put("short_name",options.organizationShortName?.trim()?.takeIf{it.isNotEmpty()})
                        put("country_id",country); put("founded_year",java.time.Year.now().value); put("is_fictional",1)
                    })
                    val ownerId=id("owner")
                    db.insertOrThrow("owners",null,ContentValues().apply { put("id",ownerId); put("display_name",options.ownerName.trim()); put("country_id",country) })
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
                    put("roster_staff_step_status","COMPLETE"); put("first_team_id",teams.first)
                    put("academy_team_id",teams.second); put("owner_id",owner)
                    put("first_team_roster_target",options.firstTeamPlayerIds.size); put("academy_roster_target",options.academyPlayerIds.size)
                    put("first_team_staff_plan",options.firstTeamStaffPlan.trim()); put("academy_staff_plan",options.academyStaffPlan.trim()); put("created_at",now)
                })
                val season=requireNotNull(selectedSeasonId)
                options.firstTeamPlayerIds.forEach { playerId ->
                    db.insertOrThrow("roster_registrations",null,ContentValues().apply {
                        put("id",id("roster")); put("team_id",teams.first); put("player_id",playerId)
                        put("competition_season_id",season); put("registered_at",now)
                    })
                }
                options.academyPlayerIds.forEach { playerId ->
                    db.insertOrThrow("roster_registrations",null,ContentValues().apply {
                        put("id",id("roster")); put("team_id",teams.second); put("player_id",playerId)
                        put("competition_season_id",season); put("registered_at",now)
                    })
                }
                options.firstTeamStaffIds.forEach { staffId ->
                    val specialization=queryString(db,"SELECT specialization FROM staff WHERE id=?",arrayOf(staffId)) ?: "Support"
                    db.insertOrThrow("team_staff",null,ContentValues().apply {
                        put("team_id",teams.first); put("staff_id",staffId); put("role",specialization); put("starts_at",now)
                    })
                }
                options.academyStaffIds.forEach { staffId ->
                    val specialization=queryString(db,"SELECT specialization FROM staff WHERE id=?",arrayOf(staffId)) ?: "Support"
                    db.insertOrThrow("team_staff",null,ContentValues().apply {
                        put("team_id",teams.second); put("staff_id",staffId); put("role",specialization); put("starts_at",now)
                    })
                }
            }
            db.insertOrThrow("career_context",null,ContentValues().apply {
                put("career_id",careerId); put("manager_id",managerId); put("career_mode",options.mode)
                put("current_organization_id",organizationId); put("employment_status",if(organizationId==null) "UNEMPLOYED" else "EMPLOYED")
                put("background_key",options.background); put("background_effects_json",effects)
                put("board_confidence",difficultyBoardConfidence(options.difficulty)); put("creation_step",creationStep); put("created_at",now)
            })
            if(organizationId!=null) {
                val contractId=id("gm-contract")
                val contractStart=now
                val contractEnd=java.time.Instant.ofEpochMilli(contractStart).atZone(java.time.ZoneOffset.UTC)
                    .plusYears(options.initialContractSeasons.toLong()).toInstant().toEpochMilli()
                db.insertOrThrow("manager_contracts",null,ContentValues().apply {
                    put("id",contractId); put("manager_id",managerId); put("organization_id",organizationId)
                    put("starts_at",contractStart); put("ends_at",contractEnd); put("salary_usd",options.initialSalaryUsd)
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

    fun home(): CareerHome? {
        val id=readableDatabase.rawQuery("SELECT id FROM careers WHERE EXISTS(SELECT 1 FROM career_context cc WHERE cc.career_id=careers.id) ORDER BY id DESC LIMIT 1",null).use { if(it.moveToFirst()) it.getLong(0) else null } ?: return null
        return home(readableDatabase,id)
    }

    fun applyForJob(careerId: Long, organizationId: String) {
        val db=writableDatabase; db.beginTransaction()
        try {
            val manager=queryString(db,"SELECT manager_id FROM career_context WHERE career_id=? AND employment_status IN ('UNEMPLOYED','RESIGNED','DISMISSED')",arrayOf(careerId.toString()))
                ?: error("Only an unemployed GM can apply for a job.")
            require(exists(db,"SELECT 1 FROM organizations o WHERE o.id=? AND EXISTS(SELECT 1 FROM teams t WHERE t.organization_id=o.id AND t.is_active=1)",arrayOf(organizationId))) { "Organization is not hiring or unavailable." }
            db.insertOrThrow("job_applications",null,ContentValues().apply {
                put("id",id("application")); put("manager_id",manager); put("organization_id",organizationId)
                put("applied_at",System.currentTimeMillis()); put("status","PENDING")
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun issueJobOffer(careerId: Long, applicationId: String, salaryUsd: Long, expiresAt: Long, contractSeasons: Int = 1, signingBonusUsd: Long = 0, performanceBonusUsd: Long = 0, dismissalCompensationUsd: Long = 0): String {
        require(salaryUsd >= 0 && signingBonusUsd >= 0 && performanceBonusUsd >= 0 && dismissalCompensationUsd >= 0) { "Contract compensation cannot be negative." }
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
            db.setTransactionSuccessful()
            return offerId
        } finally { db.endTransaction() }
    }

    fun pendingJobOffers(careerId: Long): List<CareerJobOffer> {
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
            require(exists(db,"SELECT 1 FROM organizations o WHERE o.id=? AND EXISTS(SELECT 1 FROM teams t WHERE t.organization_id=o.id AND t.is_active=1)",arrayOf(offer[0]!!))) { "The organization is no longer active." }
            db.execSQL("UPDATE job_offers SET status='ACCEPTED' WHERE id=?",arrayOf(offerId))
            db.execSQL("UPDATE job_offers SET status='DECLINED' WHERE manager_id=? AND id<>? AND status='PENDING'",arrayOf(context.first,offerId))
            db.execSQL("UPDATE job_applications SET status=CASE WHEN organization_id=? THEN 'ACCEPTED' ELSE 'CLOSED' END WHERE manager_id=? AND status IN ('PENDING','OFFERED')",arrayOf(offer[0],context.first))
            db.execSQL("UPDATE career_context SET current_organization_id=?,employment_status='EMPLOYED' WHERE career_id=?",arrayOf(offer[0],careerId))
            db.execSQL("UPDATE careers SET organization_name=(SELECT name FROM organizations WHERE id=?) WHERE id=?",arrayOf(offer[0],careerId))
            val contractId=id("gm-contract")
            val contractStart=System.currentTimeMillis()
            val contractEnd=java.time.Instant.ofEpochMilli(contractStart).atZone(java.time.ZoneOffset.UTC)
                .plusYears(offer[4]!!.toLong()).toInstant().toEpochMilli()
            db.insertOrThrow("manager_contracts",null,ContentValues().apply {
                put("id",contractId); put("manager_id",context.first); put("organization_id",offer[0])
                put("starts_at",contractStart); put("ends_at",contractEnd); put("salary_usd",offer[1]!!.toLong())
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

    fun updateBoardTarget(careerId: Long, targetType: String, targetValue: String, rationale: String) {
        require(targetType in BOARD_TARGETS) { "Unsupported board target." }
        require(targetValue.isNotBlank() && rationale.isNotBlank()) { "Target and rationale are required." }
        val db=writableDatabase; db.beginTransaction()
        try {
            val org=queryString(db,"SELECT current_organization_id FROM career_context WHERE career_id=? AND employment_status='EMPLOYED'",arrayOf(careerId.toString()))
                ?: error("A board directive requires an active organization.")
            db.execSQL("UPDATE organization_board_targets SET status='SUPERSEDED',updated_at=? WHERE career_id=? AND status='ACTIVE'",arrayOf(System.currentTimeMillis(),careerId))
            db.insertOrThrow("organization_board_targets",null,ContentValues().apply {
                put("id",id("target")); put("career_id",careerId); put("organization_id",org)
                put("season_number",1); put("target_type",targetType); put("target_value",targetValue)
                put("rationale",rationale); put("status","ACTIVE"); put("created_at",System.currentTimeMillis()); put("updated_at",System.currentTimeMillis())
            })
            db.insertOrThrow("career_events",null,ContentValues().apply {
                put("id",id("event")); put("career_id",careerId); put("event_type","BOARD_TARGET_CHANGED")
                put("occurred_at",System.currentTimeMillis())
                put("payload_json",JSONObject().put("target_type",targetType).put("target_value",targetValue).put("rationale",rationale).toString())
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
               (SELECT mt.dismissal_compensation_usd FROM manager_contracts mc JOIN manager_contract_terms mt ON mt.contract_id=mc.id WHERE mc.manager_id=cc.manager_id AND mc.ends_at IS NULL ORDER BY mc.starts_at DESC LIMIT 1)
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
                if(c.isNull(25)) null else c.getLong(25),if(c.isNull(26)) null else c.getLong(26))
        }
    }

    private fun isAvailablePlayer(db: SQLiteDatabase, playerId: String, now: Long): Boolean =
        exists(db,
            """SELECT 1 FROM players p WHERE p.id=? AND p.is_active=1
               AND NOT EXISTS(SELECT 1 FROM roster_registrations rr WHERE rr.player_id=p.id AND rr.released_at IS NULL)
               AND NOT EXISTS(SELECT 1 FROM contracts c WHERE c.player_id=p.id AND c.starts_at<=? AND c.ends_at>=?)
               AND NOT EXISTS(SELECT 1 FROM loans l WHERE l.player_id=p.id AND l.starts_at<=? AND l.ends_at>=?)""",
            arrayOf(playerId,now.toString(),now.toString(),now.toString(),now.toString()))

    private fun isAvailableStaff(db: SQLiteDatabase, staffId: String, now: Long): Boolean =
        exists(db,
            """SELECT 1 FROM staff s WHERE s.id=?
               AND NOT EXISTS(SELECT 1 FROM team_staff ts WHERE ts.staff_id=s.id
                 AND ts.starts_at<=? AND (ts.ends_at IS NULL OR ts.ends_at>=?))""",
            arrayOf(staffId,now.toString(),now.toString()))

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
    }
}
