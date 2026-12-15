//! Typed world-data entities. Runtime IDs are stable strings so imported packages
//! can preserve references across updates without relying on row order.

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Country {
    pub id: String,
    pub name: String,
    pub region_id: String,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Region {
    pub id: String,
    pub name: String,
    pub macro_region: String,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Organization {
    pub id: String,
    pub name: String,
    pub country_id: Option<String>,
    pub is_fictional: bool,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum TeamType {
    First,
    Academy,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Team {
    pub id: String,
    pub organization_id: String,
    pub name: String,
    pub team_type: TeamType,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PlayerProfile {
    pub id: String,
    pub display_name: String,
    pub birth_date: Option<String>,
    pub nationality_country_id: Option<String>,
    pub primary_role_id: Option<String>,
    pub is_active: bool,
    pub is_fictional: bool,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct StaffProfile {
    pub id: String,
    pub display_name: String,
    pub specialization: String,
    pub country_id: Option<String>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct CompetitionDefinition {
    pub id: String,
    pub name: String,
    pub region_id: Option<String>,
    pub country_id: Option<String>,
    pub tier: String,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct AttributeValue {
    pub key: String,
    pub value: u8,
}

pub fn validate_stable_id(id: &str) -> bool {
    !id.is_empty()
        && id.len() <= 80
        && id.chars().next().is_some_and(|c| c.is_ascii_alphanumeric())
        && id
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || "._:-".contains(c))
}

pub fn validate_attributes(values: &[AttributeValue]) -> bool {
    let mut keys = std::collections::HashSet::new();
    values
        .iter()
        .all(|v| !v.key.trim().is_empty() && (1..=100).contains(&v.value) && keys.insert(&v.key))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn stable_ids_reject_unsafe_or_empty_values() {
        assert!(validate_stable_id("org:sea.001"));
        assert!(!validate_stable_id("../bad"));
        assert!(!validate_stable_id(""));
    }

    #[test]
    fn attributes_are_bounded_and_unique() {
        assert!(validate_attributes(&[AttributeValue {
            key: "mechanics".into(),
            value: 80
        }]));
        assert!(!validate_attributes(&[AttributeValue {
            key: "mechanics".into(),
            value: 0
        }]));
        assert!(!validate_attributes(&[
            AttributeValue {
                key: "mental".into(),
                value: 70
            },
            AttributeValue {
                key: "mental".into(),
                value: 80
            },
        ]));
    }
}
