//! GM career creation and official-slot validation rules.

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum CareerStartMode {
    TakeJob,
    CreateOrganization,
    Unemployed,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum ManagerBackground {
    Beginner,
    FormerPro,
    FormerCoach,
    Analyst,
    ExperiencedManager,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Difficulty {
    Noob,
    Medium,
    Proplayer,
    God,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum CareerError {
    InvalidManagerName,
    InvalidBackground,
    InvalidDifficulty,
    MissingOrganization,
    MissingOfficialSlot,
    SlotInactive,
    SlotCompetitionMismatch,
    SlotAlreadyReplaced,
    InvalidRosterPlan,
}

pub fn validate_manager_name(name: &str) -> Result<(), CareerError> {
    let value = name.trim();
    if value.is_empty() || value.chars().count() > 80 {
        return Err(CareerError::InvalidManagerName);
    }
    Ok(())
}

pub fn validate_roster_plan(first_team: u8, academy: u8) -> Result<(), CareerError> {
    if !(6..=10).contains(&first_team) || !(6..=10).contains(&academy) {
        return Err(CareerError::InvalidRosterPlan);
    }
    Ok(())
}

pub fn validate_official_slot(
    selected_competition: &str,
    slot_competition: &str,
    slot_active: bool,
    already_replaced: bool,
) -> Result<(), CareerError> {
    if selected_competition.trim().is_empty() || slot_competition.trim().is_empty() {
        return Err(CareerError::MissingOfficialSlot);
    }
    if !slot_active {
        return Err(CareerError::SlotInactive);
    }
    if selected_competition != slot_competition {
        return Err(CareerError::SlotCompetitionMismatch);
    }
    if already_replaced {
        return Err(CareerError::SlotAlreadyReplaced);
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn manager_name_is_bounded_and_trimmed() {
        assert!(validate_manager_name("  Kunam  ").is_ok());
        assert_eq!(
            validate_manager_name("  "),
            Err(CareerError::InvalidManagerName)
        );
        assert_eq!(
            validate_manager_name(&"x".repeat(81)),
            Err(CareerError::InvalidManagerName)
        );
    }

    #[test]
    fn roster_plan_obeys_six_to_ten_rule_for_both_teams() {
        assert!(validate_roster_plan(6, 10).is_ok());
        assert_eq!(
            validate_roster_plan(5, 8),
            Err(CareerError::InvalidRosterPlan)
        );
        assert_eq!(
            validate_roster_plan(8, 11),
            Err(CareerError::InvalidRosterPlan)
        );
    }

    #[test]
    fn official_slot_must_be_active_and_belong_to_selected_competition() {
        assert!(validate_official_slot("mpl-id", "mpl-id", true, false).is_ok());
        assert_eq!(
            validate_official_slot("mpl-id", "mpl-ph", true, false),
            Err(CareerError::SlotCompetitionMismatch)
        );
        assert_eq!(
            validate_official_slot("mpl-id", "mpl-id", false, false),
            Err(CareerError::SlotInactive)
        );
        assert_eq!(
            validate_official_slot("mpl-id", "mpl-id", true, true),
            Err(CareerError::SlotAlreadyReplaced)
        );
    }
}
