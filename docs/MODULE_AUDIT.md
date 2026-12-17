# APEX AC — 49-module dependency and implementation audit

Audit baseline: `work/apex-ac-complete-review`  
Target: Paper 1.21.11 / Java 21  
Scope: source inspection at the branch head after the alert and capability corrections in this development pass.

## Important count correction

The 49 GUI/configuration IDs are **not 49 complete independent detectors**.

The current `CheckBootstrap` registers:
- **26 direct check registrations** backed by dedicated check classes or parameterized concrete checks. These are classified **Partial** until their full behavior, exemptions, evidence, and Paper integration are validated.
- **22 active telemetry models** backed by `DeferredTelemetryCheck`. These are explicitly **Review-only** correlations, not independent enforcement detectors.
- **1 intentionally inactive module: PingSpoof**. It has no active event input and is kept disabled because current server-observable timing does not distinguish deliberate manipulation from ordinary network instability.

Thus, all 49 catalogue IDs are accounted for, but only 48 currently declare an observable event input, and none are certified Complete. A registered ID, GUI entry, or passing build is not proof of a complete detector.

## Shared architecture and constraints

- **Registration/configuration:** `CheckBootstrap`, `CheckManager`, `CheckRegistry`; category masters in `checks.yml`, individual switches in `combat.yml`, `movement.yml`, and `vehicles.yml`. All default OFF.
- **Event inputs:** `CombatTrackerListener`, `MovementTrackerListener`, `PacketLifecycleListener`, `PacketEventsBridge`, `PacketObservationService`, `CombatTrackingService`, and `MovementTrackingService`.
- **Evidence route:** check emits `CheckSignal` → `ViolationPipeline` → `ViolationEngine` and `EvidenceService` → `AutomaticFlagReviewer` → `AlertService`. Review-only models never directly cancel actions or apply setbacks.
- **Packet dependencies:** packet-dependent models require the bundled PacketEvents bridge to initialize successfully and the packet master switch to be enabled.
- **Mitigation:** the narrow extreme-Reach listener is a separate opt-in hard-limit guard. It is not the enforcement implementation for the 49 check flags. General movement setbacks, historical combat rewind, and complete Hitbox mitigation are not implemented.
- **Exemptions:** several concrete checks have local environment, teleport, impulse, vehicle, or game-mode guards. There is no single complete exemption matrix covering all 49 IDs; this remains an audit/test gap.
- **State:** per-player check/model state is bounded and normally cleared on quit/teleport/reload through the relevant manager/listener paths. Each model's actual cleanup and event routing still needs integration coverage.
- **Tests:** deterministic rule/window tests exist for selected components. There is not yet a dedicated end-to-end behavior test for every module, nor live Paper 1.21.11 false-positive validation for the complete catalogue.

## Combat modules

