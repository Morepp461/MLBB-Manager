//! Deterministic living-world decisions shared by career simulation and data tooling.
//! The AI uses observable current ability and contractual data only; it never reads hidden potential.

use std::collections::HashSet;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct OrganizationStrategy {
    pub transfer_aggressiveness: u8,
    pub youth_preference: u8,
    pub superstar_preference: u8,
    pub financial_conservatism: u8,
    pub domestic_preference: u8,
    pub risk_tolerance: u8,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TransferCandidate {
    pub id: String,
    pub role: String,
    pub age: u8,
    pub current_ability: u8,
    pub expected_annual_salary: u64,
    pub estimated_fee: u64,
    pub is_local: bool,
    pub is_available: bool,
    pub verified_role_fit: u8,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TransferRecommendation {
    pub candidate_id: String,
    pub score: u32,
    pub total_cost: u64,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum RegenOrigin {
    Local,
    ProfessionalCountry,
    NoProfessionalLeague,
}

fn bounded(value: u8) -> u32 {
    value.min(100) as u32
}

fn stable_tie(seed: u64, id: &str) -> u32 {
    id.bytes()
        .fold(seed ^ 0x9E37_79B9_7F4A_7C15, |state, byte| {
            state
                .wrapping_add(byte as u64)
                .wrapping_mul(6_364_136_223_846_793_005)
                .wrapping_add(1_442_695_040_888_963_407)
        }) as u32
}

/// Returns legal transfer targets ordered by score. Salary and transfer fee must both fit
/// the supplied one-off budget; unavailable players and invalid IDs are never recommended.
pub fn rank_transfer_candidates(
    strategy: OrganizationStrategy,
    available_budget: u64,
    candidates: &[TransferCandidate],
    seed: u64,
) -> Vec<TransferRecommendation> {
    let mut seen = HashSet::new();
    let mut ranked = candidates
        .iter()
        .filter_map(|candidate| {
            if candidate.id.trim().is_empty()
                || !seen.insert(candidate.id.as_str())
                || !candidate.is_available
                || candidate.current_ability == 0
                || candidate.verified_role_fit == 0
                || candidate.expected_annual_salary > available_budget
                || candidate.estimated_fee > available_budget - candidate.expected_annual_salary
            {
                return None;
            }

            let ability = bounded(candidate.current_ability) * 4;
            let role_fit = bounded(candidate.verified_role_fit) * 2;
            let youth = if candidate.age <= 20 {
                bounded(strategy.youth_preference) * 2
            } else if candidate.age <= 23 {
                bounded(strategy.youth_preference)
            } else {
                0
            };
            let star =
                bounded(strategy.superstar_preference) * bounded(candidate.current_ability) / 100;
            let domestic = if candidate.is_local {
                bounded(strategy.domestic_preference)
            } else {
                0
            };
            let salary_ratio = candidate
                .expected_annual_salary
                .saturating_mul(100)
                .checked_div(available_budget)
                .unwrap_or(100)
                .min(100) as u32;
            let financial_penalty = bounded(strategy.financial_conservatism) * salary_ratio / 2;
            let fee_penalty = (candidate.estimated_fee.saturating_mul(100)
                / available_budget.max(1))
            .min(100) as u32;
            let score = ability
                .saturating_add(role_fit)
                .saturating_add(youth)
                .saturating_add(star)
                .saturating_add(domestic)
                .saturating_add(bounded(strategy.transfer_aggressiveness))
                .saturating_add(bounded(strategy.risk_tolerance) / 2)
                .saturating_sub(financial_penalty)
                .saturating_sub(fee_penalty);
            Some(TransferRecommendation {
                candidate_id: candidate.id.clone(),
                score: score.saturating_add(stable_tie(seed, &candidate.id) % 7),
                total_cost: candidate
                    .expected_annual_salary
                    .saturating_add(candidate.estimated_fee),
            })
        })
        .collect::<Vec<_>>();

    ranked.sort_by(|left, right| {
        right
            .score
            .cmp(&left.score)
            .then_with(|| left.candidate_id.cmp(&right.candidate_id))
    });
    ranked
}

/// Generates the required 90/7/3 youth-origin split using largest-remainder allocation,
/// then deterministically shuffles it. For 1,000 prospects this is exactly 900/70/30.
pub fn generate_regen_origins(count: usize, seed: u64) -> Vec<RegenOrigin> {
    if count == 0 {
        return Vec::new();
    }

    let weights = [90_u128, 7_u128, 3_u128];
    let mut counts = [0_usize; 3];
    let mut remainders = [0_u128; 3];
    for (index, weight) in weights.iter().enumerate() {
        let numerator = count as u128 * weight;
        counts[index] = (numerator / 100) as usize;
        remainders[index] = numerator % 100;
    }
    let unassigned = count - counts.iter().sum::<usize>();
    let mut order = [0_usize, 1, 2];
    order.sort_by(|left, right| {
        remainders[*right]
            .cmp(&remainders[*left])
            .then_with(|| left.cmp(right))
    });
    for index in order.into_iter().take(unassigned) {
        counts[index] += 1;
    }
    let [local, professional, no_league] = counts;
    let mut origins = Vec::with_capacity(count);
    origins.extend(std::iter::repeat_n(RegenOrigin::Local, local));
    origins.extend(std::iter::repeat_n(
        RegenOrigin::ProfessionalCountry,
        professional,
    ));
    origins.extend(std::iter::repeat_n(
        RegenOrigin::NoProfessionalLeague,
        no_league,
    ));

    let mut state = if seed == 0 { 1 } else { seed };
    for index in (1..origins.len()).rev() {
        state = state
            .wrapping_mul(6_364_136_223_846_793_005)
            .wrapping_add(1_442_695_040_888_963_407);
        let swap_index = (state as usize) % (index + 1);
        origins.swap(index, swap_index);
    }
    origins
}

#[cfg(test)]
mod tests {
    use super::*;

    fn strategy() -> OrganizationStrategy {
        OrganizationStrategy {
            transfer_aggressiveness: 70,
            youth_preference: 80,
            superstar_preference: 60,
            financial_conservatism: 50,
            domestic_preference: 65,
            risk_tolerance: 45,
        }
    }

    #[test]
    fn transfer_recommendations_respect_budget_availability_and_unique_ids() {
        let candidates = vec![
            TransferCandidate {
                id: "player:local-1".into(),
                role: "jungle".into(),
                age: 19,
                current_ability: 80,
                expected_annual_salary: 20,
                estimated_fee: 30,
                is_local: true,
                is_available: true,
                verified_role_fit: 90,
            },
            TransferCandidate {
                id: "player:over-budget".into(),
                role: "mid".into(),
                age: 21,
                current_ability: 99,
                expected_annual_salary: 90,
                estimated_fee: 20,
                is_local: true,
                is_available: true,
                verified_role_fit: 95,
            },
            TransferCandidate {
                id: "player:local-1".into(),
                role: "roam".into(),
                age: 20,
                current_ability: 95,
                expected_annual_salary: 10,
                estimated_fee: 10,
                is_local: true,
                is_available: true,
                verified_role_fit: 95,
            },
            TransferCandidate {
                id: "player:unavailable".into(),
                role: "gold".into(),
                age: 18,
                current_ability: 99,
                expected_annual_salary: 1,
                estimated_fee: 1,
                is_local: true,
                is_available: false,
                verified_role_fit: 99,
            },
        ];
        let ranked = rank_transfer_candidates(strategy(), 100, &candidates, 42);
        assert_eq!(ranked.len(), 1);
        assert_eq!(ranked[0].candidate_id, "player:local-1");
        assert_eq!(ranked[0].total_cost, 50);
    }

    #[test]
    fn regen_distribution_is_exact_and_deterministic_for_thousand_players() {
        let first = generate_regen_origins(1_000, 123);
        let second = generate_regen_origins(1_000, 123);
        assert_eq!(first, second);
        assert_eq!(
            first.iter().filter(|v| **v == RegenOrigin::Local).count(),
            900
        );
        assert_eq!(
            first
                .iter()
                .filter(|v| **v == RegenOrigin::ProfessionalCountry)
                .count(),
            70
        );
        assert_eq!(
            first
                .iter()
                .filter(|v| **v == RegenOrigin::NoProfessionalLeague)
                .count(),
            30
        );
    }

    #[test]
    fn regen_handles_small_and_empty_batches() {
        assert!(generate_regen_origins(0, 9).is_empty());
        let three = generate_regen_origins(3, 1);
        assert_eq!(
            three.iter().filter(|v| **v == RegenOrigin::Local).count(),
            3
        );
        let ten = generate_regen_origins(10, 1);
        assert_eq!(ten.iter().filter(|v| **v == RegenOrigin::Local).count(), 9);
        assert_eq!(
            ten.iter()
                .filter(|v| **v == RegenOrigin::ProfessionalCountry)
                .count(),
            1
        );
        assert_eq!(
            ten.iter()
                .filter(|v| **v == RegenOrigin::NoProfessionalLeague)
                .count(),
            0
        );
        assert_eq!(generate_regen_origins(1, 9), vec![RegenOrigin::Local]);
    }
}
