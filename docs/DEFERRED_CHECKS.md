# Deferred Detection Checks — APEX AC 0.5.9-alpha

The checks below are **not implemented detectors**. The matching config entries, where present, are display/planning entries only and cannot be enabled through the GUI.

## Combat checks requiring evidence models not yet validated

- Broader `killaura` variants beyond the narrow `multiaura` corroboration.
- `aimassist` and `aimbot`: server observes rotations and outcomes, not the client's aim algorithm. Human skill, sensitivity, mouse polling and network delivery overlap heavily.
- `triggerbot`: the server cannot read crosshair state or determine whether a human or software initiated an attack. It can only correlate observable packets/hits; that alone is not proof.
- `hitbox`: server-authoritative target bounds already constrain accepted hits. The current `reach` check covers a narrow range-outlier case; there is no separate reliable client-hitbox detector.
- `criticals`: the server applies critical-hit rules when resolving damage. An event being marked critical means the server accepted its critical conditions; it is not evidence of a critical cheat.
- `autoblock`: shield/block state is server-visible, but whether a player toggled it manually or through automation is not distinguishable from ordinary inputs with current telemetry.
- `velocity` / `antiknockback` now have narrow review-only event-response checks. They wait four ticks after a strong server-observed impulse and only report near-zero displacement when the sampled lane is clear. They do not model knockback resistance, full collision physics, all plugins, or client counter-input; they are not safe for punishment or correction.
- `backtrack`, `fakelag`, `pingspoof`: packet arrival and estimated ping are not reliable proof of a player's claimed network delay or client history manipulation. Network jitter and proxies are legitimate causes.
- `nocooldown`: overlaps with `fastattack`; vanilla may accept early attacks with reduced attack power. The current signal is review-only, not a cooldown bypass verdict.
- `invalidinteract` now has a narrow PacketEvents review check for repeated attacks against nearby players outside the server interaction range. It skips missing/stale target IDs and does not cancel packets.
- `projectileaim`, `autototem`, `autopotion`: accuracy and fast inventory actions are not enough to distinguish assistance/macros from legitimate player skill and input.

## Movement checks awaiting a verified 1.21.11 simulator

- `jesus` (beyond the narrow water-surface review signal), `bunnyhop`, `strafe`, `noclip` (beyond the narrow collision-overlap review signal), `elytrafly`, `invalidmovement` (beyond malformed-field validation), `positionspoof`, and `rotationspoof`.
`step`, `highjump`, `longjump`, and `blink` also have narrow review-only implementations; they are not a versioned physics simulation. - `spider`, `airjump`, and `inventorymove` now have narrow review-only implementations. They are not complete physics proofs: Spider uses a bounded adjacent-wall observation, AirJump uses server-observed velocity/displacement transitions, and InventoryMove correlates movement with an open container. Each requires controlled Paper tests and plugin-compatibility review before any enforcement use.
- These require tick-accurate prediction of collision shapes, movement attributes/modifiers, effects, fluids, block friction, client input, knockback, teleports, and version-specific mechanics. Simple thresholds are not safe replacements.

## Vehicles and special mechanics

- `boatfly`, `vehiclefly`, `entityfly`, and mount-specific simulations for horses, camels, happy ghasts, nautilus and zombie nautilus.
- Spear Jab/Charge/Lunge and mounted spear combat require dedicated 1.21.11 reach/charge models and regression fixtures.

## Client-only features

- Private block ESP overlays and the client's freecam camera location cannot be read directly by a server. A server may validate suspicious consequences such as impossible/out-of-range interactions, but cannot directly see a private renderer or camera.

## General acceptance rule

A planned detector is not implemented until it has concrete event inputs, a bounded state model, deterministic tests, legitimate-player negative fixtures, real Paper/PacketEvents compilation, and controlled server validation. Do not add placeholders to the registry, apply automatic setbacks, or punish from a single heuristic signal.
