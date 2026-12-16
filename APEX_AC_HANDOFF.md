# APEX AC — Project Handoff (0.5.9-alpha)

- Target: Minecraft Java 1.21.11, Paper 1.21.11, Java 21, Maven.
- PacketEvents 2.15.1 is configured as a compile-scope dependency with APEX-specific Shade relocations. The final shaded JAR still needs a successful Maven build and inspection. Remove a standalone PacketEvents JAR when using the bundled copy.
- The local `FlagReviewEngine` and `/apexac ai review <player>` classify recent signals as likely genuine / likely false positive / inconclusive. This is a deterministic evidence-quality heuristic, not trained ML or a guilt verdict; the score is not a cheating probability.
- 0.5.9 wires `AutomaticFlagReviewer` into `ViolationPipeline`: every accepted signal is recorded and automatically reviewed before alert delivery. Staff/Discord only receive LIKELY_GENUINE episodes; INCONCLUSIVE/LIKELY_FALSE_POSITIVE remain in evidence and console `AUTO_REVIEW` diagnostics. Recalculation is at most 2.5/sec/player and 100/sec globally; review state LRU cap 1,024.
- Calibration status: only synthetic labelled fixtures have been run. No trained ML model exists and no real-server labelled corpus is available. Real legitimate and controlled test sessions are required to estimate false-positive/false-negative rates before production reliance.
- Seventeen concrete checks are registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `fastattack`, `packet-sanity`, `timer`, `speed`, `fly`, `nofall`, `noslow`, `waterwalk`, `phase`, `airjump`, `spider`, and `inventorymove`.
- All checks remain disabled by default. Several movement/combat checks are review-only heuristics and must not drive automatic punishment or movement setbacks.
- The 0.5.7 patch adds fault-latch-compatible registrations for five movement/combat checks, bounded no-allocation FastAttack hit-window pruning, NoFall normal-landing reset, WaterWalk observed-tick counting/cooldown retention, NoSlow sprint/slipperiness exclusions, and deterministic rule tests.
- General movement setbacks, velocity correction, vehicle physics, complete spear simulation, advanced aim/automation detection and client-only ESP/freecam detection remain deferred. See `docs/DEFERRED_CHECKS.md`.
- PacketEvents is GPL-3.0-only. Retain the license and `THIRD_PARTY_NOTICES.md` and comply with redistribution obligations.
- This patch received local source/config and pure-rule checks only. Full Maven/JUnit compilation and live Paper 1.21.11 validation remain mandatory.

## Required validation

Run `mvn --batch-mode -U clean verify` using JDK 21 and network access. Then test a clean Paper 1.21.11 server without a standalone PacketEvents plugin. Verify plugin startup, packet bridge startup, ordinary movement negatives, controlled positive fixtures, menu toggles, alerts, reload, restart and shutdown. Keep automatic punishments disabled during alpha testing.
