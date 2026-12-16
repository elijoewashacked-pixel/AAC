# APEX AC Movement Prediction and Setback Roadmap

Status: implementation plan for `feature/conservative-movement-setbacks`
Target: Paper 1.21.11, Java 21
Reference architecture: GrimAC (used for design study only; no GrimAC source copied)

## Current verified state

APEX AC currently records bounded movement snapshots, teleport markers, velocity/knockback impulses, packet observations, and movement-check evidence. Its movement checks are conservative event-history heuristics. The current snapshot is not a complete client simulation frame: it does not contain an ordered client input stream, a compensated block-state view, or enough per-tick state to reproduce vanilla movement.

The current `mitigation.yml` intentionally leaves movement setbacks disabled. Do not enable them by changing a config default or by treating a heuristic check's violation level as proof.

## Design principles

1. **Prediction before enforcement.** A setback may only be requested by a movement predictor that has evaluated a complete, ordered movement frame and returned a high-confidence, explainable mismatch.
2. **Server-thread ownership.** Bukkit world, block, entity, collision-shape, and teleport APIs are accessed only on the primary thread. Packet callbacks may copy primitive packet data into bounded queues; they must not query Bukkit state.
3. **Per-player deterministic state.** Each player owns an isolated simulation state. Inputs, impulses, teleports, game-mode changes, world changes, vehicle transitions, and inventory/status changes are ordered and replayable.
4. **Uncertainty is explicit.** Unknown collision data, unloaded chunks, packet gaps, teleports, velocity changes, high latency, server lag, version ambiguity, and unsupported mechanics widen the allowed prediction envelope or suspend enforcement. They must never be interpreted as cheating.
5. **No guessed constants.** Movement constants, collision rules, friction, acceleration, fluid behavior, effects, and version-specific mechanics must be sourced and verified against the exact target Minecraft version. A value copied from another version is not acceptable without proof.
6. **Fail open.** Missing or inconsistent simulation state means observe/review only. It must not cause a setback, cancellation, or punishment.
7. **No placeholder checks.** A check is registered only when its data requirements and detection logic are implemented. A config key alone is not an implemented check.

## Architecture to implement

### 1. Ordered input and world-state capture

Create a packet-to-main-thread movement frame pipeline. Packet callbacks should record only immutable primitive values and monotonic sequence numbers in bounded per-player buffers. The primary-thread drain resolves those observations against server state and builds immutable frames.

A frame must identify at least:
- player UUID, server tick, packet sequence range, client protocol/version, and world UUID;
- previous and current position/rotation, observed velocity, and movement input where available;
- sprint/sneak/use-item/jump state and relevant movement attributes/effects;
- vehicle, gliding, swimming, climbing, fluid, and game-mode state;
- recent server velocity/knockback, explosion, teleport, respawn, and world-transition events;
- a world snapshot/version token and completeness/uncertainty flags.

Never use the client-reported on-ground bit as authoritative collision truth.

### 2. Compensated collision world

Build a per-player, bounded world replica that tracks block changes in packet order and can answer collision queries for the movement tick being simulated. It must distinguish known air, known solid/collision shape, fluid, unknown, and unloaded data.

Collision queries must use the exact version's collision shapes rather than `Material.isSolid()` or full-cube assumptions. Handle partial blocks, moving blocks, doors, trapdoors, fences, slabs, stairs, scaffolding, powder snow, fluids, and other special collision cases explicitly. If a required block is unknown, the prediction becomes uncertain and cannot enforce.

### 3. Versioned movement prediction

Implement a version-specific predictor with separate, reviewable stages:
- input application and movement acceleration;
- ground/air friction and gravity;
- collision resolution and stepping;
- fluid and climbable movement;
- status effects, attributes, sprint/sneak/use-item modifiers;
- elytra, riptide, vehicles, and other special movement modes.

Keep the base simulator deterministic and independent from Bukkit event handlers. Add a version adapter so later Minecraft versions do not silently reuse 1.21.11 rules.

### 4. Prediction envelope and mismatch scoring

