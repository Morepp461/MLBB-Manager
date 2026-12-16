pub mod career;
pub mod database;
pub mod domain;
pub mod match_engine;
pub mod world;
pub mod world_simulation;

use jni::objects::{JClass, JIntArray, JString};
use jni::sys::{jboolean, jint, jintArray, jlong, jstring};
use jni::JNIEnv;

/// Deterministic legacy smoke-test model retained for backward compatibility.
pub fn simulate_match(home_strength: u8, away_strength: u8, seed: u64) -> bool {
    let home = home_strength.min(100) as i32;
    let away = away_strength.min(100) as i32;
    let edge = home - away;
    let mut state = seed ^ 0x9E37_79B9_7F4A_7C15;
    state = state
        .wrapping_mul(6364136223846793005)
        .wrapping_add(1442695040888963407);
    let roll = ((state >> 32) % 101) as i32 - 50;
    edge + roll >= 0
}

#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_simulateMatch(
    _env: JNIEnv,
    _class: JClass,
    home_strength: jint,
    away_strength: jint,
    seed: jlong,
) -> jint {
    if simulate_match(
        home_strength.clamp(0, 100) as u8,
        away_strength.clamp(0, 100) as u8,
        seed as u64,
    ) {
        1
    } else {
        0
    }
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_validateAcademyAge(
    _env: JNIEnv,
    _class: JClass,
    age: jint,
) -> jboolean {
    crate::domain::valid_academy_age(age.clamp(0, 255) as u8) as jboolean
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_validatePromotionAge(
    _env: JNIEnv,
    _class: JClass,
    age: jint,
) -> jboolean {
    crate::domain::valid_promotion_age(age.clamp(0, 255) as u8) as jboolean
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_validateContractSeasons(
    _env: JNIEnv,
    _class: JClass,
    seasons: jint,
) -> jboolean {
    crate::domain::valid_contract_seasons(seasons.clamp(0, 255) as u8) as jboolean
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_trainingGain(
    _env: JNIEnv,
    _class: JClass,
    current: jint,
    potential: jint,
    fatigue: jint,
) -> jint {
    crate::domain::training_attribute_gain(
        current.clamp(0, 100) as u8,
        potential.clamp(0, 100) as u8,
        fatigue.clamp(0, 100) as u8,
    ) as jint
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_trainingFatigueDelta(
    _env: JNIEnv,
    _class: JClass,
    intensity: jint,
) -> jint {
    let value = match intensity {
        0 => crate::domain::TrainingIntensity::Low,
        2 => crate::domain::TrainingIntensity::High,
        _ => crate::domain::TrainingIntensity::Normal,
    };
    crate::domain::training_fatigue_delta(value) as jint
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_recoveryFatigueDelta(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    crate::domain::recovery_fatigue_delta() as jint
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_scoutingUncertainty(
    _env: JNIEnv,
    _class: JClass,
    confidence: jint,
) -> jint {
    crate::domain::scouting_uncertainty(confidence.clamp(0, 100) as u8) as jint
}
#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_scrimChemistryDelta(
    _env: JNIEnv,
    _class: JClass,
    result_code: jint,
) -> jint {
    crate::domain::scrim_chemistry_delta(result_code.clamp(0, 2) as u8) as jint
}

fn read_ints(env: &mut JNIEnv<'_>, array: &JIntArray<'_>) -> Option<Vec<i32>> {
    let len = env.get_array_length(array).ok()? as usize;
    let mut values = vec![0; len];
    env.get_int_array_region(array, 0, &mut values).ok()?;
    Some(values)
}

fn decode_role(value: i32) -> Option<match_engine::Role> {
    use match_engine::Role;
    match value {
        0 => Some(Role::Exp),
        1 => Some(Role::Jungle),
        2 => Some(Role::Mid),
        3 => Some(Role::Gold),
        4 => Some(Role::Roam),
        _ => None,
    }
}

fn decode_philosophy(value: i32) -> match_engine::Philosophy {
    use match_engine::Philosophy;
    match value {
        0 => Philosophy::EarlyAggression,
        1 => Philosophy::LateScaling,
        2 => Philosophy::PickOff,
        3 => Philosophy::Teamfight,
        4 => Philosophy::SplitPush,
        _ => Philosophy::ObjectiveControl,
    }
}

fn build_team(
    id: &str,
    name: String,
    player_data: &[i32],
    skill_data: &[i32],
    meta: &[i32],
    hero_count: usize,
) -> Option<match_engine::TeamInput> {
    use match_engine::{CoachInput, HeroSkill, PlayerInput, TeamInput};
    if player_data.len() != 35
        || skill_data.len() != 5 * hero_count
        || meta.len() != 6
        || !(0..=5).contains(&meta[0])
    {
        return None;
    }
    let mut players = Vec::with_capacity(5);
    for index in 0..5 {
        let offset = index * 7;
        let role = decode_role(player_data[offset])?;
        let mut hero_pool = Vec::with_capacity(hero_count);
        for hero_index in 0..hero_count {
            let proficiency = skill_data[index * hero_count + hero_index].clamp(0, 100) as u8;
            if proficiency > 0 {
                hero_pool.push(HeroSkill {
                    hero_id: format!("hero-{hero_index}"),
                    proficiency,
                });
            }
        }
        players.push(PlayerInput {
            id: format!("{id}-player-{index}"),
            name: format!("Player {}", index + 1),
            role,
            mechanics: player_data[offset + 1].clamp(1, 100) as u8,
            tactics: player_data[offset + 2].clamp(1, 100) as u8,
            teamplay: player_data[offset + 3].clamp(1, 100) as u8,
            mental: player_data[offset + 4].clamp(1, 100) as u8,
            fatigue: player_data[offset + 5].clamp(0, 100) as u8,
            form: player_data[offset + 6].clamp(0, 100) as u8,
            hero_pool,
        });
    }
    Some(TeamInput {
        id: id.into(),
        name,
        players,
        philosophy: decode_philosophy(meta[0]),
        chemistry: meta[1].clamp(0, 100) as u8,
        coach: CoachInput {
            draft_knowledge: meta[2].clamp(0, 100) as u8,
            meta_knowledge: meta[3].clamp(0, 100) as u8,
            adaptation: meta[4].clamp(0, 100) as u8,
            preparation: meta[5].clamp(0, 100) as u8,
        },
    })
}

fn json_quote(value: &str) -> String {
    format!("{:?}", value)
}

fn team_stats_json(stats: &match_engine::TeamStats) -> String {
    format!(
        r#"{{"kills":{},"deaths":{},"assists":{},"gold":{},"turrets":{},"turtles":{},"lords":{},"baseHealth":{},"damage":{}}}"#,
        stats.kills,
        stats.deaths,
        stats.assists,
        stats.gold,
        stats.turrets,
        stats.turtles,
        stats.lords,
        stats.base_health,
        stats.damage
    )
}

fn players_json(players: &[match_engine::PlayerStats]) -> String {
    let values = players.iter().map(|p| format!(
        r#"{{"playerId":{},"heroId":{},"kills":{},"deaths":{},"assists":{},"gold":{},"damage":{},"rating":{}}}"#,
        json_quote(&p.player_id), json_quote(&p.hero_id), p.kills, p.deaths,
        p.assists, p.gold, p.damage, p.rating
    )).collect::<Vec<_>>();
    format!("[{}]", values.join(","))
}

fn game_json(game: &match_engine::GameResult) -> String {
    let actions = game
        .draft
        .actions
        .iter()
        .map(|a| {
            format!(
                r#"{{"teamId":{},"action":{},"heroId":{}}}"#,
                json_quote(&a.team_id),
                json_quote(&a.action),
                json_quote(&a.hero_id)
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    let events = game
        .events
        .iter()
        .map(|e| {
            format!(
                r#"{{"minute":{},"lane":{},"kind":{},"description":{}}}"#,
                e.minute,
                json_quote(&e.lane),
                json_quote(&e.kind),
                json_quote(&e.description)
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    format!(
        r#"{{"winnerId":{},"durationMinutes":{},"seed":{},"home":{},"away":{},"homePlayers":{},"awayPlayers":{},"draft":[{}],"events":[{}]}}"#,
        json_quote(&game.winner_id),
        game.duration_minutes,
        game.seed,
        team_stats_json(&game.home),
        team_stats_json(&game.away),
        players_json(&game.home_players),
        players_json(&game.away_players),
        actions,
        events
    )
}

#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_simulateSeries(
    mut env: JNIEnv,
    _class: JClass,
    home_name: JString,
    away_name: JString,
    home_players: JIntArray,
    away_players: JIntArray,
    home_skills: JIntArray,
    away_skills: JIntArray,
    hero_specs: JIntArray,
    home_meta: JIntArray,
    away_meta: JIntArray,
    seed: jlong,
    best_of: jint,
    speed_mode: jint,
) -> jstring {
    let fail = |env: &mut JNIEnv<'_>, message: &str| {
        env.new_string(format!(r#"{{"error":{}}}"#, json_quote(message)))
            .map(|value| value.into_raw())
            .unwrap_or(std::ptr::null_mut())
    };
    let home_name: String = match env.get_string(&home_name) {
        Ok(value) => value.into(),
        Err(_) => return fail(&mut env, "Invalid home team name"),
    };
    let away_name: String = match env.get_string(&away_name) {
        Ok(value) => value.into(),
        Err(_) => return fail(&mut env, "Invalid away team name"),
    };
    let hp = match read_ints(&mut env, &home_players) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid home lineup"),
    };
    let ap = match read_ints(&mut env, &away_players) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid away lineup"),
    };
    let hs = match read_ints(&mut env, &home_skills) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid home hero proficiency"),
    };
    let as_ = match read_ints(&mut env, &away_skills) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid away hero proficiency"),
    };
    let specs = match read_ints(&mut env, &hero_specs) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid hero catalog"),
    };
    let hm = match read_ints(&mut env, &home_meta) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid home tactics"),
    };
    let am = match read_ints(&mut env, &away_meta) {
        Some(v) => v,
        None => return fail(&mut env, "Invalid away tactics"),
    };
    if specs.is_empty() || specs.len() % 7 != 0 {
        return fail(&mut env, "Hero catalog is empty or malformed");
    }
    if !(1..=9).contains(&best_of) || (best_of % 2 == 0 && best_of != 2) {
        return fail(&mut env, "Unsupported best-of format");
    }
    let hero_count = specs.len() / 7;
    let mut heroes = Vec::with_capacity(hero_count);
    for index in 0..hero_count {
        let offset = index * 7;
        let role = match decode_role(specs[offset]) {
            Some(v) => v,
            None => return fail(&mut env, "Hero catalog contains an invalid role"),
        };
        heroes.push(match_engine::HeroCandidate {
            id: format!("hero-{index}"),
            role,
            power: specs[offset + 1].clamp(1, 100) as u8,
            early: specs[offset + 2].clamp(1, 100) as u8,
            late: specs[offset + 3].clamp(1, 100) as u8,
            engage: specs[offset + 4].clamp(1, 100) as u8,
            pickoff: specs[offset + 5].clamp(1, 100) as u8,
            objective: specs[offset + 6].clamp(1, 100) as u8,
        });
    }
    let home = match build_team("HOME", home_name, &hp, &hs, &hm, hero_count) {
        Some(v) => v,
        None => return fail(&mut env, "Home team must have five role-assigned starters"),
    };
    let away = match build_team("AWAY", away_name, &ap, &as_, &am, hero_count) {
        Some(v) => v,
        None => return fail(&mut env, "Away team must have five role-assigned starters"),
    };
    let speed = match speed_mode {
        1 => match_engine::SpeedMode::X2,
        2 => match_engine::SpeedMode::X5,
        3 => match_engine::SpeedMode::X10,
        4 => match_engine::SpeedMode::Instant,
        _ => match_engine::SpeedMode::X1,
    };
    let result = match match_engine::simulate_series(
        &home,
        &away,
        &heroes,
        seed as u64,
        best_of as u8,
        speed,
    ) {
        Ok(value) => value,
        Err(_) => {
            return fail(
                &mut env,
                "Match simulation rejected invalid lineups, format or hero pool",
            )
        }
    };
    let games = result
        .games
        .iter()
        .map(game_json)
        .collect::<Vec<_>>()
        .join(",");
    let json = format!(
        r#"{{"winnerId":{},"homeWins":{},"awayWins":{},"engineVersion":{},"games":[{}]}}"#,
        json_quote(&result.winner_id),
        result.home_wins,
        result.away_wins,
        json_quote(&result.engine_version),
        games
    );
    env.new_string(json)
        .map(|value| value.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_generateRegenOrigins(
    env: JNIEnv,
    _class: JClass,
    count: jint,
    seed: jlong,
) -> jintArray {
    let count = count.clamp(0, 100_000) as usize;
    let origins = world_simulation::generate_regen_origins(count, seed as u64);
    let values = origins
        .iter()
        .map(|origin| match origin {
            world_simulation::RegenOrigin::Local => 0,
            world_simulation::RegenOrigin::ProfessionalCountry => 1,
            world_simulation::RegenOrigin::NoProfessionalLeague => 2,
        })
        .collect::<Vec<jint>>();
    let output = match env.new_int_array(count as jint) {
        Ok(value) => value,
        Err(_) => return std::ptr::null_mut(),
    };
    if env.set_int_array_region(&output, 0, &values).is_err() {
        return std::ptr::null_mut();
    }
    output.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_morepp461_mlbbmanager_NativeBridge_rankTransferCandidates(
    mut env: JNIEnv,
    _class: JClass,
    transfer_aggressiveness: jint,
    youth_preference: jint,
    superstar_preference: jint,
    financial_conservatism: jint,
    domestic_preference: jint,
    risk_tolerance: jint,
    available_budget: jlong,
    ages: JIntArray,
    abilities: JIntArray,
    salaries: JIntArray,
    fees: JIntArray,
    local_flags: JIntArray,
    available_flags: JIntArray,
    role_fit: JIntArray,
    seed: jlong,
) -> jintArray {
    let arrays = (
        read_ints(&mut env, &ages),
        read_ints(&mut env, &abilities),
        read_ints(&mut env, &salaries),
        read_ints(&mut env, &fees),
        read_ints(&mut env, &local_flags),
        read_ints(&mut env, &available_flags),
        read_ints(&mut env, &role_fit),
    );
    let (
        Some(ages),
        Some(abilities),
        Some(salaries),
        Some(fees),
        Some(local),
        Some(available),
        Some(role_fit),
    ) = arrays
    else {
        return std::ptr::null_mut();
    };
    let count = ages.len();
    if [
        abilities.len(),
        salaries.len(),
        fees.len(),
        local.len(),
        available.len(),
        role_fit.len(),
    ]
    .iter()
    .any(|length| *length != count)
    {
        return std::ptr::null_mut();
    }
    let candidates = (0..count)
        .map(|index| crate::world_simulation::TransferCandidate {
            id: index.to_string(),
            role: "verified".to_string(),
            age: ages[index].clamp(0, 100) as u8,
            current_ability: abilities[index].clamp(0, 100) as u8,
            expected_annual_salary: salaries[index].max(0) as u64,
            estimated_fee: fees[index].max(0) as u64,
            is_local: local[index] != 0,
            is_available: available[index] != 0,
            verified_role_fit: role_fit[index].clamp(0, 100) as u8,
        })
        .collect::<Vec<_>>();
    let strategy = crate::world_simulation::OrganizationStrategy {
        transfer_aggressiveness: transfer_aggressiveness.clamp(0, 100) as u8,
        youth_preference: youth_preference.clamp(0, 100) as u8,
        superstar_preference: superstar_preference.clamp(0, 100) as u8,
        financial_conservatism: financial_conservatism.clamp(0, 100) as u8,
        domestic_preference: domestic_preference.clamp(0, 100) as u8,
        risk_tolerance: risk_tolerance.clamp(0, 100) as u8,
    };
    let ranked = crate::world_simulation::rank_transfer_candidates(
        strategy,
        available_budget.max(0) as u64,
        &candidates,
        seed as u64,
    );
    let indices = ranked
        .iter()
        .filter_map(|item| item.candidate_id.parse::<jint>().ok())
        .collect::<Vec<_>>();
    let output = match env.new_int_array(indices.len() as jint) {
        Ok(value) => value,
        Err(_) => return std::ptr::null_mut(),
    };
    if env.set_int_array_region(&output, 0, &indices).is_err() {
        return std::ptr::null_mut();
    }
    output.into_raw()
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn same_seed_is_reproducible() {
        assert_eq!(simulate_match(75, 70, 12345), simulate_match(75, 70, 12345));
    }
    #[test]
    fn strengths_are_bounded() {
        let _ = simulate_match(255, 0, 1);
        let _ = simulate_match(0, 255, 1);
    }
    #[test]
    fn equal_strengths_can_produce_both_outcomes() {
        let outcomes: Vec<bool> = (0..100).map(|seed| simulate_match(50, 50, seed)).collect();
        assert!(outcomes.iter().any(|v| *v));
        assert!(outcomes.iter().any(|v| !*v));
    }
}
