# Implemented Checks — 0.5.1-alpha

Only the following checks are registered by `CheckBootstrap`. Each check and its category/master switches default to false. All checks emit review evidence only; none cancel gameplay or directly punish.

## Combat

### `reach`
- Uses server-confirmed direct damage and distance from attacker eye position to the nearest point on the target bounding box.
- Uses `ENTITY_INTERACTION_RANGE` where available and a fixed conservative tolerance.
- Does **not** use `Player#getPing()`; Paper explicitly warns that the value is not round-trip time and must not be used for anti-cheat decisions.
- Excludes projectile, vehicle and spear cases; requires repeated outliers inside a bounded time window.
- Limitations: no full historical rewind, target interpolation or complete collision/occlusion model.

### `autoclicker`
- Observes PacketEvents attack-intent packet timestamps in a bounded ring.
- Detects only a narrow high-rate/low-variation pattern and emits low-weight review evidence.
- Modern attack cooldown means attack packet attempts are not the same as accepted hits or actual damage. This check is not a 1.8-style CPS verdict and cannot establish automation alone.

### `noswing`
- Correlates accepted direct PvP hits with server-observed arm animation events.
- Allows a two-tick ordering window for attack and animation callbacks; requires five consecutive unmatched hits.
- Excludes projectile and spear cases. Review-only; custom clients, protocol translation and event ordering can affect observations.

### `multiaura`
- Requires at least three distinct player targets to receive accepted direct hits within a two-server-tick window.
- Excludes projectile, sword and spear attacks to avoid common area-hit mechanics.
- This is a narrow corroborative signal; it does not claim to detect every aura or target-switch pattern.

### `wallhit`
- On accepted direct PvP hits, requires the target to intersect the current view ray and checks whether Paper's precise block ray trace finds a block collision before the target.
- Requires repeated observations in a bounded window; excludes spear, projectile and vehicle cases.
- Partial blocks, player movement between packet receipt and event handling, and view rotation changes can cause ambiguity. Never use this check alone for punishment.

## Movement / packets

### `packet-sanity`
- Checks malformed movement packet coordinates and rotations (non-finite values, extreme representable coordinates and pitch outside the protocol range).
- Does not detect general movement cheats. Requires PacketEvents.

### `timer`
- Counts active position/rotation movement packets using PacketEvents monotonic arrival timestamps in a five-second bounded window.
- Requires a sustained rate above a conservative threshold and a minimum sample span; short packet bursts do not trigger it.
- Network scheduling and protocol translation can still affect arrival patterns. Review-only, requires PacketEvents.

## Shared limitations

- All check signals are evidence, not proof. `punishments.yml` remains disabled by default.
- Enabling a check requires its category switch, category master switch and per-check switch.
- These checks have not yet passed live false-positive validation on Paper 1.21.11.
