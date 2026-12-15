# APEX AC Phase 3 — Detection Validation Plan

**Target:** Paper 1.21.11, Java 21, PacketEvents 2.11.1-compatible build  
**Current scope:** seven concrete review-only checks. This document separates implemented checks from planned checks that are not yet registered.

## Safety and test setup

- Use a private Paper test server with consenting test accounts.
- Keep `punishments.yml` disabled and `mode: REVIEW` during all Phase 3 testing.
- Keep all checks disabled until a test operator enables one specific check and its required category/master switches.
- Change one variable at a time; record Paper build, PacketEvents build, TPS/MSPT, client protocol, ping/jitter observations and scenario notes.
- Run a legitimate-player control scenario before and after each modified-client or synthetic test scenario.
- A signal is evidence for staff review, not proof of cheating. Do not use one signal as an automatic ban reason.
- Do not use a public-server bypass client or attempt to evade another server's rules. Synthetic fixtures should feed controlled observations into the APEX AC pipeline.

## Currently implemented checks

### 1. `reach`

**Observed inputs:** server-confirmed direct damage, attacker eye position, target bounding box, world/game mode/vehicle state, current entity-interaction-range attribute, item context.

**Positive fixture:** repeatedly submit accepted direct-hit events where the attacker's eye-to-target-AABB distance exceeds the attribute range plus the configured conservative tolerance. The check should emit low-weight evidence only after repeated outliers inside its bounded window.

**Legitimate controls:** normal range hits; target AABB edge contacts; moving attacker/target; knockback; high latency/jitter; creative/spectator; vehicles; projectile damage; spear Jab/Charge; interaction-range attribute changes. The current check excludes several of these cases rather than attempting an unvalidated compensation model.

**Expected result:** ordinary hits should not signal; repeated server-confirmed outliers may signal. It does not rewind historical target positions and is not a complete reach simulator.

### 2. `autoclicker`

**Observed inputs:** PacketEvents attack-intent packet timestamps, held in a fixed-size interval window.

**Positive fixture:** synthetic attack-attempt timestamps matching the check's narrow sustained high-rate/low-variation condition should produce low-weight review evidence.

**Legitimate controls:** modern cooldown-limited accepted hits; high attack-attempt rate without accepted damage; variable human input; mouse polling variation; packet batching/jitter; server scheduling delays; protocol translation.

**Expected result:** only a narrow cadence pattern should produce evidence. Do not interpret packet attempts as accepted hits or convert a raw CPS number into proof of automation. This is not a 1.8-style CPS check.

### 3. `noswing`

**Observed inputs:** server-observed arm-swing animation events and accepted direct player-versus-player hits, correlated with a bounded two-server-tick tolerance.

**Positive fixture:** five consecutive accepted direct PvP hits with no nearby swing observation should produce one review signal.

**Legitimate controls:** swing event arriving before/after hit callback; animation delayed within the tolerance; sword sweep/area hit; projectile; spear; protocol translation; plugin-generated damage; event cancellation.

**Expected result:** matched swings reset the consecutive-miss count. Projectile and spear cases are excluded. A missing swing alone is never an enforcement action.

### 4. `multiaura`

**Observed inputs:** accepted direct PvP hits and distinct target UUIDs in a two-server-tick window.

**Positive fixture:** three distinct player targets receiving accepted direct hits in the short window using a non-excluded weapon context should produce low-weight corroborative evidence.

**Legitimate controls:** sword sweep; spear multi-hit; mace/area mechanics; projectiles; duplicate target events; plugin damage; targets changing worlds; slow sequential combat.

**Expected result:** the current check excludes projectiles and common sword/spear/mace cases. It is deliberately narrow and will miss many multi-target patterns; that is preferable to broad false positives.

### 5. `wallhit`

**Observed inputs:** accepted direct PvP hit, current view ray, target entity bounding box, and Paper's precise block collision ray trace.

**Positive fixture:** in a controlled static scene, repeatedly record a direct hit where the view ray intersects the target while a solid block collision is clearly closer than the target hit point.

**Legitimate controls:** glass/leaves/foliage; slabs, stairs, fences, trapdoors and other partial shapes; target or attacker movement between packet receipt and event callback; yaw changes; spear/projectile/vehicle damage; unusual plugin hitboxes.

**Expected result:** only repeated, clear solid-block occlusion observations should emit review evidence. Partial-block and timing edge cases must be inspected manually. Paper documents that block ray tracing uses precise collision shapes and may load chunks, so this operation must remain short-range and event-driven.

### 6. `packet-sanity`

**Observed inputs:** PacketEvents movement packet coordinate and rotation fields.

**Positive fixtures:** non-finite coordinates/rotation values; pitch outside the protocol range; coordinates outside the representable safe range.

**Legitimate controls:** finite normal values; legal extreme coordinates; position-only packets; rotation-only packets; packets without position/rotation changes; normal teleport transitions.

