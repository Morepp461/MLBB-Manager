//! Versioned database package and world-domain validation primitives.

pub const CURRENT_CONTENT_SCHEMA: u32 = 1;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct DatabasePackageManifest {
    pub package_id: String,
    pub version: String,
    pub content_schema_version: u32,
    pub min_game_version: String,
    pub license_id: String,
    pub source_name: String,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum DatabaseError {
    InvalidPackageId,
    InvalidSemanticVersion,
    UnsupportedContentSchema { found: u32, supported: u32 },
    MissingProvenance,
    InvalidAttribute { key: String, value: i32 },
    InvalidRosterCount { count: usize },
}

pub fn validate_package_manifest(m: &DatabasePackageManifest) -> Result<(), DatabaseError> {
    let id = m.package_id.as_str();
    if id.is_empty()
        || id.len() > 80
        || !id
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || "._:-".contains(c))
        || !id.chars().next().is_some_and(|c| c.is_ascii_alphanumeric())
    {
        return Err(DatabaseError::InvalidPackageId);
    }
    if !is_semver(&m.version) || !is_semver(&m.min_game_version) {
        return Err(DatabaseError::InvalidSemanticVersion);
    }
    if m.content_schema_version != CURRENT_CONTENT_SCHEMA {
        return Err(DatabaseError::UnsupportedContentSchema {
            found: m.content_schema_version,
            supported: CURRENT_CONTENT_SCHEMA,
        });
    }
    if m.license_id.trim().is_empty() || m.source_name.trim().is_empty() {
        return Err(DatabaseError::MissingProvenance);
    }
    Ok(())
}

pub fn validate_attribute(key: &str, value: i32) -> Result<(), DatabaseError> {
    if key.trim().is_empty() || !(1..=100).contains(&value) {
        return Err(DatabaseError::InvalidAttribute {
            key: key.to_owned(),
            value,
        });
    }
    Ok(())
}

pub fn validate_roster_count(count: usize) -> Result<(), DatabaseError> {
    if (6..=10).contains(&count) {
        Ok(())
    } else {
        Err(DatabaseError::InvalidRosterCount { count })
    }
}

pub const fn community_may_change_competition_rules() -> bool {
    false
}

fn is_semver(value: &str) -> bool {
    let core = value.split(['-', '+']).next().unwrap_or_default();
    let parts: Vec<&str> = core.split('.').collect();
    parts.len() == 3
        && parts.iter().all(|p| {
            !p.is_empty()
                && p.bytes().all(|b| b.is_ascii_digit())
                && (p == &"0" || !p.starts_with('0'))
        })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn manifest() -> DatabasePackageManifest {
        DatabasePackageManifest {
            package_id: "community.example".into(),
            version: "1.2.3".into(),
            content_schema_version: 1,
            min_game_version: "0.1.0".into(),
            license_id: "CC0-1.0".into(),
            source_name: "fixture".into(),
        }
    }

    #[test]
    fn accepts_manifest() {
        assert_eq!(validate_package_manifest(&manifest()), Ok(()));
    }

    #[test]
    fn rejects_missing_provenance() {
        let mut m = manifest();
        m.license_id.clear();
        assert_eq!(
            validate_package_manifest(&m),
            Err(DatabaseError::MissingProvenance)
        );
    }

    #[test]
    fn rejects_schema_mismatch() {
        let mut m = manifest();
        m.content_schema_version = 2;
        assert_eq!(
            validate_package_manifest(&m),
            Err(DatabaseError::UnsupportedContentSchema {
                found: 2,
                supported: 1
            })
        );
    }

    #[test]
    fn validates_attributes_and_rosters() {
        assert!(validate_attribute("mechanics", 100).is_ok());
        assert!(validate_attribute("mechanics", 0).is_err());
        assert!(validate_attribute("", 50).is_err());
        assert!(validate_roster_count(6).is_ok());
        assert!(validate_roster_count(10).is_ok());
        assert!(validate_roster_count(11).is_err());
    }

    #[test]
    fn community_rules_are_immutable() {
        assert!(!community_may_change_competition_rules());
    }
}
