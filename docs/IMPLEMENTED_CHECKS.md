# Implemented Checks — APEX AC 0.5.9-alpha detection expansion

The catalogue contains **49 module IDs**, not 49 complete independent detectors: 26 are direct check registrations, 22 are active review-only telemetry models, and PingSpoof is intentionally inactive because it has no defensible server-observable input model. All default OFF. See [MODULE_AUDIT.md](MODULE_AUDIT.md) for the full per-module dependency and status inventory.

## Combat

- `reach` — Conservative server-confirmed direct-hit distance heuristic. It uses current server-observed target bounds and the interaction-range attribute; it is not lag-compensated rewind and does not apply ping-based reach allowance.
- `autoclicker` — Experimental PacketEvents attack-attempt cadence heuristic. Attempts are not equivalent to accepted hits or human input; jitter and client/server scheduling affect the sample.
- `noswing` — Correlates accepted direct PvP hits with server-observed arm-swing animation in a bounded ordering window.
- `multiaura` — Corroborative burst signal for several distinct accepted direct PvP targets in a short server-tick window; common area-hit/projectile cases are excluded.
- `wallhit` — Repeated direct-hit/view-ray correlation where a precise block ray trace appears to obstruct the target first. Partial blocks and event timing require review.
- `fastattack` — Review-only signal for repeated accepted direct hits when the server attack-cooldown power is low. Vanilla permits weakened early attacks, so this is not proof of a cooldown bypass.
- `velocity` — Narrow review signal for a sufficiently strong server-observed velocity event followed by almost no net movement over four ticks in a clear lane. A velocity event paired with a recent knockback/explosion event is deduplicated. Plugin velocity and client counter-input can create legitimate cases.
- `antiknockback` — Narrow review signal for a sufficiently strong combat knockback event followed by almost no net movement over four ticks in a clear lane. It is not a full knockback simulation and is never punishment evidence by itself.
- `invalidinteract` — Repeated PacketEvents attack packets against a nearby player beyond the attacker's server-configured entity-interaction range plus a conservative tolerance. Stale targets and lag can resemble this; it is review-only.

## Movement and packets

- `packet-sanity` — Detects unambiguous malformed movement packet values such as non-finite/out-of-domain coordinates or pitch. Requires the bundled PacketEvents bridge.
- `timer` — Review-only sustained movement-packet arrival-rate heuristic over a bounded five-second window. Packet arrival time is not client input time.
- `speed` — Preliminary 20-server-tick horizontal displacement heuristic with common environment/effect/impulse exclusions. Not a complete movement simulator.
- `fly` — Preliminary sustained airborne-rise/hover heuristic with conservative state exclusions. Not a complete movement simulator.
- `nofall` — Review signal when the server-observed fall-distance value collapses near zero while the player is still descending over air after a long fall. Landing disarms the prior fall episode; event timing still requires live validation.
- `noslow` — Review heuristic comparing displacement during active item use with a conservative threshold. It excludes common effects, impulses, sprinting and high-slipperiness support blocks; custom item/attribute plugins can still affect it.
- `waterwalk` — Review signal for repeated near-level travel over a water block while the player is not in a swimming/riding/flight state. It counts observed movement ticks only and resets on gaps/invalid context.
- `jesus` — Separate review signal for repeated horizontal travel over a water surface with bounded vertical bobbing. It reuses strict water-surface/environment gates but does not claim to identify automated input.
- `phase` — Review signal for repeated destination collision overlap over consecutive movement ticks. It excludes common teleport/impulse/vehicle/flight cases and nearby-entity ambiguity; this is not a full block-physics proof.
- `noclip` — Review signal when repeated accepted movement segments cross a full occluding block and end clearly beyond its ray-hit face. It ray-traces only through already-loaded chunks and is a narrow path-crossing observation, not a full collision simulator.
- `airjump` — Review signal for a new upward velocity/displacement sample after a descending airborne phase, while both observed positions are over air and no tracked impulse or common special movement state is present. Untracked plugin velocity can still resemble this.
- `spider` — Review signal for at least eight consecutive upward movement ticks totaling about one block while adjacent to a solid two-block wall, without a server-observed climbing state. It queries at most eight blocks in already-loaded chunks and does not load chunks.
- `inventorymove` — Review signal for sustained, directionally consistent horizontal movement while a non-player container inventory is open. Plugin GUIs and external movement can cause legitimate cases.
- `step` — Review signal for a single accepted movement sample rising over 1.05 blocks with support observed at both ends and a short horizontal displacement. Stairs, custom step attributes, and plugins can affect it.
- `highjump` — Review signal for an observed jump rise of at least 1.60 blocks within a bounded airborne window, excluding common effects and tracked impulses. Not a physics proof.
- `longjump` — Review signal for at least 7 blocks of airborne path and 6.2 blocks net travel within 12 ticks, excluding common effects and tracked impulses. Not a physics proof.
- `blink` — Repeated single-packet position discontinuities of at least 2.75 blocks with short packet gaps. Packet buffering and lag spikes can resemble it; requires PacketEvents.