**Expected result:** only malformed values in fields marked changed should signal. This is a narrow malformed-packet check, not a general movement check.

### 7. `timer`

**Observed inputs:** monotonic PacketEvents arrival timestamps for movement packets that actually changed position or rotation, tracked in a bounded five-second window.

**Positive fixture:** a sustained synthetic movement-packet rate above the current conservative threshold for the full minimum sample span should produce review evidence.

**Legitimate controls:** ordinary 20-tick movement; packet bursts after a network pause; server scheduling delay; jitter; idle players; rotation-only movement; protocol translation; temporary packet gaps.

**Expected result:** short bursts should not signal. A sustained rate observation may signal for review, but packet arrival timing is not identical to client input timing. Do not use this check alone for punishment.

## Planned checks — not implemented

The following names may appear in YAML as disabled scaffolding. They are **not registered** and must not be represented as working:

- Combat: KillAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, AutoBlock, Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof, FastAttack, NoCooldown, InvalidInteract, ProjectileAim, AutoTotem and AutoPotion.
- Movement: Fly, Speed, Jesus/WaterWalk, Spider, Step, HighJump, LongJump, BunnyHop, Strafe, NoFall, Phase/Noclip, AirJump, NoSlow, InventoryMove, ElytraFly, Blink, InvalidMovement, PositionSpoof and RotationSpoof.
- Vehicles/special: BoatFly, VehicleFly, EntityFly, boats/ice boats, horses, camels, Happy Ghasts, Nautili/Zombie Nautili, spear Jab/Charge/Lunge and mounted spear combat.
- Freecam-related validation: block/entity interaction reach and obstruction plausibility only; the server cannot read private camera coordinates.

### Planned-category validation principles

| Category | Server-observable evidence | Required legitimate controls / limits |
|---|---|---|
| KillAura / MultiAura / AimAssist / Aimbot | attack intent, accepted hits, target switches, rotation and target geometry over time | aim jitter, target movement, knockback, multiple nearby targets, entity hitboxes, latency; client aim intent is not directly observable |
| TriggerBot | attack packet timing relative to server-observed target visibility/rotation and accepted damage | modern attack cooldown, attack attempts rejected by cooldown, moving targets, packet batching; crosshair state is private and timing alone is not proof |
| Criticals / AutoBlock | server damage outcome, item/block-use state and attack events | sprint resets, shields, weapon attributes, effects, jump state, server combat cooldown; no single Bukkit event reliably proves the client-side sequence |
| Velocity / AntiKnockback | recorded server-applied knockback/velocity impulse followed by subsequent movement and collision state | walls, knockback resistance, explosions, fluids, slime, vehicles, teleports, server corrections and client-reported ground state |
| Backtrack / FakeLag / PingSpoof / Blink | server-observed packet arrival gaps/bursts, target history and action timing | real network jitter, congestion, reconnects, server tick stalls and protocol translation; do not equate `Player#getPing()` with RTT |
| Fly / Speed / BunnyHop / Strafe / Step / Jump | position deltas, velocity, attributes, collisions and movement environment | friction, ice, slime, honey, fluids, effects, knockback, Elytra, riptide, teleport, mounts and tick lag; requires a verified movement simulator |
| NoFall / Phase / Noclip / NoSlow / InventoryMove | fall/landing events, block collision, fluid and inventory/action state | honey/slime/powder snow/cobweb/water, ladders/vines, effects, creative/spectator, teleport and legitimate inventory state |
| Vehicle movement | vehicle type, passenger state, vehicle position, world collision and environment | water/current/bubble columns, ice boats, slopes, mount-specific attributes, Happy Ghasts, Nautili, server passenger sync |
| Spear Jab/Charge/Lunge | held item/material/enchantments, accepted hit, relative movement and mounted state | spear-specific reach, line hit, closing speed, Lunge, hunger, mounted combat and tick transitions; do not reuse sword reach constants |
| Freecam / block ESP | block/entity interaction requests and authoritative player eye/range/occlusion state | block shapes, edge interactions, reach attributes and packet timing; ESP rendering and private camera coordinates are not directly observable server-side |

## Acceptance gate for Phase 3

Phase 3 is not complete until each planned check selected for release has:

1. A concrete check class registered through `CheckBootstrap` (not a config key alone).
2. Unit tests for its deterministic state/correlation helpers.
3. Controlled server-side positive and legitimate-negative scenarios.
4. Real compilation against Paper 1.21.11 and PacketEvents artifacts (where applicable).
5. Live tests on a private Paper 1.21.11 server with representative legitimate clients and relevant protocol translation, if used.
6. Bounded state, disconnect cleanup, sensible signal cooldowns and no main-thread blocking I/O.
7. A documented observability limit and false-positive analysis.

No check should cancel packets, modify movement, or punish players as part of Phase 3 validation. Keep all switches disabled by default until the owner has reviewed and tested them.
