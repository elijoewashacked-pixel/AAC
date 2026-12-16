# Phase 3 — Detection Checks Status (0.5.9-alpha detection expansion)

**Status: expanded partial implementation; not complete or production-ready.** Seventeen concrete checks are registered. The remaining catalogue is deferred with explicit reasons in `docs/DEFERRED_CHECKS.md`.

## Concrete registered checks

### Combat
1. `reach` — server-confirmed direct-hit distance review heuristic; no ping allowance or rewind model.
2. `autoclicker` — packet attack-attempt cadence heuristic; not accepted-hit CPS or proof of automation.
3. `noswing` — accepted-hit / arm-swing correlation with bounded event ordering.
4. `multiaura` — multiple distinct accepted PvP targets within a short window, with common area-hit cases excluded.
5. `wallhit` — confirmed-hit/view-ray obstruction correlation using precise block ray tracing.
6. `fastattack` — repeated accepted hits while server cooldown power is low; review-only because vanilla accepts reduced-power early hits.

### Movement and packets
7. `packet-sanity` — malformed movement packet field validation.
8. `timer` — sustained active movement-packet rate heuristic.
9. `speed` — preliminary server-tick horizontal movement heuristic.
10. `fly` — preliminary airborne rise/hover heuristic.
11. `nofall` — fall-distance reset observation while descending over air; normal landings disarm the episode.
12. `noslow` — active item-use movement heuristic with common exclusions.
13. `waterwalk` — sustained near-level surface travel over water heuristic.
14. `phase` — repeated destination collision-overlap observation.
15. `airjump` — descending-airborne to fresh upward velocity/displacement transition without a tracked impulse; review-only.
16. `spider` — at least eight consecutive upward ticks totaling about one block beside a solid two-block wall without a climbing state; bounded loaded-chunk query; review-only.
17. `inventorymove` — sustained directionally consistent movement while a non-player container is open; review-only.

All checks are opt-in and default OFF. The movement checks are review-only and must not be used as automatic punishment or setback triggers. Packet-dependent checks require the Packet module and a live bundled PacketEvents bridge. The GUI lists only registered checks as toggleable; unimplemented entries remain barriers.

## Defensive validation

See `docs/PHASE3_TEST_PLAN.md` for core positive fixtures and legitimate-negative controls. See `docs/PHASE3_OBSERVABILITY.md` and `docs/DEFERRED_CHECKS.md` for client-only and physics-model limitations. In particular, server telemetry cannot directly reveal the client's crosshair, private ESP rendering, or local aim-assist algorithm.

## New regression focus

- NoFall: a normal landing must clear an armed fall episode before a later independent fall.
- WaterWalk: count distinct observed ticks only; do not infer travel during missing event ticks; retain cooldown after a signal.
- NoSlow: exclude sprinting, recent impulses, common effects, fluid/flight contexts, and high-slipperiness surfaces.
- FastAttack: bounded per-player ring storage must not allocate a temporary array on each accepted hit.
- All movement samples: ignore world changes, backward tick movement, teleports and relevant external impulses.

## Not implemented

Broader KillAura, AimAssist/Aimbot, TriggerBot, separate Hitbox/Criticals/AutoBlock, Velocity/AntiKnockback, Backtrack/FakeLag/PingSpoof, NoCooldown bypass proof, advanced movement physics, vehicle simulation, spear simulation, and private ESP/freecam detection remain deferred. Some are inherently not directly distinguishable from legitimate player input with server telemetry alone.

## Acceptance gate

Phase 3 remains PARTIAL until there is successful full Maven/JUnit compilation against actual dependencies, live Paper 1.21.11 testing, controlled positive fixtures, legitimate-player negative fixtures, and false-positive review. No zero-false-positive claim is possible. General movement setbacks and broad mitigation remain unimplemented.
