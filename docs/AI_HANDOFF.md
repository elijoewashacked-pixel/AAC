# APEX AC — AI Handoff (0.4.0-alpha)

Continue from the **current project ZIP** and preserve the `com.apexac` namespace. Do not use older `dev.apexac` foundation archives.

## Fixed targets

- Minecraft Java 1.21.11
- Paper API `1.21.11-R0.1-SNAPSHOT`
- Java 21
- Maven
- The user's server has 11 GB total RAM allocation; it is not a plugin memory target.

## Current state

- Phase 1 foundation source is present.
- Phase 2 Batches 5–9 source architecture is present: movement, combat, optional PacketEvents, violation/evidence, check manager and public API.
- Phase 3 is partial. Only `reach`, experimental `autoclicker`, and `packet-sanity` are concrete registered checks. Other planned detections are intentionally deferred and listed in `docs/DEFERRED_CHECKS.md`.
- Phase 4 admin/evidence/alert/storage/punishment infrastructure is present. Automatic mitigation is not wired; punishments are disabled and default command list is empty.
- Phase 5 checks are partial. Pure-core smoke tests were compiled/executed; Maven/JUnit, full Paper build, runtime and performance validation remain outstanding.

## Before changing code

1. Inspect the actual ZIP/project tree and current pom.xml.
2. Keep every claim tied to a file or executed test.
3. Do not invent Paper/PacketEvents API signatures. Verify against 1.21.11 docs/source.
4. Do not register fake checks or mark inert config flags as working.
5. Preserve bounded buffers, primary-thread Bukkit access and asynchronous I/O boundaries.
6. Do not enable punishment or automated setbacks by default.
7. Return complete files and exact paths; update PROJECT_STATUS.md and phase docs.

## Next required verification

Run `mvn --batch-mode -U clean verify` with Java 21 and actual network/dependency access. Then use an isolated Paper 1.21.11 test server to validate plugin lifecycle, PacketEvents, SQLite, commands/permissions, alerts, and false-positive cases. Do not mark production ready until Phase 5 release gates pass.

See `PROJECT_STATUS.md`, `PHASE2_STATUS.md`, `PHASE3_STATUS.md`, `PHASE4_STATUS.md`, `PHASE5_STATUS.md`, `docs/ARCHITECTURE.md`, and `docs/BUILD_AND_RELEASE.md`.
