# APEX AC 0.5.9 — Automatic pre-broadcast review

## Signal path

1. A check emits a `CheckSignal`.
2. `ViolationPipeline` captures coarse ping/TPS context and records the signal in the bounded violation/evidence stores.
3. `AutomaticFlagReviewer` evaluates the player's recent evidence using `FlagReviewEngine`.
4. `AlertService` may write a console `AUTO_REVIEW` line for every rate-limited observation. Staff and Discord delivery are allowed only when the automatic review verdict is `LIKELY_GENUINE`.
5. A successfully delivered staff message marks that evidence episode as notified. Later signals do not repeatedly broadcast the same episode.

## CPU and memory controls

- The full review runs at most once every 400 ms per player (2.5 calculations/second/player), with a hard global ceiling of 100 full reviews per second across the server.
- When several signals arrive inside that interval, one coalesced review is scheduled 10 server ticks later so the last signal in a short burst is still evaluated even if no more flags arrive.
- Recent-history snapshots are lazy: they are not copied when the per-player review interval has not elapsed.
- The engine reviews at most 96 unique observations in a rolling two-minute window.
- Automatic reviewer state is an access-ordered LRU map capped at 1,024 players.
- Player quit removes that player's reviewer state.
- Retry attempts are spaced at least five seconds apart when no eligible staff recipient received an approved alert.
- The review is local Java logic. It makes no HTTP calls, performs no model inference, and uploads no player data.

## Broadcast policy

- `LIKELY_GENUINE`: eligible for one staff/Discord alert for the current evidence episode. The message says “reviewed flag” and includes evidence support, not a guilt verdict.
- `LIKELY_FALSE_POSITIVE`: withheld from staff/Discord, retained in evidence, and visible as `AUTO_REVIEW status=HELD` in the console.
- `INCONCLUSIVE`: withheld from staff/Discord, retained in evidence, and visible as `AUTO_REVIEW status=HELD` in the console.
- Console diagnostics remain subject to the configured per-player console rate limit.
- `/apexac alerts test` is only a delivery test and intentionally bypasses detection review.

## Calibration / training honesty

`FlagReviewEngine` is not a trained machine-learning model. The 0.5.9 tests are deterministic synthetic calibration fixtures with expected labels (corroborated, lag-confounded, isolated/inconclusive). This verifies that the implemented rules respond to known test patterns; it does **not** estimate real-world accuracy.

To train or statistically calibrate a future model, APEX needs a consented and labelled dataset from representative sessions: legitimate players across ping/TPS/terrain/effects/versions, and controlled test clients for each specific behavior. Data must be separated into training and held-out evaluation sets. Thresholds must not be tuned and evaluated on the same sessions. Until that exists, this rule-based reviewer should be treated as a conservative staff-alert gate, never an automatic punishment authority.

## Operator diagnostics

`/apexac checks` shows automatic review counters:
- `reviews`: full recalculations performed.
- `held`: results that did not meet the likely-genuine criteria.
- `genuine-candidates`: full reviews that met the likely-genuine criteria.
- `tracked`: currently cached player review states.
- `global-limited`: review requests deferred because the 100/second global ceiling was reached.

A high `held` count is expected when signals are isolated; it does not mean no evidence was captured. Check the console `AUTO_REVIEW` reason and use `/apexac ai review <player>` for an on-demand explanation.

## Pre-release calibration set

The offline regression fixtures act as a small labelled sanity corpus, not model training. Their expected outcomes are:

| Fixture pattern | Expected outcome |
|---|---|
| One isolated Reach observation | `INCONCLUSIVE`; no staff/Discord send |
| Multiple checks across combat and movement, repeated with stable captured context | `LIKELY_GENUINE`; one episode notification |
| A small number of weak observations during high ping and low TPS | `LIKELY_FALSE_POSITIVE`; held |
| Several checks, but only one behavior category | `INCONCLUSIVE`; independent corroboration missing |
| Repeated high-confidence malformed-protocol observations on separate ticks with stable context | `LIKELY_GENUINE` |
| Duplicate same-check observations on the same tick | Deduplicated before scoring |
| Stale observations outside the rolling two-minute window | Excluded |
| Missing runtime context | Cannot qualify for `LIKELY_GENUINE` |
| Review history provider throws an exception | Fails closed as `INCONCLUSIVE` |
| New signal episode after a quiet window | Starts a fresh notification state |

These fixtures validate deterministic behavior against hand-labelled synthetic examples. They do not measure real-world accuracy and must not be described as a trained model. Keep the gate conservative until a labelled Paper 1.21.11 dataset is collected from legitimate gameplay and controlled test clients, with separate calibration and held-out evaluation sessions.
