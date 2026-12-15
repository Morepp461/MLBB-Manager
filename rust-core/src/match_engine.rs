//! Full seeded match simulation: AI draft, tactical pressure, objectives, structures,
//! player/team statistics and replayable event timelines. No proprietary game assets.
use std::collections::HashSet;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Philosophy {
    EarlyAggression,
    LateScaling,
    PickOff,
    Teamfight,
    SplitPush,
    ObjectiveControl,
}
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Role {
    Exp,
    Jungle,
    Mid,
    Gold,
    Roam,
}
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum SpeedMode {
    X1,
    X2,
    X5,
    X10,
    Instant,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct HeroSkill {
    pub hero_id: String,
    pub proficiency: u8,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PlayerInput {
    pub id: String,
    pub name: String,
    pub role: Role,
    pub mechanics: u8,
    pub tactics: u8,
    pub teamplay: u8,
    pub mental: u8,
    pub fatigue: u8,
    pub form: u8,
    pub hero_pool: Vec<HeroSkill>,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct CoachInput {
    pub draft_knowledge: u8,
    pub meta_knowledge: u8,
    pub adaptation: u8,
    pub preparation: u8,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TeamInput {
    pub id: String,
    pub name: String,
    pub players: Vec<PlayerInput>,
    pub philosophy: Philosophy,
    pub chemistry: u8,
    pub coach: CoachInput,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct HeroCandidate {
    pub id: String,
    pub role: Role,
    pub power: u8,
    pub early: u8,
    pub late: u8,
    pub engage: u8,
    pub pickoff: u8,
    pub objective: u8,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct DraftAction {
    pub team_id: String,
    pub action: String,
    pub hero_id: String,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct DraftResult {
    pub actions: Vec<DraftAction>,
    pub home_picks: Vec<String>,
    pub away_picks: Vec<String>,
    pub home_score: i32,
    pub away_score: i32,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PlayerStats {
    pub player_id: String,
    pub hero_id: String,
    pub kills: u16,
    pub deaths: u16,
    pub assists: u16,
    pub gold: u32,
    pub damage: u32,
    pub rating: u8,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MatchEvent {
    pub minute: u16,
    pub lane: String,
    pub kind: String,
    pub description: String,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct TeamStats {
    pub kills: u16,
    pub deaths: u16,
    pub assists: u16,
    pub gold: u32,
    pub turrets: u8,
    pub turtles: u8,
    pub lords: u8,
    pub base_health: u8,
    pub damage: u32,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct GameResult {
    pub winner_id: String,
    pub duration_minutes: u16,
    pub home: TeamStats,
    pub away: TeamStats,
    pub home_players: Vec<PlayerStats>,
    pub away_players: Vec<PlayerStats>,
    pub events: Vec<MatchEvent>,
    pub draft: DraftResult,
    pub seed: u64,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct SeriesResult {
    pub winner_id: String,
    pub draw: bool,
    pub home_wins: u8,
    pub away_wins: u8,
    pub games: Vec<GameResult>,
    pub engine_version: String,
}
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum EngineError {
    InvalidRoster(String),
    DuplicateRole(String),
    InsufficientHeroPool,
}

struct Rng(u64);
impl Rng {
    fn new(seed: u64) -> Self {
        Self(seed ^ 0x9E37_79B9_7F4A_7C15)
    }
    fn next(&mut self) -> u64 {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 7;
        self.0 ^= self.0 << 17;
        self.0
    }
    fn range(&mut self, max: u64) -> u64 {
        if max == 0 {
            0
        } else {
            self.next() % max
        }
    }
}
fn avg(values: impl Iterator<Item = u8>) -> i32 {
    let values: Vec<i32> = values.map(i32::from).collect();
    if values.is_empty() {
        50
    } else {
        values.iter().sum::<i32>() / values.len() as i32
    }
}
fn player_for_role(team: &TeamInput, role: Role) -> Option<&PlayerInput> {
    team.players.iter().find(|p| p.role == role)
}
fn validate(team: &TeamInput) -> Result<(), EngineError> {
    if team.players.len() != 5 {
        return Err(EngineError::InvalidRoster(team.id.clone()));
    }
    let mut roles = HashSet::new();
    for p in &team.players {
        if !roles.insert(p.role) {
            return Err(EngineError::DuplicateRole(team.id.clone()));
        }
    }
    Ok(())
}
fn philosophy_value(style: Philosophy, hero: &HeroCandidate, late: bool) -> i32 {
    match style {
        Philosophy::EarlyAggression => i32::from(hero.early),
        Philosophy::LateScaling => i32::from(if late {
            hero.late
        } else {
            hero.late.saturating_sub(15)
        }),
        Philosophy::PickOff => i32::from(hero.pickoff),
        Philosophy::Teamfight => i32::from(hero.engage),
        Philosophy::SplitPush => i32::from(hero.power),
        Philosophy::ObjectiveControl => i32::from(hero.objective),
    }
}
fn hero_proficiency(player: &PlayerInput, hero: &str) -> i32 {
    player
        .hero_pool
        .iter()
        .find(|h| h.hero_id == hero)
        .map(|h| i32::from(h.proficiency))
        .unwrap_or(0)
}
fn team_power(team: &TeamInput) -> i32 {
    avg(team.players.iter().map(|p| p.mechanics)) * 30 / 100
        + avg(team.players.iter().map(|p| p.tactics)) * 20 / 100
        + avg(team.players.iter().map(|p| p.teamplay)) * 15 / 100
        + avg(team.players.iter().map(|p| p.mental)) * 10 / 100
        + i32::from(team.chemistry) * 10 / 100
        + avg(team.players.iter().map(|p| p.form)) * 10 / 100
        - avg(team.players.iter().map(|p| p.fatigue)) * 5 / 100
}
fn choose_hero<'a>(
    team: &TeamInput,
    role: Role,
    heroes: &'a [HeroCandidate],
    banned: &HashSet<String>,
    late: bool,
    rng: &mut Rng,
) -> Option<&'a HeroCandidate> {
    let player = player_for_role(team, role)?;
    heroes
        .iter()
        .filter(|h| h.role == role && !banned.contains(&h.id))
        .max_by_key(|h| {
            let skill = hero_proficiency(player, &h.id);
            let familiarity = if skill == 0 { 25 } else { skill };
            i32::from(h.power) * 2
                + familiarity
                + philosophy_value(team.philosophy, h, late)
                + i32::from(team.coach.draft_knowledge) / 4
                + i32::from(team.coach.meta_knowledge) / 5
                + rng.range(7) as i32
        })
}
pub fn run_ai_draft(
    home: &TeamInput,
    away: &TeamInput,
    heroes: &[HeroCandidate],
    seed: u64,
    game_number: u8,
) -> Result<DraftResult, EngineError> {
    validate(home)?;
    validate(away)?;
    if heroes.len() < 10 {
        return Err(EngineError::InsufficientHeroPool);
    }
    let required_roles = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
    if required_roles
        .iter()
        .any(|role| heroes.iter().filter(|hero| hero.role == *role).count() < 2)
    {
        return Err(EngineError::InsufficientHeroPool);
    }
    let mut rng = Rng::new(seed ^ u64::from(game_number));
    let mut banned = HashSet::new();
    let mut actions = Vec::new();
    // Three bans per side, prioritising the opponent's strongest known comfort picks.
    for (team, opponent) in [(home, away), (away, home)] {
        for _ in 0..3 {
            let target = heroes
                .iter()
                .filter(|candidate| {
                    !banned.contains(&candidate.id)
                        && heroes
                            .iter()
                            .filter(|hero| {
                                hero.role == candidate.role && !banned.contains(&hero.id)
                            })
                            .count()
                            > 2
                })
                .max_by_key(|candidate| {
                    let comfort = opponent
                        .players
                        .iter()
                        .map(|player| hero_proficiency(player, &candidate.id))
                        .max()
                        .unwrap_or(0);
                    comfort * 2 + i32::from(candidate.power)
                })
                .map(|candidate| candidate.id.clone());
            if let Some(id) = target {
                banned.insert(id.clone());
                actions.push(DraftAction {
                    team_id: team.id.clone(),
                    action: "BAN".into(),
                    hero_id: id,
                });
            }
        }
    }
    let roles = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
    let mut home_picks = Vec::new();
    let mut away_picks = Vec::new();
    // Snake draft: home 1, away 2, home 2, away 2, home 2, away 1.
    let order = [0usize, 1, 1, 0, 0, 1, 1, 0, 0, 1];
    for side in &order {
        let team = if *side == 0 { home } else { away };
        // Picks are stored in role order for each team, independent of snake-draft order.
        let pick_index = if *side == 0 {
            home_picks.len()
        } else {
            away_picks.len()
        };
        let role = roles[pick_index];
        let hero = choose_hero(team, role, heroes, &banned, false, &mut rng)
            .or_else(|| {
                heroes
                    .iter()
                    .find(|h| h.role == role && !banned.contains(&h.id))
            })
            .ok_or(EngineError::InsufficientHeroPool)?;
        banned.insert(hero.id.clone());
        if *side == 0 {
            home_picks.push(hero.id.clone());
        } else {
            away_picks.push(hero.id.clone());
        }
        actions.push(DraftAction {
            team_id: team.id.clone(),
            action: "PICK".into(),
            hero_id: hero.id.clone(),
        });
    }
    let draft_score = |team: &TeamInput, picks: &[String]| -> i32 {
        let roles = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
        let proficiency = team
            .players
            .iter()
            .map(|player| {
                roles
                    .iter()
                    .position(|role| *role == player.role)
                    .and_then(|index| picks.get(index))
                    .map(|hero_id| hero_proficiency(player, hero_id))
                    .unwrap_or(0)
            })
            .sum::<i32>();
        team_power(team) + proficiency / 10 + i32::from(team.coach.preparation) / 5
    };
    Ok(DraftResult {
        home_score: draft_score(home, &home_picks),
        away_score: draft_score(away, &away_picks),
        actions,
        home_picks,
        away_picks,
    })
}
fn player_stats(team: &TeamInput, picks: &[String]) -> Vec<PlayerStats> {
    let roles = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
    team.players
        .iter()
        .map(|player| {
            let hero = roles
                .iter()
                .position(|role| *role == player.role)
                .and_then(|index| picks.get(index))
                .cloned()
                .unwrap_or_default();
            PlayerStats {
                player_id: player.id.clone(),
                hero_id: hero,
                kills: 0,
                deaths: 0,
                assists: 0,
                gold: 2000,
                damage: 0,
                rating: 50,
            }
        })
        .collect()
}
fn record_event(events: &mut Vec<MatchEvent>, minute: u16, lane: &str, kind: &str, desc: String) {
    events.push(MatchEvent {
        minute,
        lane: lane.into(),
        kind: kind.into(),
        description: desc,
    });
}
pub fn simulate_game(
    home: &TeamInput,
    away: &TeamInput,
    heroes: &[HeroCandidate],
    seed: u64,
    game_number: u8,
) -> Result<GameResult, EngineError> {
    validate(home)?;
    validate(away)?;
    let draft = run_ai_draft(home, away, heroes, seed, game_number)?;
    let mut rng = Rng::new(seed ^ (u64::from(game_number) << 32));
    let mut home_stats = TeamStats {
        kills: 0,
        deaths: 0,
        assists: 0,
        gold: 25000,
        turrets: 0,
        turtles: 0,
        lords: 0,
        base_health: 100,
        damage: 0,
    };
    let mut away_stats = home_stats.clone();
    let mut hp = player_stats(home, &draft.home_picks);
    let mut ap = player_stats(away, &draft.away_picks);
    let mut events = Vec::new();
    let mut lane_pressure = [0i32; 3];
    let home_power = team_power(home) + draft.home_score / 5;
    let away_power = team_power(away) + draft.away_score / 5;
    let mut home_base = 100i32;
    let mut away_base = 100i32;
    let mut home_towers = 3u8;
    let mut away_towers = 3u8;
    let mut home_lord = 0u8;
    let mut away_lord = 0u8;
    let mut duration_minutes = 0u16;
    for tick in 1..=40 {
        let minute = tick;
        duration_minutes = minute;
        let phase_late = tick >= 25;
        let home_style = match home.philosophy {
            Philosophy::EarlyAggression => 7,
            Philosophy::LateScaling if phase_late => 8,
            Philosophy::PickOff => 5,
            Philosophy::Teamfight => 6,
            Philosophy::SplitPush => 7,
            Philosophy::ObjectiveControl => 6,
            _ => 3,
        };
        let away_style = match away.philosophy {
            Philosophy::EarlyAggression => 7,
            Philosophy::LateScaling if phase_late => 8,
            Philosophy::PickOff => 5,
            Philosophy::Teamfight => 6,
            Philosophy::SplitPush => 7,
            Philosophy::ObjectiveControl => 6,
            _ => 3,
        };
        for pressure in &mut lane_pressure {
            *pressure +=
                (home_power - away_power) / 12 + home_style - away_style + rng.range(9) as i32 - 4;
        }
        home_stats.gold += (1800 + home_power.max(0) as u32 * 12) / 4;
        away_stats.gold += (1800 + away_power.max(0) as u32 * 12) / 4;
        let lane = (rng.range(3)) as usize;
        let edge = home_power - away_power + lane_pressure[lane] / 5 + rng.range(31) as i32 - 15;
        if rng.range(100) < 58 {
            let home_wins_fight = edge >= 0;
            if home_wins_fight {
                home_stats.kills += 1;
                away_stats.deaths += 1;
                home_stats.assists += 2;
                let killer = rng.range(5) as usize;
                if let Some(p) = hp.get_mut(killer) {
                    p.kills += 1;
                    p.gold += 350;
                    p.damage += 900;
                }
                for _ in 0..2 {
                    if let Some(p) = hp.get_mut(rng.range(5) as usize) {
                        p.assists += 1;
                        p.gold += 100;
                        p.damage += 300;
                    }
                }
                if let Some(p) = ap.get_mut(rng.range(5) as usize) {
                    p.deaths += 1;
                    p.damage += 250;
                }
                home_stats.damage += 2200;
                away_stats.damage += 1100;
            } else {
                away_stats.kills += 1;
                home_stats.deaths += 1;
                away_stats.assists += 2;
                let killer = rng.range(5) as usize;
                if let Some(p) = ap.get_mut(killer) {
                    p.kills += 1;
                    p.gold += 350;
                    p.damage += 900;
                }
                for _ in 0..2 {
                    if let Some(p) = ap.get_mut(rng.range(5) as usize) {
                        p.assists += 1;
                        p.gold += 100;
                        p.damage += 300;
                    }
                }
                if let Some(p) = hp.get_mut(rng.range(5) as usize) {
                    p.deaths += 1;
                    p.damage += 250;
                }
                away_stats.damage += 2200;
                home_stats.damage += 1100;
            }
            if tick % 5 == 0 {
                record_event(
                    &mut events,
                    minute,
                    ["EXP", "MID", "GOLD"][lane],
                    "TEAMFIGHT",
                    format!(
                        "{} memenangkan pertarungan tim di lane {}.",
                        if home_wins_fight {
                            &home.name
                        } else {
                            &away.name
                        },
                        ["EXP", "MID", "GOLD"][lane]
                    ),
                );
            }
        }
        if tick % 6 == 0 {
            let home_obj = home_power + rng.range(31) as i32 - 15 >= away_power;
            if home_obj {
                home_stats.turtles += 1;
            } else {
                away_stats.turtles += 1;
            }
            record_event(
                &mut events,
                minute,
                "JUNGLE",
                "TURTLE",
                format!(
                    "{} mengamankan Turtle.",
                    if home_obj { &home.name } else { &away.name }
                ),
            );
        }
        if tick % 10 == 0 {
            let home_obj = home_power + home_lord as i32 * 5 + rng.range(31) as i32 - 15
                >= away_power + away_lord as i32 * 5;
            if home_obj {
                home_lord += 1;
                home_stats.lords += 1;
            } else {
                away_lord += 1;
                away_stats.lords += 1;
            }
            record_event(
                &mut events,
                minute,
                "JUNGLE",
                "LORD",
                format!(
                    "{} mengamankan Lord.",
                    if home_obj { &home.name } else { &away.name }
                ),
            );
        }
        if tick % 8 == 0 {
            let lane_name = ["EXP", "MID", "GOLD"][lane];
            if lane_pressure[lane] >= 0 && away_towers > 0 {
                away_towers -= 1;
                home_stats.turrets += 1;
                record_event(
                    &mut events,
                    minute,
                    lane_name,
                    "TURRET",
                    format!("{} menghancurkan turret.", home.name),
                );
            } else if home_towers > 0 {
                home_towers -= 1;
                away_stats.turrets += 1;
                record_event(
                    &mut events,
                    minute,
                    lane_name,
                    "TURRET",
                    format!("{} menghancurkan turret.", away.name),
                );
            }
        }
        if tick >= 30 && tick % 3 == 0 {
            if home_stats.gold + home_lord as u32 * 3000 > away_stats.gold + away_lord as u32 * 3000
            {
                let siege_damage = 12 + i32::from(home_lord) * 5;
                away_base = (away_base - siege_damage).max(0);
            } else {
                let siege_damage = 12 + i32::from(away_lord) * 5;
                home_base = (home_base - siege_damage).max(0);
            }
            if home_base == 0 || away_base == 0 {
                break;
            }
        }
    }
    let home_player_gold = hp.iter().map(|player| player.gold).sum::<u32>();
    let away_player_gold = ap.iter().map(|player| player.gold).sum::<u32>();
    let home_gold_share = home_stats.gold.saturating_sub(home_player_gold) / 5;
    let away_gold_share = away_stats.gold.saturating_sub(away_player_gold) / 5;
    for player in &mut hp {
        player.gold += home_gold_share;
        player.damage = player.damage.max(1);
    }
    for player in &mut ap {
        player.gold += away_gold_share;
        player.damage = player.damage.max(1);
    }
    home_stats.gold = hp.iter().map(|player| player.gold).sum();
    away_stats.gold = ap.iter().map(|player| player.gold).sum();
    home_stats.damage = hp.iter().map(|player| player.damage).sum();
    away_stats.damage = ap.iter().map(|player| player.damage).sum();

    let home_score = home_stats.kills as i32 * 3
        + home_stats.turrets as i32 * 5
        + home_stats.turtles as i32 * 4
        + home_stats.lords as i32 * 8
        + home_stats.gold as i32 / 500
        + (100 - away_base) * 2;
    let away_score = away_stats.kills as i32 * 3
        + away_stats.turrets as i32 * 5
        + away_stats.turtles as i32 * 4
        + away_stats.lords as i32 * 8
        + away_stats.gold as i32 / 500
        + (100 - home_base) * 2;
    let winner_home = if home_base == 0 {
        false
    } else if away_base == 0 {
        true
    } else if home_score == away_score {
        rng.range(2) == 0
    } else {
        home_score > away_score
    };
    home_stats.base_health = home_base as u8;
    away_stats.base_health = away_base as u8;
    for p in &mut hp {
        p.rating = (50 + p.kills as i32 * 4 + p.assists as i32 * 2 - p.deaths as i32 * 3
            + (p.damage / 1000) as i32)
            .clamp(1, 100) as u8;
    }
    for p in &mut ap {
        p.rating = (50 + p.kills as i32 * 4 + p.assists as i32 * 2 - p.deaths as i32 * 3
            + (p.damage / 1000) as i32)
            .clamp(1, 100) as u8;
    }
    record_event(
        &mut events,
        duration_minutes,
        "BASE",
        "RESULT",
        format!(
            "{} memenangkan game.",
            if winner_home { &home.name } else { &away.name }
        ),
    );
    Ok(GameResult {
        winner_id: if winner_home {
            home.id.clone()
        } else {
            away.id.clone()
        },
        duration_minutes,
        home: home_stats,
        away: away_stats,
        home_players: hp,
        away_players: ap,
        events,
        draft,
        seed,
    })
}
fn counter_philosophy(opponent: Philosophy) -> Philosophy {
    match opponent {
        Philosophy::EarlyAggression => Philosophy::Teamfight,
        Philosophy::LateScaling => Philosophy::EarlyAggression,
        Philosophy::PickOff => Philosophy::Teamfight,
        Philosophy::Teamfight => Philosophy::PickOff,
        Philosophy::SplitPush => Philosophy::Teamfight,
        Philosophy::ObjectiveControl => Philosophy::EarlyAggression,
    }
}

pub fn simulate_series(
    home: &TeamInput,
    away: &TeamInput,
    heroes: &[HeroCandidate],
    seed: u64,
    best_of: u8,
    speed: SpeedMode,
) -> Result<SeriesResult, EngineError> {
    if best_of == 0 || best_of > 9 || (best_of.is_multiple_of(2) && best_of != 2) {
        return Err(EngineError::InvalidRoster(
            "best_of must be BO1-BO9 odd, or BO2 for a league draw".into(),
        ));
    }
    let target = if best_of == 2 {
        u8::MAX
    } else {
        best_of / 2 + 1
    };
    let mut hw = 0u8;
    let mut aw = 0u8;
    let mut games: Vec<GameResult> = Vec::new();
    for game in 1..=best_of {
        let mut h = home.clone();
        let mut a = away.clone();
        if let Some(previous) = games.last() {
            // The losing side receives a bounded tactical response from its head coach.
            if previous.winner_id == away.id {
                let adaptation = h.coach.adaptation.min(100);
                h.coach.preparation =
                    (u16::from(h.coach.preparation) + u16::from(adaptation) / 6).min(100) as u8;
                if adaptation >= 65 {
                    h.philosophy = counter_philosophy(away.philosophy);
                }
            } else {
                h.coach.preparation = (u16::from(h.coach.preparation)
                    + u16::from(h.coach.adaptation) / 12)
                    .min(100) as u8;
            }
            if previous.winner_id == home.id {
                let adaptation = a.coach.adaptation.min(100);
                a.coach.preparation =
                    (u16::from(a.coach.preparation) + u16::from(adaptation) / 6).min(100) as u8;
                if adaptation >= 65 {
                    a.philosophy = counter_philosophy(home.philosophy);
                }
            } else {
                a.coach.preparation = (u16::from(a.coach.preparation)
                    + u16::from(a.coach.adaptation) / 12)
                    .min(100) as u8;
            }
        }
        let result = simulate_game(
            &h,
            &a,
            heroes,
            seed.wrapping_add(u64::from(game) * 7919),
            game,
        )?;
        if result.winner_id == home.id {
            hw += 1;
        } else {
            aw += 1;
        }
        games.push(result);
        if best_of != 2 && (hw == target || aw == target) {
            break;
        }
        // Speed is presentation-only. Every mode runs the same seeded simulation.
        let _presentation_only = speed;
    }
    let draw = best_of == 2 && hw == aw;
    Ok(SeriesResult {
        winner_id: if draw {
            "DRAW".into()
        } else if hw > aw {
            home.id.clone()
        } else {
            away.id.clone()
        },
        draw,
        home_wins: hw,
        away_wins: aw,
        games,
        engine_version: "stage6-engine-1".into(),
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    fn team(id: &str, base: u8, style: Philosophy) -> TeamInput {
        let roles = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
        let players = roles
            .iter()
            .enumerate()
            .map(|(i, r)| PlayerInput {
                id: format!("{id}-p{i}"),
                name: format!("Player {i}"),
                role: *r,
                mechanics: base,
                tactics: base,
                teamplay: base,
                mental: base,
                fatigue: 10,
                form: 60,
                hero_pool: vec![HeroSkill {
                    hero_id: format!("hero-{i}"),
                    proficiency: 80,
                }],
            })
            .collect();
        TeamInput {
            id: id.into(),
            name: id.into(),
            players,
            philosophy: style,
            chemistry: 70,
            coach: CoachInput {
                draft_knowledge: 70,
                meta_knowledge: 70,
                adaptation: 70,
                preparation: 70,
            },
        }
    }
    fn heroes() -> Vec<HeroCandidate> {
        let roles = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
        roles
            .iter()
            .flat_map(|r| {
                (0..4).map(move |i| HeroCandidate {
                    id: format!(
                        "{}-{i}",
                        match r {
                            Role::Jungle => "j",
                            Role::Mid => "m",
                            Role::Gold => "g",
                            Role::Roam => "r",
                            Role::Exp => "e",
                        }
                    ),
                    role: *r,
                    power: 60 + i * 5,
                    early: 55 + i * 5,
                    late: 55 + i * 5,
                    engage: 55 + i * 5,
                    pickoff: 55 + i * 5,
                    objective: 55 + i * 5,
                })
            })
            .collect()
    }
    #[test]
    fn coach_adaptation_counters_opponent_philosophy() {
        assert_eq!(
            counter_philosophy(Philosophy::Teamfight),
            Philosophy::PickOff
        );
        assert_eq!(
            counter_philosophy(Philosophy::LateScaling),
            Philosophy::EarlyAggression
        );
    }

    #[test]
    fn same_seed_replays_identically() {
        let a = simulate_game(
            &team("a", 70, Philosophy::Teamfight),
            &team("b", 68, Philosophy::ObjectiveControl),
            &heroes(),
            42,
            1,
        )
        .unwrap();
        let b = simulate_game(
            &team("a", 70, Philosophy::Teamfight),
            &team("b", 68, Philosophy::ObjectiveControl),
            &heroes(),
            42,
            1,
        )
        .unwrap();
        assert_eq!(a, b);
    }
    #[test]
    fn draft_has_ten_unique_picks_and_six_bans() {
        let d = run_ai_draft(
            &team("a", 70, Philosophy::Teamfight),
            &team("b", 70, Philosophy::Teamfight),
            &heroes(),
            4,
            1,
        )
        .unwrap();
        assert_eq!(d.home_picks.len(), 5);
        assert_eq!(d.away_picks.len(), 5);
        assert_eq!(d.actions.iter().filter(|x| x.action == "BAN").count(), 6);
        let unique = d
            .actions
            .iter()
            .filter(|x| x.action == "PICK")
            .map(|x| x.hero_id.clone())
            .collect::<HashSet<_>>();
        assert_eq!(unique.len(), 10);
    }
    #[test]
    fn draft_assigns_exactly_one_pick_to_each_role_for_both_teams() {
        let hero_catalog = heroes();
        let draft = run_ai_draft(
            &team("a", 70, Philosophy::Teamfight),
            &team("b", 70, Philosophy::Teamfight),
            &hero_catalog,
            44,
            1,
        )
        .unwrap();
        let expected = [Role::Jungle, Role::Mid, Role::Gold, Role::Roam, Role::Exp];
        for picks in [&draft.home_picks, &draft.away_picks] {
            assert_eq!(picks.len(), 5);
            for (pick, role) in picks.iter().zip(expected) {
                assert_eq!(
                    hero_catalog
                        .iter()
                        .find(|hero| hero.id == *pick)
                        .unwrap()
                        .role,
                    role
                );
            }
        }
    }

    #[test]
    fn result_statistics_are_consistent() {
        let r = simulate_game(
            &team("a", 75, Philosophy::EarlyAggression),
            &team("b", 55, Philosophy::LateScaling),
            &heroes(),
            7,
            1,
        )
        .unwrap();
        assert_eq!(r.home.kills, r.away.deaths);
        assert_eq!(r.away.kills, r.home.deaths);
        assert!(!r.events.is_empty());
        assert!(r.duration_minutes > 0);
        assert!(r.home_players.iter().all(|p| p.rating <= 100));
    }
    #[test]
    fn best_of_series_stops_at_target_and_replays() {
        let a = team("a", 70, Philosophy::Teamfight);
        let b = team("b", 65, Philosophy::PickOff);
        let r = simulate_series(&a, &b, &heroes(), 99, 3, SpeedMode::Instant).unwrap();
        assert!(r.games.len() <= 3);
        assert!(r.home_wins == 2 || r.away_wins == 2);
        let replay = simulate_series(&a, &b, &heroes(), 99, 3, SpeedMode::X1).unwrap();
        assert_eq!(r, replay);
    }
    #[test]
    fn invalid_rosters_and_unsupported_even_best_of_fail_closed() {
        let mut a = team("a", 60, Philosophy::Teamfight);
        a.players.pop();
        assert!(matches!(validate(&a), Err(EngineError::InvalidRoster(_))));
        assert!(simulate_series(
            &team("a", 60, Philosophy::Teamfight),
            &team("b", 60, Philosophy::Teamfight),
            &heroes(),
            1,
            4,
            SpeedMode::X1
        )
        .is_err());
    }

    #[test]
    fn best_of_two_runs_both_games_and_allows_a_draw() {
        let result = simulate_series(
            &team("a", 60, Philosophy::Teamfight),
            &team("b", 60, Philosophy::Teamfight),
            &heroes(),
            321,
            2,
            SpeedMode::Instant,
        )
        .unwrap();
        assert_eq!(result.games.len(), 2);
        assert_eq!(result.draw, result.home_wins == result.away_wins);
        assert!(result.draw || result.winner_id == "a" || result.winner_id == "b");
    }
    #[test]
    fn speed_modes_do_not_change_simulation() {
        let a = team("a", 60, Philosophy::Teamfight);
        let b = team("b", 60, Philosophy::Teamfight);
        let x = simulate_series(&a, &b, &heroes(), 100, 3, SpeedMode::X1).unwrap();
        let y = simulate_series(&a, &b, &heroes(), 100, 3, SpeedMode::X10).unwrap();
        assert_eq!(x, y);
    }
}