| Module | Detection concept and required inputs | Existing implementation / dependencies | Evidence, exemptions and mitigation | Config / tests | Status |
|---|---|---|---|---|---|
| Reach | Accepted direct-hit target distance; attacker eye position and target bounds | `ReachCheck`, `CombatTrackerListener`, current server target bounds and interaction-range attribute | Records a reach observation; no historical target rewind or latency compensation. Special combat, timing and target-state exclusions need broader validation. No flag-based cancellation. | `combat.yml:checks.reach`; no full Paper combat integration test | **Partial** |
| AutoClicker | Attack-attempt packet cadence over a bounded interval | `AutoClickerCheck`, PacketEvents samples and packet ring | Timing correlation only; jitter, packet batching and client scheduling are alternatives. No action cancellation. | `combat.yml:checks.autoclicker`; packet/window unit coverage is partial | **Partial** |
| KillAura | Rapid target switching correlated with accepted hits | `DeferredTelemetryCheck`; packet target IDs plus confirmed-hit events | Multi-opponent fights can look similar. Review-only; cannot identify client-side aura logic. | `combat.yml:checks.killaura`; telemetry-rule tests, no full PvP test | **Review-only** |
| MultiAura | Several distinct accepted direct-hit targets in a short server-tick window | `MultiAuraCheck`, `CombatTrackerListener` | Correlation only; area-hit and unusual combat mechanics require exclusions. No mitigation. | `combat.yml:checks.multiaura`; `MultiTargetBurstWindowTest` | **Partial** |
| AimAssist | Repeated low view-to-target angular error on accepted hits | `DeferredTelemetryCheck`; confirmed-hit events and latest rotation | Skilled manual aim and target motion are valid alternatives. Review-only; server cannot inspect aiming algorithms. | `combat.yml:checks.aimassist`; `TelemetryModelRulesTest` | **Review-only** |
| Aimbot | Repeated very small view-to-target angular error | `DeferredTelemetryCheck`; confirmed-hit events and sampled view direction | Accuracy is not proof of automation. Review-only; no client-intent claim. | `combat.yml:checks.aimbot`; `TelemetryModelRulesTest` | **Review-only** |
| TriggerBot | Repeated attack packet shortly after a rotation update | `DeferredTelemetryCheck`; packet timestamps and rotation samples | Skilled manual reactions and packet order can produce this. Review-only. | `combat.yml:checks.triggerbot`; timing predicate coverage only | **Review-only** |
| Hitbox | Accepted hit while latest sampled view ray misses current target bounds | `DeferredTelemetryCheck`; attacker eye direction and target bounding box | Rotation/event ordering can make the view stale. Not historical hitbox reconstruction and no attack cancellation. | `combat.yml:checks.hitbox`; ray predicate not yet covered by a complete integration test | **Review-only** |
| Criticals | Attack-time client ground claim disagrees with server support and vertical motion | `DeferredTelemetryCheck`; packet ground bit, block support, velocity and fall distance | Half-blocks and timing can resemble this. It does not observe a client critical flag. Review-only. | `combat.yml:checks.criticals`; telemetry-rule coverage partial | **Review-only** |
| NoSwing | Accepted hits correlated with server-observed swing animation in a bounded ordering window | `NoSwingCheck`, swing and confirmed-hit events | Ordering, animation suppression and server event timing need live validation. No mitigation. | `combat.yml:checks.noswing`; event-routing/correlation tests | **Partial** |
| AutoBlock | Accepted hits while server reports active blocking | `DeferredTelemetryCheck`; confirmed-hit events and blocking state | Legitimate shield and weapon timing can match. Review-only. | `combat.yml:checks.autoblock`; no dedicated live test | **Review-only** |
| Velocity | Server-observed velocity impulse followed by limited movement response | `ImpulseResponseCheck`, impulse history and movement tracker | Narrow response heuristic; collision, counter-input, plugins and other impulses can explain low displacement. No setback/punishment. | `combat.yml:checks.velocity`; `ImpulseResponseRulesTest` | **Partial** |
| AntiKnockback | Combat knockback event followed by limited movement response | `ImpulseResponseCheck`, knockback source classification and movement history | Not a complete knockback simulator; plugin velocity and environmental collisions remain limitations. Review evidence only. | `combat.yml:checks.antiknockback`; `ImpulseResponseRulesTest` | **Partial** |
| Backtrack | Attack events following packet gaps and extended hit distance | `DeferredTelemetryCheck`; packet timing and confirmed-hit distance | Cannot reconstruct historical target position or client target history. Network delay is a strong alternative. Review-only. | `combat.yml:checks.backtrack`; telemetry tests partial | **Review-only** |
| FakeLag | Repeated large packet-arrival gaps | `DeferredTelemetryCheck`; packet receive timestamps | Network congestion, device stalls, Wi-Fi and server scheduling are common alternatives. Review-only. | `combat.yml:checks.fakelag`; packet-gap predicate tests | **Review-only** |
| PingSpoof | Would require defensible RTT/acknowledgement timing and a player-specific baseline | Registered `DeferredTelemetryCheck` catalogue entry; intentionally has no active event handlers | Current packet-arrival gaps plus Paper ping are insufficient to identify manipulation. It must not setback, kick, ban or punish. GUI/command now identify it as inactive and prevent enabling. | `combat.yml:checks.pingspoof`; capability regression test | **Disabled** |
| FastAttack | Accepted hits while server attack-cooldown power is low | `FastAttackCheck`, attack cooldown and bounded hit window | Vanilla weak hits and custom weapon attributes can explain observations. Review-only; no action cancellation. | `combat.yml:checks.fastattack`; `FastAttackWindow` logic needs expanded labelled fixtures | **Partial** |
| NoCooldown | Repeated adjacent-tick hits while attack cooldown remains low | `DeferredTelemetryCheck`; confirmed-hit events, server cooldown and tick | Vanilla weak hits, weapon attributes and server mechanics can resemble it. Review-only. | `combat.yml:checks.nocooldown`; no complete per-module test | **Review-only** |
| WallHit | Direct-hit/view-ray correlation with block occlusion | `WallHitCheck`, confirmed-hit event and server block ray trace | Partial blocks and event ordering need review. It does not cancel attacks. | `combat.yml:checks.wallhit`; event routing tests | **Partial** |
| InvalidInteract | Attack packet distance beyond configured interaction range plus margin | `InvalidInteractCheck`, PacketEvents and combat tracking | Stale entity state and latency can resemble it; server range is only a current-state observation. Review-only. | `combat.yml:checks.invalidinteract`; packet/range rule tests | **Partial** |
| ProjectileAim | Projectile launch, impact and entity-hit ratio | `DeferredTelemetryCheck`; projectile combat actions | Accuracy alone is not proof of automated aim; sample size and combat context matter. Review-only. | `combat.yml:checks.projectileaim`; no dedicated integration test | **Review-only** |
| AutoTotem | Fast hand swap following a totem pop | `DeferredTelemetryCheck`; totem-pop and hand-swap actions | Manual recovery can be equally fast; not all inventory packet flows are visible. Review-only. | `combat.yml:checks.autototem`; no dedicated integration test | **Review-only** |
| AutoPotion | Rapid potion hotbar selection followed by item use | `DeferredTelemetryCheck`; hotbar-change and item-use actions | Fast manual item use is indistinguishable from automation with these events alone. Review-only. | `combat.yml:checks.autopotion`; no dedicated integration test | **Review-only** |

