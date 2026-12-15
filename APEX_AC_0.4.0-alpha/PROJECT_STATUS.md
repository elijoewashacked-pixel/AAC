# APEX AC — Master Project Status

**Package:** 0.4.0-alpha source candidate  
**Target:** Paper 1.21.11, Java 21, 11 GB total server RAM allocation  
**Overall state:** Core architecture/admin/evidence foundation is present. The broad Phase 3 detection catalogue and all production verification are incomplete.

## Phase summary

| Phase | State | Notes |
|---|---|---|
| 1 — Foundation | Source complete; runtime acceptance pending | Four original batches are present in the normalized source. Full Maven build/live Paper test not run. |
| 2 — Detection Engine | Source implementation present; integration verification pending | Movement/combat/packet telemetry, violations/evidence, check framework and public API are present. |
| 3 — Detection Checks | Partial | Three concrete checks implemented; most planned checks are explicitly deferred. |
| 4 — Mitigation and Administration | Framework present; enforcement intentionally inactive | Alerts, optional Discord, SQLite, command dispatcher, public API. No automatic setbacks; punishment disabled by default. |
| 5 — Testing and Release | Partial; not production-signed | Pure-core smoke tests run; JUnit/Maven and live server/performance/false-positive tests remain. |

## Concrete checks in this package

1. `reach` — conservative server-confirmed-hit range heuristic; disabled by default.
2. `autoclicker` — experimental attack packet cadence heuristic; disabled by default; review-only.
3. `packet-sanity` — narrow malformed movement packet check; disabled by default; requires PacketEvents.

No other planned check is registered. See `docs/IMPLEMENTED_CHECKS.md` and `docs/DEFERRED_CHECKS.md`.

## Verified in this environment

- Pure Java core classes compiled with Java 21 and custom smoke harness executed successfully.
- Smoke coverage: movement history wrap/resize, impulse timing and future-tick rejection, teleport windows, combat history order, packet ring overrun/drain, violation accumulation/evidence count, signal bounds, registry saturation and null-safe API calls.
- Maven POM XML and all 13 resource YAML files parsed; 12 ConfigManager resource files and version references checked for consistency.
- Final ZIP structure/integrity checked when packaged.

## Not verified

- Maven `clean verify` and JUnit execution (Maven/dependency resolution unavailable in this environment).
- Full compilation against actual Paper/PacketEvents artifacts.
- Live Paper 1.21.11 startup, PacketEvents runtime, SQLite, Discord or reload/permission tests.
- MSPT/heap/GC/allocation profiling and false-positive validation on controlled clients.

## Release decision

This is an **alpha source package**, not a ready-to-install production JAR and not a fully featured anti-cheat. Do not enable detection checks or enforcement on a live production server until the Maven workflow, Paper runtime, and controlled false-positive tests pass.
