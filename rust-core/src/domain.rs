pub const MIN_TEAM_ROSTER: usize = 6;
pub const MAX_TEAM_ROSTER: usize = 10;
pub const ACADEMY_MIN_AGE: u8 = 13;
pub const ACADEMY_MAX_AGE: u8 = 19;
pub const PROMOTION_MIN_AGE: u8 = 16;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PlayerRegistration {
    pub player_id: String,
    pub age: u8,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum RosterKind {
    FirstTeam,
    Academy,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum DomainError {
    InvalidRosterSize {
        actual: usize,
        minimum: usize,
        maximum: usize,
    },
    AcademyAgeOutOfRange {
        player_id: String,
        age: u8,
    },
    PlayerTooYoungForPromotion {
        player_id: String,
        age: u8,
    },
    FirstTeamFull,
}

pub fn validate_roster(
    players: &[PlayerRegistration],
    kind: RosterKind,
) -> Result<(), DomainError> {
    if !(MIN_TEAM_ROSTER..=MAX_TEAM_ROSTER).contains(&players.len()) {
        return Err(DomainError::InvalidRosterSize {
            actual: players.len(),
            minimum: MIN_TEAM_ROSTER,
            maximum: MAX_TEAM_ROSTER,
        });
    }

    if kind == RosterKind::Academy {
        for player in players {
            if !(ACADEMY_MIN_AGE..=ACADEMY_MAX_AGE).contains(&player.age) {
                return Err(DomainError::AcademyAgeOutOfRange {
                    player_id: player.player_id.clone(),
                    age: player.age,
                });
            }
        }
    }
    Ok(())
}

pub fn validate_academy_promotion(
    player: &PlayerRegistration,
    current_first_team_size: usize,
) -> Result<(), DomainError> {
    if player.age < PROMOTION_MIN_AGE {
        return Err(DomainError::PlayerTooYoungForPromotion {
            player_id: player.player_id.clone(),
            age: player.age,
        });
    }
    if current_first_team_size >= MAX_TEAM_ROSTER {
        return Err(DomainError::FirstTeamFull);
    }
    Ok(())
}


#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum TrainingIntensity {
    Low,
    Normal,
    High,
}

pub fn training_attribute_gain(current: u8, potential: u8, fatigue: u8) -> u8 {
    if current < potential && fatigue < 85 {
        1
    } else {
        0
    }
}

pub fn training_fatigue_delta(intensity: TrainingIntensity) -> u8 {
    match intensity {
        TrainingIntensity::Low => 3,
        TrainingIntensity::Normal => 7,
        TrainingIntensity::High => 12,
    }
}

pub fn recovery_fatigue_delta() -> u8 {
    15
}
pub fn recovery_burnout_delta() -> u8 {
    2
}
pub fn valid_contract_seasons(seasons: u8) -> bool {
    (1..=6).contains(&seasons)
}
pub fn valid_academy_age(age: u8) -> bool {
    (ACADEMY_MIN_AGE..=ACADEMY_MAX_AGE).contains(&age)
}
pub fn valid_promotion_age(age: u8) -> bool {
    age >= PROMOTION_MIN_AGE
}
pub fn scouting_uncertainty(confidence: u8) -> u8 {
    ((100u8.saturating_sub(confidence.min(100))) / 5).max(2)
}

pub fn scrim_chemistry_delta(result_code: u8) -> u8 {
    match result_code {
        0 => 2,
        1 => 1,
        _ => 0,
    }
}

#[cfg(test)]
mod stage_four_tests {
    use super::*;

    #[test]
    fn training_growth_obeys_potential_and_fatigue() {
        assert_eq!(training_attribute_gain(60, 70, 20), 1);
        assert_eq!(training_attribute_gain(70, 70, 20), 0);
        assert_eq!(training_attribute_gain(60, 70, 85), 0);
    }

    #[test]
    fn training_intensity_changes_fatigue_cost() {
        assert_eq!(training_fatigue_delta(TrainingIntensity::Low), 3);
        assert_eq!(training_fatigue_delta(TrainingIntensity::Normal), 7);
        assert_eq!(training_fatigue_delta(TrainingIntensity::High), 12);
    }

    #[test]
    fn contract_academy_and_promotion_limits_are_enforced() {
        assert!(valid_contract_seasons(1));
        assert!(valid_contract_seasons(6));
        assert!(!valid_contract_seasons(0));
        assert!(!valid_contract_seasons(7));
        assert!(valid_academy_age(13));
        assert!(valid_academy_age(19));
        assert!(!valid_academy_age(12));
        assert!(!valid_promotion_age(15));
        assert!(valid_promotion_age(16));
    }

    #[test]
    fn scouting_and_scrim_values_are_bounded() {
        assert_eq!(scouting_uncertainty(90), 2);
        assert_eq!(scrim_chemistry_delta(0), 2);
        assert_eq!(scrim_chemistry_delta(1), 1);
        assert_eq!(scrim_chemistry_delta(2), 0);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn player(id: &str, age: u8) -> PlayerRegistration {
        PlayerRegistration {
            player_id: id.to_string(),
            age,
        }
    }

    #[test]
    fn accepts_first_team_roster_at_both_limits() {
        let minimum = vec![player("p1", 20); MIN_TEAM_ROSTER];
        let maximum = vec![player("p2", 20); MAX_TEAM_ROSTER];
        assert!(validate_roster(&minimum, RosterKind::FirstTeam).is_ok());
        assert!(validate_roster(&maximum, RosterKind::FirstTeam).is_ok());
    }

    #[test]
    fn rejects_roster_outside_six_to_ten() {
        let too_small = vec![player("p1", 20); 5];
        let too_large = vec![player("p1", 20); 11];
        assert!(matches!(
            validate_roster(&too_small, RosterKind::FirstTeam),
            Err(DomainError::InvalidRosterSize { .. })
        ));
        assert!(matches!(
            validate_roster(&too_large, RosterKind::Academy),
            Err(DomainError::InvalidRosterSize { .. })
        ));
    }

    #[test]
    fn academy_age_range_is_thirteen_to_nineteen() {
        let valid = (13..=19)
            .map(|age| player("academy", age))
            .collect::<Vec<_>>();
        assert!(validate_roster(&valid, RosterKind::Academy).is_ok());
        let invalid = vec![player("too-young", 12); MIN_TEAM_ROSTER];
        assert!(matches!(
            validate_roster(&invalid, RosterKind::Academy),
            Err(DomainError::AcademyAgeOutOfRange { .. })
        ));
    }

    #[test]
    fn promotion_requires_age_sixteen_and_a_free_roster_slot() {
        assert!(validate_academy_promotion(&player("u16", 16), 9).is_ok());
        assert!(matches!(
            validate_academy_promotion(&player("u15", 15), 9),
            Err(DomainError::PlayerTooYoungForPromotion { .. })
        ));
        assert_eq!(
            validate_academy_promotion(&player("u18", 18), 10),
            Err(DomainError::FirstTeamFull)
        );
    }
}