## Movement and packet modules

| Module | Detection concept and required inputs | Existing implementation / dependencies | Evidence, exemptions and mitigation | Config / tests | Status |
|---|---|---|---|---|---|
| PacketSanity | Non-finite or clearly out-of-domain movement packet values | `PacketSanityCheck`, PacketEvents bridge and packet samples | Narrow protocol-integrity observation; only objectively malformed values are eligible for the separate packet guard. | `movement.yml:checks.packet-sanity`; packet validator tests | **Partial** |
| Fly | Sustained airborne rise/hover pattern | `FlyCheck`, movement snapshots and environment/impulse context | Not a complete gravity/collision simulator. Effects, velocity, knockback, fluids, vehicles, flight modes and plugins require broader handling. No setback. | `movement.yml:checks.fly`; movement rule tests are partial | **Partial** |
| Speed | Sustained horizontal displacement outlier | `SpeedCheck`, movement snapshots, potion/effect and environment state | Preliminary heuristic; no complete acceleration/friction/collision prediction. No setback. | `movement.yml:checks.speed`; `SpeedCheckWindowTest` | **Partial** |
| Timer | Sustained movement packet arrival-rate outlier | `TimerCheck`, PacketEvents receive timestamps and bounded rate window | Packet arrival is not client input time; tick delay, batching and congestion can resemble it. Review-only. | `movement.yml:checks.timer`; packet-rate window tests | **Partial** |
| Jesus | Repeated horizontal travel over water with bounded vertical bobbing | `JesusCheck`, movement snapshots and water-surface/environment checks | Waterlogged blocks, waves/knockback, vehicles and plugins need live coverage. Review-only. | `movement.yml:checks.jesus`; `JesusRulesTest` | **Partial** |
| Spider | Repeated upward movement while adjacent to a solid wall | `SpiderCheck`, movement snapshots and bounded loaded-block queries | Climbing state, ladders/vines/scaffolding and plugin movement need validation; avoids loading chunks. No setback. | `movement.yml:checks.spider`; predicate coverage partial | **Partial** |
| Step | Single unusually large supported rise with short horizontal movement | `MovementBurstCheck` STEP mode and movement snapshots | Slabs, stairs, collision shapes, attributes and plugins can cause valid rises. Review-only. | `movement.yml:checks.step`; `MovementBurstRulesTest` | **Partial** |
| HighJump | Large rise within a bounded airborne window | `MovementBurstCheck` HIGH_JUMP mode and movement snapshots | Effects, jump attributes, knockback and custom movement need more validation. Review-only. | `movement.yml:checks.highjump`; `MovementBurstRulesTest` | **Partial** |
| LongJump | Extended airborne path and net displacement window | `MovementBurstCheck` LONG_JUMP mode and movement snapshots | Slopes, velocity, effects, knockback and plugins are not fully simulated. Review-only. | `movement.yml:checks.longjump`; `MovementBurstRulesTest` | **Partial** |
| BunnyHop | Repeated high-momentum jump takeoffs | `DeferredTelemetryCheck`; movement snapshots and support material | Normal bunny-hopping is legitimate and can produce the same pattern. Review-only. | `movement.yml:checks.bunnyhop`; telemetry predicate coverage | **Review-only** |
| Strafe | Sustained lateral motion correlated with latest input telemetry | `DeferredTelemetryCheck`; movement snapshots plus PacketEvents player-input observations | Stale/missing input, knockback and movement plugins are alternatives. Review-only; requires packet module. | `movement.yml:checks.strafe`; input and telemetry tests partial | **Review-only** |
| NoFall | Fall-distance behavior during descending movement | `NoFallCheck`, movement snapshots and server fall-distance state | Landing disarms an episode; event ordering and special movement need live validation. No damage or setback manipulation. | `movement.yml:checks.nofall`; fall-state tests | **Partial** |
| Phase | Repeated accepted destination overlap with block collision | `PhaseCheck`, movement snapshots and block collision queries | Entity overlap, teleports, impulses, special blocks and unknown chunk state require review. No correction. | `movement.yml:checks.phase`; movement-rule tests partial | **Partial** |
| NoClip | Repeated movement segment crossing a full occluding block | `NoclipCheck`, movement snapshots and loaded-world ray tracing | Narrow ray path check, not a full collision-shape simulator; unknown/unloaded data must fail open. | `movement.yml:checks.noclip`; `NoclipRulesTest` | **Partial** |
| AirJump | New upward motion after descending airborne phase | `AirJumpCheck`, movement snapshots, support and tracked impulse state | Untracked plugin velocity, effects and special movement can resemble it. Review-only. | `movement.yml:checks.airjump`; `AirborneEvidenceTest` | **Partial** |
| NoSlow | Movement displacement during active item use | `NoSlowCheck`, item-use state, movement snapshots and block/effect context | Custom items, attributes, sprint transitions and high-slipperiness surfaces require live validation. | `movement.yml:checks.noslow`; `MovementDetectorRulesTest` | **Partial** |
| InventoryMove | Sustained movement while a non-player inventory is open | `InventoryMoveCheck`, inventory state and movement snapshots | Plugin GUIs and allowed movement while menus are open can be legitimate. Review-only. | `movement.yml:checks.inventorymove`; no dedicated Paper GUI test | **Partial** |
| ElytraFly | Sustained upward gliding motion without a tracked external impulse | `DeferredTelemetryCheck`; movement snapshots, gliding state and impulse tracker | Firework boosts, riptide transitions, velocity and plugins require additional context. Review-only; not an elytra simulator. | `movement.yml:checks.elytrafly`; telemetry rule tests partial | **Review-only** |
| WaterWalk | Near-level movement over water surface | `WaterWalkCheck`, movement snapshots and block/fluid state | Swimming, riding, flight, fluid and waterlogged block contexts require validation. Review-only. | `movement.yml:checks.waterwalk`; `JesusRulesTest` and water predicate tests | **Partial** |
| Blink | Repeated large position discontinuities in short packet intervals | `BlinkCheck`, PacketEvents and bounded packet windows | Packet buffering, network spikes, teleports and server scheduling are alternatives. Review-only. | `movement.yml:checks.blink`; `BlinkRulesTest` | **Partial** |
| InvalidMovement | Repeated packet coordinates outside world height or border | `DeferredTelemetryCheck`; PacketEvents samples and world bounds | Server protocol rejection and packet queue timing must be distinguished. Review-only; not a complete movement validator. | `movement.yml:checks.invalidmovement`; telemetry predicate tests | **Review-only** |
| PositionSpoof | Large mismatch between packet position and server accepted position at drain time | `DeferredTelemetryCheck`; PacketEvents plus Bukkit accepted position | Queue timing, teleports, packet backlogs and correction ordering can explain mismatches. Review-only. | `movement.yml:checks.positionspoof`; telemetry tests partial | **Review-only** |
| RotationSpoof | Repeated large rotation discontinuities or packet/server rotation mismatch | `DeferredTelemetryCheck`; packet yaw/pitch and server rotation | Rapid manual turns, sensitivity and packet backlog are valid alternatives. Review-only. | `movement.yml:checks.rotationspoof`; telemetry predicate tests | **Review-only** |

