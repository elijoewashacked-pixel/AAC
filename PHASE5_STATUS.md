# Phase 5 — Testing, Optimization and Release Status (0.5.9-alpha)

**Status: partial local validation only. Not production accepted.**

## Inherited 0.5.7 detection patch validation

- OpenJDK 21 compiled the dependency-free `MovementReviewRules`, `CheckSignal`, `AlertMessageFormatter`, `MovementStateSnapshot`, and `CombatAction` sources with `javac --release 21`.
- A Java harness passed 15 movement-rule assertions covering fall-reset gating, normal landing disarm, unique observed ticks, water-surface bounds, and item-use movement thresholds.
- A Java harness checked all 14 registered check IDs for non-empty plain-language alert titles/reasons and a sanitized console line containing the review-only warning.
- A Java compatibility harness passed 4 assertions for the legacy and new `CombatAction` constructors and the prior `MovementStateSnapshot` constructor shape.
- Static consistency checks for the prior 0.5.7 baseline confirmed 14 concrete `CheckBootstrap` registrations, matching POM/plugin descriptor version `0.5.9-alpha`, all explicit per-check switches default OFF, and all 13 YAML resources parse without duplicate keys.
- `pom.xml` parsed as XML. ZIP integrity was checked after packaging.

## 0.5.8 local flag-review validation (historical; before pre-broadcast gating)

- `javac --release 21` compiled the production `CheckSignal` and `FlagReviewEngine` classes; a local synthetic harness passed 15 assertions.
- The review harness covered: one-signal inconclusive results; corroboration using confidence values emitted by the current checks; single-behavior-family inconclusive results; high-ping/low-TPS suppression of a likely-genuine verdict; high-confidence malformed protocol observations on separate ticks; same-check/same-tick deduplication; stale-signal exclusion; missing-context behavior; contributing-check reporting; and player-evidence isolation.
- All 10 `FlagReviewEngineTest` methods were executed by a lightweight local reflection runner against minimal JUnit API stubs. This validates the test assertions and code paths, but it is not a replacement for Maven Surefire/JUnit execution.
- `ApexAssistant`, `FlagReviewEngine`, `CheckSignal`, and `ViolationPipeline` compiled with `javac --release 21` against temporary API stubs. This checks Java syntax and the exercised method contracts, not compatibility with the actual Paper/PaperEvents artifacts.
- `pom.xml` parsed as XML. All 13 packaged resource YAML files parsed with duplicate-key detection, the GitHub Actions workflow YAML also parsed, and the POM/plugin descriptor versions matched `0.5.8-alpha`.

## Inherited baseline checks

The 0.5.5/0.5.6 source had separate local smoke tests for alert routing, evidence caps, check dispatch, GUI/assistant stubs, and the runtime fault latch. Those results are historical baseline checks; this patch pass did not rerun every one of those integration harnesses against real Paper/PacketEvents dependencies.

## Not executed / outstanding

- `mvn --batch-mode -U clean verify` and JUnit: Maven is unavailable in this environment.
- Full compile against the actual Paper 1.21.11, Adventure, SQLite, JUnit, and PacketEvents 2.15.1 artifacts.
- Live Paper startup, PacketEvents callback reception, combat cooldown event ordering, movement event timing, GUI interactions, command permissions, console/staff/Discord delivery, reload and shutdown.
- SQLite persistence/restart/concurrency, Discord HTTP delivery, MSPT/CPU/heap/GC profiling, and controlled legitimate-player false-positive tests.
- Full positive/negative cheat scenarios for every planned check.

## Release decision

This is **source-only alpha**. Seventeen concrete checks are registered, all disabled by default. Several are narrow review heuristics rather than broad cheat detectors. General movement physics simulation, broad combat/aim models, vehicle/spear simulation and general movement setbacks are not implemented. Automated punishment is not appropriate until full build, live runtime, and legitimate-player testing pass. No system can be guaranteed false-positive-proof.

## 0.5.9-alpha automatic pre-broadcast review validation

- `javac --release 21` compiled `CheckSignal`, `FlagReviewEngine`, and the new `AutomaticFlagReviewer`.
- A local reflection runner executed all 10 inherited `FlagReviewEngineTest` methods and all 6 new `AutomaticFlagReviewerTest` methods: 16/16 passed.
- Scenarios covered: single-signal hold, repeated corroborated approval, high-ping/low-TPS suppression, review-history snapshot throttling, five-second broadcast retry spacing, delivered-alert deduplication, and the 1,024-player state cap.
- Alert formatters compiled. `AlertService` and `ViolationPipeline` compiled against temporary Bukkit/APEX API stubs; this validates Java syntax and expected method contracts only.
- Full Maven build, real Paper API compatibility, live alert delivery, real-player false-positive calibration, CPU/MSPT profiling, and controlled client testing remain outstanding.


## Current detection expansion — three new movement review checks

- Added concrete `airjump`, `spider`, and `inventorymove` implementations and registered them in `CheckBootstrap`; each corresponding `movement.yml` switch remains OFF by default.
- Added plain-language staff/console alert titles and reasons for all three; the local evidence reviewer has conservative reliability defaults for the new check IDs.
- Java 21 `javac --release 21` compiled the three new event-driven check classes against focused Bukkit type stubs and the project's actual `MovementStateSnapshot`, `CheckSignal`, and check contracts. This is not a Paper artifact compile.
- Executed five deterministic `MovementDetectorRulesTest` methods; all passed.
- Executed positive event-handler smoke fixtures for all three checks; each emitted exactly one expected review signal.
- Executed negative controls for continued normal ascent, tracked impulse exclusion, absence of adjacent wall, and a closed/default crafting inventory; all passed.
- Parsed all bundled YAML resources and the POM; confirmed the three config entries exist and remain OFF, and verified 17 `CheckBootstrap` registrations plus alert mappings.
- Full Maven/JUnit with actual dependencies, live Paper 1.21.11 event behavior, plugin GUI compatibility, and real-client false-positive testing remain outstanding.
