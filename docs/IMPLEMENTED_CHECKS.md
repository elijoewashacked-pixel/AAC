# Implemented Checks — APEX AC 0.5.9-alpha detection expansion

The registry contains **26 concrete checks**. Only these checks can emit detection evidence. Other YAML keys are planning entries only and are not detectors, even if someone edits their setting directly.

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

## Runtime configuration

All checks default OFF. Enable a check through `/apexac customize` or its YAML key, plus the parent module switches. Packet-dependent checks require the packet module and a successfully initialized bundled PacketEvents bridge. Use `/apexac checks` to inspect actual running state and event counters.

## Explicit limitations

No check is false-flag-proof. Speed, Fly, NoFall, NoSlow, WaterWalk, Phase, FastAttack, AutoClicker, Step, HighJump, LongJump, Blink, InvalidInteract, Velocity and AntiKnockback are review heuristics, not standalone punishment evidence. No validated full 1.21.11 movement simulator, lag-compensated combat rewind, broad aim model, or vehicle simulator is included. The new velocity/antiknockback checks are narrow review heuristics, not verified response physics. General movement setbacks and velocity correction are not implemented. Do not enable automatic punishments for these signals.
