# APEX AC — 25-Batch Completion Matrix

This matrix separates **source implementation** from **acceptance testing**. A batch is not considered production-accepted merely because code or documentation exists.

| Batch | Scope | Source state | Acceptance state |
|---:|---|---|---|
| 1 | Core classes and lifecycle | Present | Build/runtime pending |
| 2 | Configuration, player tracking, registry, mitigation policy, diagnostics | Present | Build/runtime pending |
| 3 | Commands, listeners, message utilities | Present | Build/runtime pending |
| 4 | Maven, plugin descriptor, 12 configs, README | Present | Maven/Paper verification pending |
| 5 | Movement tracking | Present | Paper runtime and event-order tests pending |
| 6 | Combat tracking | Present | Paper runtime and event-correlation tests pending |
| 7 | PacketEvents integration | Present, optional | Full compile and live PacketEvents test pending |
| 8 | Violation and evidence engine | Present | JUnit and SQLite runtime tests pending |
| 9 | Detection framework and API | Present | Full Paper integration test pending |
| 10 | Combat I: KillAura, MultiAura, AimAssist, Aimbot | Deferred | Not implemented |
| 11 | Combat II: TriggerBot, AutoClicker, FastAttack, NoCooldown, NoSwing | AutoClicker only | AutoClicker experimental/review-only; others deferred |
| 12 | Combat III: Reach, Hitbox, InvalidInteract, WallHit, AutoBlock | Reach only | Reach heuristic/review-only; others deferred |
| 13 | Combat IV: Criticals, Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof | Deferred | Not implemented |
| 14 | Combat V: ProjectileAim, AutoTotem, AutoPotion | Deferred | Not implemented |
| 15 | Movement I: Fly, Speed, Timer, InvalidMovement, PositionSpoof | Packet Sanity only | Narrow packet sanity/review-only; others deferred |
| 16 | Movement II: Jesus, Spider, Step, HighJump, LongJump, BunnyHop, Strafe | Deferred | Not implemented |
| 17 | Movement III: NoFall, Phase, Noclip, AirJump, NoSlow, InventoryMove, ElytraFly, WaterWalk, Blink, RotationSpoof | Deferred | Not implemented |
| 18 | Vehicles, spear mechanics and freecam-related validation | Telemetry groundwork only | Detection deferred |
| 19 | Safe mitigation | Policy/config framework present | No automatic setbacks or action cancellation |
| 20 | Alerts and staff administration | Alerts, reports/evidence, command permissions present | Live command/permission testing pending |
| 21 | Punishment system | Configurable dispatcher present | Disabled by default; no default commands; live tests pending |
| 22 | Integrations and API | SQLite, Discord, PacketEvents and Bukkit service API present | Live integration tests pending |
| 23 | Detection validation | Smoke tests and unit-test sources present | Controlled client corpus/false-positive study not run |
| 24 | Performance and compatibility | Bounded data structures and CI workflow present | MSPT/heap/GC/load profiling not run |
| 25 | Final release | Alpha source archive prepared | Not a production release; Maven and live Paper release gates remain |

## Current concrete checks

Only three checks are registered in `CheckBootstrap`:

- `reach`
- `autoclicker`
- `packet-sanity`

All three are disabled by default. The remaining names in configuration files are scaffolding only and do not represent implemented checks.

## What is needed to close the project

1. Run `mvn --batch-mode -U clean verify` with JDK 21 and network access to the configured repositories.
2. Fix any compile or JUnit failures found by that build.
3. Start an isolated Paper 1.21.11 server and test lifecycle, reload, permissions, PacketEvents, SQLite and optional Discord.
4. Build repeatable legitimate-player and modified-client scenarios for each future detection check; record false positives and add regression tests.
5. Profile MSPT, allocation, heap and GC at realistic player load.
6. Only then implement and enable conservative mitigations and consider a production release.
