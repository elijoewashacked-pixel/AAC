# APEX AC — 0.4.0-alpha

APEX AC is a review-first Minecraft Java anti-cheat project targeting **Paper 1.21.11** and **Java 21**. This archive contains the foundation, telemetry, optional packet integration, violation/evidence pipeline, administrative tools, and a small set of conservative checks.

> **Status: alpha source release candidate, not a production-ready full-coverage anti-cheat.** Three concrete checks are implemented. Most planned combat, movement, vehicle, spear, and freecam checks remain explicitly deferred; their configuration switches are disabled and do not imply functionality.

## Requirements

- Minecraft Java Edition 1.21.11.
- Paper 1.21.11.
- Java 21 runtime; JDK 21 and Maven 3.9+ to build.
- PacketEvents 2.11.1 or a later compatible PacketEvents release for packet-dependent checks. PacketEvents is optional for plugin startup; without it, packet telemetry/checks are unavailable.
- Network access to PaperMC, CodeMC, and Maven Central during the build.

The server has an **11 GB total RAM allocation**. That is not a plugin memory target. APEX AC uses bounded per-player histories and a bounded SQLite queue and should leave the majority of server resources to Paper, worlds, chunks, and other plugins.

## Implemented functionality

### Telemetry and tracking

- Bounded player position/rotation history.
- Movement snapshots with world identity, velocity, player state, environment hints, teleport markers, and external motion markers.
- Combat event history for swings, interactions, confirmed hits, projectile launches, item consumption, and hotbar changes.
- Optional PacketEvents capture for client movement and entity interaction/attack packets. Packet callbacks copy primitive observations only; Bukkit work is drained on the primary thread.
- Fixed-size rings and disconnect/shutdown cleanup.

### Detection checks actually implemented

| Check | Category | Notes |
|---|---|---|
| `reach` | Combat | Conservative server-confirmed-hit distance heuristic. Excludes projectile, vehicle, and spear cases; not a full lag-compensated reach simulator. |
| `autoclicker` | Combat | Experimental high-rate packet cadence heuristic. Review evidence only; not proof of automation. Requires PacketEvents. |
| `packet-sanity` | Packet/movement | Checks non-finite and out-of-range movement packet values and invalid pitch values. Requires PacketEvents. |

All three checks are **disabled by default**. They never cancel attacks or packets and do not directly punish players.

### Review and administration

- Bounded violation scores with configurable half-life and bounded recent signals.
- In-memory evidence plus asynchronous SQLite persistence (single writer, bounded queue, retention cleanup).
- Staff alerts with per-player cooldown and per-minute limits.
- Optional asynchronous Discord webhook alerts. Webhook URLs are restricted to Discord HTTPS webhook endpoints; alerts explicitly disable `@everyone`/role mentions.
- Configurable punishment command dispatcher, disabled by default, requiring confidence, total VL, and multiple distinct checks unless configured otherwise. Default command list is empty.
- Public Bukkit service API (`ApexAcAPI`) for check registration, custom signal submission, and telemetry/evidence snapshots.
- Admin commands and permission nodes.

## Build

From the directory containing `pom.xml`:

```bash
mvn --batch-mode -U clean verify
```

The expected shaded plugin JAR is `target/apex-ac-0.4.0-alpha.jar`. Paper API and PacketEvents are `provided`; SQLite JDBC is shaded into the plugin. GitHub Actions runs `mvn clean verify` on pushes and pull requests and uploads the JAR if the build passes.

## Install and first boot

1. Build the JAR using JDK 21 and Maven.
2. Back up the server and test on a separate Paper 1.21.11 instance first.
3. Install `apex-ac-0.4.0-alpha.jar` in `plugins/`.
4. For packet-dependent telemetry/checks, also install a PacketEvents build compatible with Minecraft 1.21.11.
5. Start the test server and review the console. Confirm SQLite initialization and whether PacketEvents was detected.
6. Review `plugins/APEX AC/` configuration files. Back up this directory before upgrading.

Do not enable checks until you've reviewed their limitations and tested them on a replica server.

## Enabling the currently implemented checks

Checks have layered master switches. All relevant switches must be true.

**Reach and AutoClicker** require:

- `checks.yml`: `modules.combat.enabled: true`
- `combat.yml`: `enabled: true`
- `combat.yml`: `checks.reach.enabled: true` and/or `checks.autoclicker.enabled: true`

AutoClicker additionally requires PacketEvents to be installed and active.

**Packet Sanity** requires:

- `checks.yml`: `modules.movement.enabled: true`
- `checks.yml`: `modules.packets.enabled: true`
- `movement.yml`: `enabled: true`
- `movement.yml`: `checks.packet-sanity.enabled: true`
- PacketEvents installed and active.

The other listed check keys are placeholders for future checks and do not register or activate detection logic. Debug file/logging sub-options not described as active are also reserved scaffolding.

## Commands and permissions

`/apexac <info|reload|debug|checks|evidence|alerts>`

