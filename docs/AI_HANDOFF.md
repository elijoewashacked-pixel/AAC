# APEX AC — AI Handoff (0.5.9-alpha)

## Fixed targets

- Minecraft Java 1.21.11 / Paper 1.21.11
- Java 21 / Maven
- PacketEvents 2.15.1 compile dependency configured for shading/relocation; Maven build passed in GitHub Actions run #27 (commit `a4d53a1`); live Paper validation remains
- Preserve package namespace `com.apexac`

## Current concrete check inventory

Seventeen concrete checks are registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `fastattack`, `packet-sanity`, `timer`, `speed`, `fly`, `nofall`, `noslow`, `waterwalk`, `phase`, `airjump`, `spider`, and `inventorymove`. Every check is disabled by default. Several checks are review heuristics rather than strong independent detectors. Remaining YAML keys are configuration/planning entries, not implementations.

Each check declares the event types it consumes. The manager dispatches only supported event types. Check failures are isolated, latched as FAULTED, and not silently re-enabled by config reload; staff must explicitly toggle a faulted check off/on after addressing the cause.

## 0.5.8-alpha flag reviewer

- `/apexac ai review <player>` runs `FlagReviewEngine` against the player's recent in-memory signals.
- It returns LIKELY GENUINE FLAG, LIKELY FALSE POSITIVE, or INCONCLUSIVE with reasons and a 0–100 evidence-support score.
- Signals are enriched with a ping estimate and rolling TPS at the main-thread acceptance point. Ping is context only; never use it as reach allowance or movement compensation.
- The reviewer deduplicates same-check/same-tick observations and reviews a bounded two-minute window.
- This is a deterministic local rule engine, not a trained ML model or cloud LLM. The score is not the probability of cheating, and the reviewer never punishes.

## 0.5.9-alpha automatic pre-broadcast review

- Every accepted `CheckSignal` is recorded before review and alert routing.
- Only a `LIKELY_GENUINE` result can be delivered to staff or Discord. Inconclusive and likely-false-positive signals remain in evidence and are explained by rate-limited console `AUTO_REVIEW` entries.
- Full review calculations are limited to one per 400 ms per player; a coalesced delayed review captures short bursts. The reviewer uses at most 96 observations per evaluation and an LRU state cap of 1,024 players.
- The local reviewer is deterministic rules, not a trained ML model. Synthetic labelled regression fixtures test expected cases; there is no real-server labelled corpus, so empirical false-positive/false-negative rates are unknown.
- The pre-broadcast gate never issues punishments.

## Important limitations

- There is no complete Paper 1.21.11 movement physics simulator, so general movement setbacks/collision corrections are not implemented.
- AimAssist/Aimbot and TriggerBot client-side intent cannot be conclusively identified from server telemetry alone. Other advanced checks remain deferred; see `docs/DEFERRED_CHECKS.md`.
- No zero-false-positive claim. All checks and punishments require controlled legitimate-player testing.
- The likely-genuine result means the observed anomaly pattern is better corroborated; it does not prove player intent or guilt.

## Required validation

1. Run `mvn --batch-mode -U clean verify` on JDK 21 with Maven repositories reachable.
2. Resolve compile and JUnit failures against the actual Paper 1.21.11 and PacketEvents 2.15.1 artifacts.
3. On an isolated Paper server, test check toggles, packet reception, alert routing, GUI permissions, reload, restart and shutdown.
4. Exercise the AI reviewer with labelled legitimate and controlled test sessions; verify likely-genuine, likely-false-positive and inconclusive outcomes.
5. Keep punishment commands disabled until a representative false-positive study and live test pass.
