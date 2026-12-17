# APEX AC 1.0.0-beta — Automatic pre-broadcast review

## Signal path

1. A check emits a `CheckSignal`.
2. `ViolationPipeline` captures coarse ping/TPS context and records the signal in the bounded violation/evidence stores.
3. `AutomaticFlagReviewer` evaluates the player's recent evidence using `FlagReviewEngine`.
4. `AlertService` may write a console `AUTO_REVIEW` line for every rate-limited observation. Staff can receive rate-limited notices for `LIKELY_GENUINE` or `INCONCLUSIVE`; an inconclusive notice is labelled NEEDS REVIEW. Later signal-driven notices can recur after the reviewer retry interval. Discord delivery remains limited to `LIKELY_GENUINE`.
5. There is no permanent per-episode broadcast latch. The reviewer spaces subsequent signal-driven staff attempts by at least five seconds; the separate per-player alert limiter also applies. A Bukkit send call succeeding means the server sent the message to the Player recipient API; Bukkit does not expose a client acknowledgement.

## CPU and memory controls

- The full review runs at most once every 400 ms per player (2.5 calculations/second/player), with a hard global ceiling of 100 full reviews per second across the server.
- When several signals arrive inside that interval, one coalesced review is scheduled 10 server ticks later so the last signal in a short burst is still evaluated even if no more flags arrive.
- Recent-history snapshots are lazy: they are not copied when the per-player review interval has not elapsed.
- The engine reviews at most 96 unique observations in a rolling two-minute window.
- Automatic reviewer state is an access-ordered LRU map capped at 1,024 players.
- Player quit removes that player's reviewer state.
- Subsequent signal-driven staff attempts are spaced at least five seconds apart regardless of the previous send result; this allows later flags to produce another notice without a rapid spam loop. The AlertService also applies a per-player cooldown/maximum (default 750 ms and 6/minute) plus a shared staff maximum (default 250 ms and 60/minute). These staff limits are independent of console and Discord limits.
- The review is local Java logic. It makes no HTTP calls, performs no model inference, and uploads no player data.

## Broadcast policy

- `LIKELY_GENUINE`: eligible for a rate-limited staff notice and a Discord alert. Later signals can trigger another staff notice after cooldown. The staff message is labelled CORROBORATED REVIEW and is not a guilt verdict.
- `LIKELY_FALSE_POSITIVE`: withheld from staff/Discord, retained in evidence, and visible as `AUTO_REVIEW status=HELD` in the console.
- `INCONCLUSIVE`: eligible for rate-limited staff-only NEEDS REVIEW notices; later signals can trigger another notice after cooldown. It is withheld from Discord and retained in evidence.
- Console diagnostics remain subject to the configured per-player console rate limit.
- `/apexac alerts test` is only a delivery test and intentionally bypasses detection review.

## Calibration / training honesty

`FlagReviewEngine` is not a trained machine-learning model. The 1.0.0-beta tests are deterministic synthetic calibration fixtures with expected labels (corroborated, lag-confounded, isolated/inconclusive). This verifies that the implemented rules respond to known test patterns; it does **not** estimate real-world accuracy.

To train or statistically calibrate a future model, APEX needs a consented and labelled dataset from representative sessions: legitimate players across ping/TPS/terrain/effects/versions, and controlled test clients for each specific behavior. Data must be separated into training and held-out evaluation sets. Thresholds must not be tuned and evaluated on the same sessions. Until that exists, this rule-based reviewer should be treated as a conservative staff-alert gate, never an automatic punishment authority.

## Operator diagnostics

`/apexac checks` shows automatic review counters:
- `reviews`: full recalculations performed.
- `held`: results that did not meet the likely-genuine criteria.
- `genuine-candidates`: full reviews that met the likely-genuine criteria.
- `tracked`: currently cached player review states.
- `global-limited`: review requests deferred because the 100/second global ceiling was reached.

A high `held` count is expected when signals are isolated; it does not mean no evidence was captured. Staff can receive a NEEDS REVIEW notice for an inconclusive episode, but must inspect the evidence. Check the console `AUTO_REVIEW` reason and use `/apexac ai review <player>` for an on-demand explanation.

## Pre-release calibration set

The offline regression fixtures act as a small labelled sanity corpus, not model training. Their expected outcomes are:

| Fixture pattern | Expected outcome |
|---|---|
| One isolated Reach observation | `INCONCLUSIVE`; staff NEEDS REVIEW notice is rate-limited, no Discord send |
| Multiple checks across combat and movement, repeated with stable captured context | `LIKELY_GENUINE`; one episode notification |
| A small number of weak observations during high ping and low TPS | `LIKELY_FALSE_POSITIVE`; held |
| Several checks, but only one behavior category | `INCONCLUSIVE`; rate-limited staff NEEDS REVIEW notice; independent corroboration missing |
| Repeated high-confidence malformed-protocol observations on separate ticks with stable context | `LIKELY_GENUINE` |
| Duplicate same-check observations on the same tick | Deduplicated before scoring |
| Stale observations outside the rolling two-minute window | Excluded |
| Missing runtime context | Cannot qualify for `LIKELY_GENUINE` |
| Review history provider throws an exception | Fails closed as `INCONCLUSIVE` |
| New signal episode after a quiet window | Starts a fresh notification state |

These fixtures validate deterministic behavior against hand-labelled synthetic examples. They do not measure real-world accuracy and must not be described as a trained model. Keep the gate conservative until a labelled Paper 1.21.11 dataset is collected from legitimate gameplay and controlled test clients, with separate calibration and held-out evaluation sessions.