## Additional combat telemetry models (14)

- `killaura` — Correlates rapid packet target switches with accepted direct-hit bursts. It can flag legitimate multi-opponent fights and is not a stand-alone KillAura verdict.
- `aimassist` — Tracks view-to-target angular error over accepted hits. High manual accuracy can produce the same pattern; it cannot identify an aim-assist algorithm.
- `aimbot` — Tracks repeated very small view-to-target angular error over accepted hits. This is a weak precision correlation, not proof of automated aiming.
- `triggerbot` — Correlates attack packets arriving shortly after rotation updates. Fast manual reactions and packet ordering can resemble this.
- `hitbox` — Reviews accepted hits where the latest sampled view ray misses target bounds. Packet/event ordering can make the sampled rotation stale.
- `criticals` — Correlates attack-time client ground claims with server-side support and vertical-motion context. It does not observe a client critical flag or prove a critical modifier bypass.
- `autoblock` — Correlates accepted hits with the server-reported blocking state. Legitimate shield/weapon timing remains possible.
- `backtrack` — Reviews attack events following packet-arrival gaps and extended-range context. It cannot reconstruct client target history or prove backtracking.
- `fakelag` — Counts repeated large packet-arrival gaps. Legitimate network and device stalls are common alternatives.
- `pingspoof` — Registered for catalogue compatibility but intentionally does not consume packet events or emit evidence in 1.0.0-beta. Packet-arrival gaps and Paper's coarse ping estimate are not sufficient to identify deliberate latency manipulation.
- `nocooldown` — Reviews repeated adjacent-tick accepted hits while attack cooldown remains low. Vanilla weak hits and custom weapon attributes can explain them.
- `projectileaim` — Tracks projectile launches, impacts and entity hits. High accuracy alone does not demonstrate aim assistance.
- `autototem` — Correlates very quick hand swaps after a totem pop. It cannot see hidden client macros or all inventory packet flows.
- `autopotion` — Correlates rapid potion-slot selection with right-click item-use events, plus consume observations. Fast manual use is indistinguishable from automation with these events alone.

## Additional movement and vehicle telemetry models (9)

- `bunnyhop` — Counts repeated supported jump takeoffs with horizontal travel; normal bunny-hopping can produce the same pattern.
- `strafe` — Reviews sustained lateral movement while recent input telemetry does not indicate a left/right press. Stale input, knockback and movement plugins can resemble it; requires PacketEvents.
- `elytrafly` — Reviews sustained upward velocity while gliding without a tracked external impulse. Firework boosts and plugins must be excluded.
- `invalidmovement` — Reviews repeated packet coordinates outside world height or border bounds. It complements, but does not replace, protocol validation.
- `positionspoof` — Reviews repeated large disagreements between received packet positions and the server position when the packet is drained. Queue timing and corrections can cause this.
- `rotationspoof` — Reviews rapid rotation discontinuities and large packet/server rotation differences. Rapid manual turns and packet backlogs can resemble them.
- `boatfly` — Reviews repeated upward boat passenger movement outside fluid/ground context.
- `vehiclefly` — Reviews repeated upward passenger movement on non-boat vehicles.
- `entityfly` — Reviews repeated upward passenger movement on living mounts. These are mount telemetry heuristics, not a complete vehicle physics model.

## Runtime configuration

All checks default OFF. Enable a check through `/apexac customize` or its YAML key, plus the parent module switches. Packet-dependent checks require the packet module and a successfully initialized bundled PacketEvents bridge. Use `/apexac checks` to inspect actual running state and event counters.

## Explicit limitations

No check is false-flag-proof. Speed, Fly, NoFall, NoSlow, WaterWalk, Phase, FastAttack, AutoClicker, Step, HighJump, LongJump, Blink, InvalidInteract, Velocity and AntiKnockback are review heuristics, not standalone punishment evidence. No validated full 1.21.11 movement simulator, lag-compensated combat rewind, client-side aim/trigger algorithm model, or complete vehicle simulator is included. The new velocity/antiknockback checks are narrow review heuristics, not verified response physics. General movement setbacks and velocity correction are not implemented. Do not enable automatic punishments for these signals.
