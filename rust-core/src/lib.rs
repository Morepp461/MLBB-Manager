pub mod career;
pub mod database;
pub mod domain;
pub mod world;

use jni::objects::JClass;
use jni::sys::{jboolean, jint, jlong};
use jni::JNIEnv;

/// Deterministic, bounded match outcome model used as the first Rust engine slice.
/// Returns 1 for a home win and 0 for an away win.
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
        assert!(outcomes.iter().any(|value| *value));
        assert!(outcomes.iter().any(|value| !*value));
    }
}