| Command | Permission | Purpose |
|---|---|---|
| `/apexac info` | `apexac.info` | Plugin, server, Java, dependency, and runtime diagnostics. |
| `/apexac reload` | `apexac.reload` | Transactionally reloads the 12 YAML files and applies history/check/violation settings. Database and PacketEvents startup changes require a restart. |
| `/apexac debug <on\|off>` | `apexac.debug` | Toggles in-memory diagnostic state; it does not rewrite `debug.yml`. |
| `/apexac checks` | `apexac.checks` | Lists registered concrete checks and enabled state. |
| `/apexac evidence <online-player> [limit]` | `apexac.evidence` | Shows recent in-memory evidence for an online player (1–20 entries). |
| `/apexac report <online-player> [limit]` | `apexac.report` | Evidence-report alias. |
| `/apexac alerts` | `apexac.alerts` | Shows staff/Discord alert configuration state. |

`apexac.admin` inherits all administrative child permissions. `apexac.exempt` exempts a player from the future punishment dispatcher. Commands support separately granted child permissions too.

## Configuration files

| File | Purpose |
|---|---|
| `config.yml` | General settings, history capacity, violation score half-life. |
| `checks.yml` | Master switches for combat, movement, vehicles, and packet modules. |
| `combat.yml` | Combat module and individual combat-check switches. |
| `movement.yml` | Movement module and individual movement-check switches. |
| `vehicles.yml` | Vehicle check scaffold; no vehicle detection is implemented. |
| `mitigation.yml` | Review/mitigation policy scaffold; no automatic setbacks or cancellations are applied. |
| `punishments.yml` | Enforcement policy and command templates; disabled by default, with no default commands. |
| `alerts.yml` | Staff alert settings and rate limits; disabled by default. |
| `messages.yml` | Command prefix/messages; legacy `&` colors are translated. |
| `database.yml` | SQLite file, bounded write queue, WAL/busy timeout and retention. |
| `integrations.yml` | PacketEvents and Discord webhook settings. |
| `debug.yml` | Debug enable flag; granular console/file/packet/movement/combat logging fields are reserved scaffolding and are not yet wired. |

A reload loads all 12 YAML files into a new configuration snapshot. If any file is missing or invalid, the reload fails and the previous snapshot is retained. Existing files are not silently overwritten.

## Developer API

APEX AC registers `com.apexac.api.ApexAcAPI` with Bukkit's `ServicesManager` at normal priority. Another plugin can obtain it with:

```java
ApexAcAPI api = Bukkit.getServicesManager().load(ApexAcAPI.class);
```

The API exposes immutable check descriptors, bounded movement/combat history snapshots, violation snapshots, and recent in-memory evidence. Custom `DetectionCheck` implementations can be registered on the primary server thread. Use `api.submitSignal(CheckSignal)` to send a signal through APEX AC's review/evidence pipeline; the pipeline schedules onto the primary thread when needed. Avoid using the API to implement unverified checks or direct punishments.

## Safety and correctness limits

- This alpha does **not** include a full client movement simulator, lag-compensated combat simulator, or validated packet timing model.
- `Player.isOnGround()` is stored only as a client-reported/untrusted flag. Do not use it alone as authoritative ground truth. Paper documents it as deprecated, client-controlled, and unreliable. See the [Paper 1.21.11 Player API](https://javadocs.papermc.io/paper/1.21.11/org/bukkit/entity/Player.html).
- `PlayerMoveEvent` state fields may not be a perfectly synchronized post-move physics snapshot. They are telemetry, not proof of cheating.
- The Reach check is heuristic and not a full rewind/target-history model. It remains disabled by default.
- AutoClicker cadence is a weak statistical signal and can be affected by packet jitter, input hardware, and server scheduling. It remains disabled by default and is review-only.
- Packet Sanity validates a narrow set of malformed values. It is not a general movement anti-cheat.
- No KillAura, AimAssist, Aimbot, TriggerBot, Criticals, NoSwing, Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof, Fly, Speed, Timer, NoFall, Phase, vehicle, spear, or freecam check is implemented in this alpha.
- The server cannot directly read a modified client's private freecam camera coordinates. Any future freecam-related logic must validate server-observable interactions only.
- Spear Jab/Charge/Lunge and mounted spear combat require separate verified models; the current Reach check excludes spear items.
- Mitigation policy is currently non-operative. There are no automatic setbacks or interaction cancellations.
- Punishments are disabled by default, have no default commands, and are not recommended for production until controlled validation is complete.
- SQLite persistence and Discord delivery have not been tested against a live Paper server in this environment.

## Verification status for this archive

- Java 21 pure-core compilation and smoke tests: **passed** for movement history, combat ring history, packet ring sequencing/overflow, and violation/evidence state.
- POM XML and YAML resource parsing: checked locally during packaging.
- JUnit test sources: added, but not executed.
- Full Maven `clean verify`: **not run** because Maven and downloaded Paper/PacketEvents/JUnit artifacts are unavailable in the build environment.
- Live Paper 1.21.11 startup, PacketEvents integration, SQLite runtime, Discord delivery, MSPT/GC profiling, false-positive study: **not run**.

Treat this as an **alpha source package**. The 25-batch source/acceptance breakdown is in `docs/PHASE_COMPLETION_MATRIX.md`. Run the included GitHub Actions build and then test on an isolated Paper 1.21.11 server before any production use.
