# Phase 5 — Testing, Optimization and Release Status

**Status: static/core checks performed; production verification incomplete.**

## 0.5.2-alpha additions

- Added four JUnit tests for alert rate limiting, cooldown, per-minute cap, player isolation/cleanup and bounded memory.
- Full Maven/JUnit execution is still pending because Maven is not installed in the current build environment.

## Completed in this environment

- Java 21 compilation of pure Java core and registry classes.
- Executed a custom core smoke harness for movement ring bounds/resize, impulse timing/future-tick rejection, teleport windows, combat ring ordering, packet ring overflow/draining, violation/evidence accumulation, signal bounds, registry saturation and null safety.
- XML parsing of the Maven POM.
- YAML parsing of all 13 bundled YAML resources (12 config files plus plugin.yml).
- Consistency checks for ConfigManager resources, plugin main class/version and CI artifact version.
- ZIP integrity check on the final source archive.
- Added JUnit test sources for player sessions, registry, movement, combat, packet tracker and violation engine.
- Added GitHub Actions workflow running `mvn clean verify` on Java 21.

## 0.5.2-alpha source changes being evaluated

- Added the `/apexac customize` GUI source and permission wiring.
- Added rollback-aware staged saving for grouped boolean settings.
- Added regression fixtures for swing correlation, multi-target burst windows, and movement packet-rate windows.
- Tightened AutoClicker activation so the Packet module must be enabled as well as PacketEvents.
- These additions have not yet passed a Maven build or live Paper test in this environment.

## Not executed

- Maven `clean verify` and JUnit: Maven is not installed and outbound DNS/dependency resolution is unavailable in this environment.
- Full compile against actual Paper 1.21.11 and PacketEvents artifacts.
- Live Paper 1.21.11 startup, shutdown, reload, permissions or plugin-conflict testing.
- PacketEvents on a live 1.21.11 server.
- SQLite concurrency/restart/retention runtime tests.
- Discord webhook delivery test.
- MSPT, CPU, allocation, heap/GC and concurrent player benchmarks.
- Controlled false-positive study across movement/combat/vehicle scenarios.

## Release decision

The project is packaged as **0.5.2-alpha source**, not a production JAR. It is not approved for automatic enforcement. Do not call Phase 5 complete until the Maven workflow passes and live-server/performance/false-positive testing has been recorded.