Simulate all plausible states permitted by known uncertainty, not just one idealized trajectory. Compare the server-observed position against the resulting envelope. Record the residual, uncertainty causes, candidate states, and frame completeness in evidence.

A mismatch is enforcement-eligible only when:
- all required inputs and collision data are present;
- no teleport, impulse, vehicle, world, or status transition invalidates the frame;
- server TPS and timing are within configured bounds;
- multiple consecutive frames exceed a calibrated tolerance;
- the mismatch cannot be explained by any plausible state in the envelope.

The existing heuristic checks remain review-only and must not mint enforcement eligibility.

### 5. Safe setback execution

Only the predictor may issue a typed, short-lived, single-use verified setback decision. The executor must:
- validate the decision's player, world, frame sequence, expiry, and confidence;
- select a recent server-accepted safe position in the same world;
- reject destinations in unloaded chunks, hazardous/occupied collision space, or across world transitions;
- preserve yaw/pitch where appropriate and clear/restore velocity only according to the verified correction policy;
- mark the resulting teleport as an APEX setback so it is not counted as an unexplained external teleport;
- rate-limit corrections and suspend them after repeated correction failures;
- log the decision and full reason to bounded evidence.

The executor must default to disabled. A configuration toggle alone must not bypass the verified-decision gate.

## GrimAC architectural lessons

The GrimAC repository demonstrates why high-quality movement anti-cheat is a simulation problem rather than a collection of speed thresholds. Relevant architectural ideas to study independently include a movement-check runner, prediction engine variants, uncertainty handling, movement tick stages, collision-shape resolution, and latency-compensated world state.

APEX AC must implement its own code and preserve provenance. Do not copy GrimAC implementation files or snippets. Before any future code reuse, review the exact upstream license and obtain an explicit project-level licensing decision.

## Implementation order and exit criteria

| Stage | Deliverable | Exit criteria |
|---|---|---|
| M1 | Ordered packet/input frame model | Sequence gaps detected; bounded buffers; no Bukkit access from packet callbacks |
| M2 | 1.21.11 compensated collision world | Collision answers distinguish known/unknown; partial shapes covered; unloaded chunks fail open |
| M3 | Deterministic normal movement predictor | Ground/air acceleration, friction, gravity, collision, and step behavior match controlled vanilla traces |
| M4 | Special movement models | Fluids, effects, item-use slowdown, climbing, gliding, riptide, and vehicles individually validated |
| M5 | Prediction envelope and evidence | Reproducible frame replay; uncertainty reasons; calibrated false-positive bounds |
| M6 | Setback anchor and executor | Safe same-world destination; typed verified decision; explicit setback marker; rate limits |
| M7 | Controlled rollout | Observe-only first; staff review; opt-in setbacks; rollback switch; no default punishment |

## Progress on this branch

- Added explicit per-player packet-ring overflow accounting. When the main-thread consumer falls behind the bounded ring, overwritten sequence numbers are counted rather than silently treated as a complete input stream.
- Exposed latest, processed, and dropped packet sequence telemetry through `PacketObservationService` so the future frame builder can detect incomplete history and fail open.
- Added `MovementFrame`, an immutable observation-frame contract with explicit uncertainty reasons, movement deltas, packet sequence bounds, and a hard-false enforcement eligibility gate. It deliberately marks frames incomplete while full client inputs and packet-ordered collision-world data are absent.
- Added decoding for the 1.21.2+ `PLAYER_INPUT` packet (forward/back/left/right/jump/sneak/sprint) and a persistent per-player latest-input state. The input state is retained between change-only packets and exposed by `PacketObservationService`.
- Extended `MovementFrame` to carry the decoded input state and only mark client input unavailable until the first input packet is observed.
- M1 remains incomplete: frames are not yet assembled by a lifecycle-owned builder, client protocol identity and full packet-to-tick ordering are not wired, and no replay harness exists. M2-M6 remain unimplemented.

## Current enforcement status

Movement setbacks are **not implemented** until M1-M6 are complete and validated against a real Paper 1.21.11 server and controlled vanilla movement traces. Do not describe the current checks as a physics simulator, and do not advertise the planned stages as completed features.
