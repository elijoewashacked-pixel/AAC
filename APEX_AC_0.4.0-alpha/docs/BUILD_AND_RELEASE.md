# Build, Test and Release Procedure

## Required local toolchain

- JDK 21.
- Maven 3.9 or newer.
- Network access to the repositories in `pom.xml`.
- Separate Paper 1.21.11 test server.
- PacketEvents compatible with Minecraft 1.21.11 for packet tests.

## Build

```bash
mvn --batch-mode -U clean verify
```

Expected output artifact:

```text
target/apex-ac-0.4.0-alpha.jar
```

The JAR should include SQLite JDBC and the project's classes/resources. Paper API and PacketEvents remain provided by the server/plugin dependency and should not be shaded into APEX AC.

## CI

The GitHub Actions workflow uses Temurin Java 21 and executes `mvn --batch-mode --no-transfer-progress -U clean verify`. A CI artifact is uploaded only if Maven succeeds.

## Isolated server test checklist

- Fresh server startup with no PacketEvents installed: APEX AC enables without packet-dependent functionality; console reports PacketEvents unavailable.
- Startup with PacketEvents compatible build: bridge registers and starts packet draining.
- Verify 12 config files are created and YAML loads without warning.
- `/apexac info`, `checks`, `alerts`, and `evidence` permission behavior.
- Test `/apexac reload` with valid and deliberately malformed YAML; malformed reload must retain prior in-memory snapshot.
- Verify join, move, teleport, world change, knockback, velocity, quit and reconnect cleanup.
- Verify SQLite initialization, evidence insert, retention cleanup, clean disable and restart.
- Verify Discord webhook only on a private test channel and that allowed_mentions suppresses pings.
- Enable one check at a time on test accounts. Keep punishment disabled.

## False-positive validation

For each check, build a controlled corpus of legitimate scenarios before enabling it:
- Variable latency/jitter and packet burst delivery.
- Low TPS/MSPT spikes.
- Knockback, explosions, teleport, respawn and world changes.
- Slabs, stairs, fences, walls, glass, water, lava, honey, slime, ice and other collision/environment states.
- Effects, attributes, sprint/sneak/swim/glide/riptide, vehicles/mounts and weapon-specific mechanics.
- Player quit/rejoin churn and high player count.

Record false flags per scenario and add a regression test for every discovered cause. Never auto-punish from a single signal.

## Release gate

Do not mark a production release until Maven/JUnit passes, the actual Paper runtime starts cleanly, optional PacketEvents integration is verified, storage/alerts are exercised, false-positive tests are documented, and MSPT/heap/GC behavior is profiled under representative load.
