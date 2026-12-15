# APEX AC — AI Handoff (0.5.2-alpha work-in-progress)

Continue from the **current project ZIP** and preserve the `com.apexac` namespace. Do not use older `dev.apexac` foundation archives.

## Fixed targets

- Minecraft Java 1.21.11
- Paper API `1.21.11-R0.1-SNAPSHOT`
- Java 21
- Maven
- The user's server has 11 GB total RAM allocation; it is not a plugin memory target.

## 0.5.2-alpha alert work

- Staff alerts default to enabled on fresh installs; detection checks still default to disabled until explicitly enabled through `/apexac customize` or YAML.
- `/apexac alerts status|on|off|test` was added. `on`/`off` persists to `alerts.yml`.
- Alert rate limiting is bounded to 2,048 tracked player UUIDs and has unit tests.
- Config updates use a temporary file and atomic replacement where supported, reverting the in-memory setting if persistence fails.
- Discord delivery reports invalid webhook settings and non-2xx/transport failures without logging the webhook URL.
- Bukkit service registrations are removed during shutdown.
- These changes have not yet been run through Maven or a live Paper server.

## Current state

- Phase 1 foundation source is present.
- Phase 2 Batches 5–9 source architecture is present: movement, combat, optional PacketEvents, violation/evidence, check manager and public API.
- Phase 3 is partial. Seven concrete checks are registered: `reach`, experimental `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, and `timer`. Other planned detections are intentionally deferred and listed in `docs/DEFERRED_CHECKS.md`.
- Phase 4 admin/evidence/alert/storage/punishment infrastructure is present. `/apexac customize` now opens a paginated GUI for all configured check entries; only the seven registered checks are interactive. Automatic mitigation is not wired; punishments are disabled and default command list is empty.
- Phase 5 checks are partial. Pure-core smoke tests were compiled/executed; Maven/JUnit, full Paper/PacketEvents build, live runtime, false-positive and performance validation remain outstanding.

## Before changing code

1. Inspect the actual ZIP/project tree and current pom.xml.
2. Keep every claim tied to a file or executed test.
3. Do not invent Paper/PacketEvents API signatures. Verify against 1.21.11 docs/source.
4. Do not register fake checks or mark inert config flags as working.
5. Preserve bounded buffers, primary-thread Bukkit access and asynchronous I/O boundaries.
6. Do not enable punishment or automated setbacks by default.
7. Return complete files and exact paths; update PROJECT_STATUS.md and phase docs.

## 0.5.2-alpha source changes

- Added `CustomizeMenu` GUI, `apexac.customize` permission, command/tab completion, module toggles and concrete-check toggles. Permission is rechecked on inventory clicks/drags. Inventory open/close transitions are scheduled on the next tick and verify the same menu is still open. The GUI currently toggles activation only; it does not expose numeric thresholds.
- Added grouped configuration persistence with staged files and rollback backups.
- AutoClicker requires both the Combat and Packet modules plus a working PacketEvents bridge.
- Added regression test sources for swing correlation, multi-target burst and movement-packet-rate windows.
- Local Java 21 pure-core simulation has been run and passed the cases in `docs/LOCAL_SIMULATION_REPORT.md`. Maven/JUnit and full dependency compilation were not run because Maven and dependency network access are unavailable in this environment.

## Next required verification

Run `mvn --batch-mode -U clean verify` with Java 21 and actual network/dependency access. Then use an isolated Paper 1.21.11 test server to validate plugin lifecycle, PacketEvents, SQLite, commands/permissions, alerts, and false-positive cases. Do not mark production ready until Phase 5 release gates pass.

See `PROJECT_STATUS.md`, `PHASE2_STATUS.md`, `PHASE3_STATUS.md`, `PHASE4_STATUS.md`, `PHASE5_STATUS.md`, `docs/ARCHITECTURE.md`, and `docs/BUILD_AND_RELEASE.md`.


## Phase 3 latest changes

- Added `noswing`, `multiaura`, `wallhit`, and `timer`.
- Reach no longer uses `Player#getPing()` as a latency/anti-cheat allowance.
- Corrected plugin internal name to `APEXAC` (plugin names cannot contain spaces).
- Client ESP is not directly observable server-side; TriggerBot timing must not be treated as proof from raw CPS. See `docs/PHASE3_OBSERVABILITY.md`.