## Vehicle modules

| Module | Detection concept and required inputs | Existing implementation / dependencies | Evidence, exemptions and mitigation | Config / tests | Status |
|---|---|---|---|---|---|
| BoatFly | Repeated upward boat passenger movement outside expected fluid/ground context | `DeferredTelemetryCheck`; movement snapshots, vehicle type and environment | Does not simulate boat buoyancy, steering, collision or server-specific vehicle physics. Review-only. | `vehicles.yml:checks.boatfly`; no dedicated vehicle integration test | **Review-only** |
| VehicleFly | Repeated upward passenger movement on non-boat vehicles | `DeferredTelemetryCheck`; movement snapshots and vehicle state | Minecart/vehicle mechanics, slopes, collisions and plugins are not fully simulated. Review-only. | `vehicles.yml:checks.vehiclefly`; no dedicated vehicle integration test | **Review-only** |
| EntityFly | Repeated upward passenger movement on living mounts | `DeferredTelemetryCheck`; movement snapshots, mount type and environment | Mount-specific movement, collision, attributes and plugins are not simulated completely. Review-only. | `vehicles.yml:checks.entityfly`; no dedicated vehicle integration test | **Review-only** |

## Findings and required next work

1. **PingSpoof was a false implementation claim:** it had a registry entry but no event capability. It is now explicitly inactive, cannot be enabled through the configuration setter, is shown as DISABLED in the GUI, and is reported as having no observable input in `/apexac checks`.
2. **Review-only status was hidden:** active `DeferredTelemetryCheck` entries are now marked review-only in the check capability contract and GUI. They remain evidence-only.
3. **GUI icon state was misleading:** icons now reflect actual runtime dispatch state rather than only the saved YAML toggle. A check blocked by a category master, PacketEvents dependency or runtime fault displays red dye.
4. **The command label overstated completion:** `/apexac checks` now reports registered modules and distinguishes review-only and no-input modules.
5. **Alert delivery diagnostics were not actual delivery results:** `staff_broadcast` now reflects successful in-game sends and includes a reason such as `STAFF_ALERTS_DISABLED`, `NO_REVIEW_RESULT`, `REVIEW_FALSE_POSITIVE`, `REVIEW_COOLDOWN`, `NO_AUTHORIZED_STAFF_ONLINE`, `ALL_STAFF_MUTED`, `RATE_LIMITED`, `SEND_FAILED`, or `SENT_TO_ONLINE_RECIPIENTS` (the server successfully invoked the recipient send path; client acknowledgement is not exposed by Bukkit). Failure diagnostics are rate-limited.
6. **Individual staff alert preferences were missing:** staff can now use `/apexac alerts personal on|off`; the preference persists in `alerts.yml` across reconnects/reloads and is bounded to 512 stored staff preferences.
7. **No live delivery proof exists yet:** the above path still needs a real Paper 1.21.11 server with an authorized staff account and a separate unauthorized account. Console output and formatter tests do not prove in-game delivery.
8. **No complete physics or historical combat system exists:** movement setbacks, historical Reach rewind, full Hitbox validation, full vehicle physics, and robust RTT/ack-based PingSpoof analysis remain incomplete.
9. **Per-module tests remain incomplete:** the current JUnit suite covers selected rules/windows and routing; a labelled legitimate/suspicious fixture and end-to-end test is still required for each module before any can be promoted to Complete.

## Status summary

| Status | Count | Meaning |
|---|---:|---|
| Partial | 26 | Real direct check logic exists, but integration, physics/context coverage, tests, or live validation is incomplete. |
| Review-only | 22 | Server-observable correlation evidence only; no independent mitigation or punishment. |
| Disabled | 1 | PingSpoof has no defensible active input model and is intentionally inactive. |
| Complete | 0 | No module has passed all required automated and live Paper acceptance tests. |
| Not implemented | 0 catalogue IDs | All 49 IDs are accounted for; this does not imply all have functional detectors. |

**Acceptance gate:** do not mark a module Complete until its actual dependencies, exemptions, configurable thresholds, evidence route, mitigation policy, regression tests, legitimate-play negative fixtures and Paper 1.21.11 runtime behavior have all been verified.
