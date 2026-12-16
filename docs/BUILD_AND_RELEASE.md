# Build, Test and Release Procedure

## Required local toolchain

- JDK 21.
- Maven 3.9 or newer.
- Network access to the repositories in `pom.xml`.
- Separate Paper 1.21.11 test server.
- Do not install a separate PacketEvents plugin; APEX AC embeds PacketEvents 2.15.1.

## Build

```bash
mvn --batch-mode -U clean verify
```

Expected output artifact:

```text
target/apex-ac-0.5.9-alpha.jar
```

The JAR should include SQLite JDBC, PacketEvents 2.15.1 and the project's classes/resources. Paper API remains provided; PacketEvents packages are shaded and relocated into APEX AC.

## CI

The GitHub Actions workflow uses Temurin Java 21 and executes `mvn --batch-mode --no-transfer-progress -U clean verify`. A CI artifact is uploaded only if Maven succeeds.

## Isolated server test checklist

- Fresh Paper 1.21.11 server with no standalone PacketEvents JAR: APEX initializes its bundled PacketEvents instance and starts packet draining.
- If a separate PacketEvents JAR is present, APEX logs an explicit conflict warning and keeps the packet adapter disabled; remove the standalone JAR and restart.
- Verify all 13 bundled YAML resource files load without warning. Confirm automatic review reports HELD for isolated/lag-confounded signals and only permits staff/Discord delivery after a LIKELY_GENUINE result.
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

Do not mark a production release until Maven/JUnit passes, the actual Paper runtime starts cleanly, bundled PacketEvents integration is verified, storage/alerts are exercised, false-positive tests are documented, and MSPT/heap/GC behavior is profiled under representative load.
