# AI Simulation Specification

## 1. AI domains

Separate AI agents/services:
- organization strategy,
- roster planning,
- transfer negotiation,
- scouting,
- coaching/draft,
- training,
- finance,
- owner/board,
- national team selection.

## 2. Decision loop

Each AI decision:
1. observe relevant state;
2. generate legal candidate actions;
3. score candidates against objectives/personality/budget;
4. account for uncertainty and risk;
5. choose action;
6. apply action transactionally;
7. record rationale/event.

## 3. Organization personalities

Examples:
- aggressive transfer buyer,
- youth-first,
- superstar buyer,
- financially conservative,
- academy builder,
- coach-churn organization.

Traits influence priorities, not guaranteed actions.

## 4. AI fairness

AI must obey the same roster, contract, registration, and competition rules as the player. No hidden access to future player potential beyond scouting uncertainty. Difficulty modifies decision quality and tolerance, not rule compliance.

## 5. Match and calendar simulation

All matches simulated, including AI vs AI. Scheduler processes events chronologically. Parallelize only independent operations and preserve deterministic event ordering.

## 6. Scouting uncertainty

Scouts produce estimates and confidence ranges. Accuracy depends on scout attributes, observation duration, region knowledge, and player visibility. Exact attributes are not automatically known.

## 7. Delegation

Delegated AI staff act within scope, budget, and risk settings. Every action is logged and reviewable. High-impact actions can require confirmation based on GM configuration.

## 8. Reproducibility

Use per-career seeded RNG streams or deterministic event seed derivation. Save seeds and engine version. Unit tests verify same inputs yield same decisions/results.
