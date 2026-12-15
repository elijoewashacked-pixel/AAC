# APEX AC — 0.5.5-alpha

## Configure detection in-game

Use `/apexac customize` to open the paginated check configuration GUI. The GUI lists every check key present in the bundled combat, movement, and vehicle configuration files. Green/red dyes toggle settings for concrete registered checks; enabling one also enables its parent module. Barriers identify planned checks that do not have detection code and cannot be enabled. Use the category buttons to pause/resume the Combat, Movement, or Packet master modules without clearing individual check settings. Vehicle detection is shown as read-only because no vehicle detector is registered. A check can be configured ON but still show `Currently running: NO` when its parent module is paused or a required dependency (PacketEvents) is unavailable. The GUI toggles check/module switches; it does not expose numeric threshold tuning yet.

Nine concrete checks are currently registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, `timer`, `speed`, and `fly`. The POM configures PacketEvents 2.15.1 to be bundled and relocated into the built APEX AC JAR; the JAR itself still requires a successful Maven build. Detection remains evidence/review-only. An optional packet guard can cancel only clearly malformed movement packets when explicitly enabled; general movement physics setbacks are not implemented.

APEX AC is a review-first Minecraft Java anti-cheat project targeting **Paper 1.21.11** and **Java 21**. This archive contains the foundation, telemetry, optional packet integration, violation/evidence pipeline, administrative tools, and a small set of conservative checks.

> **Status: alpha source release candidate, not a production-ready full-coverage anti-cheat.** Nine concrete, review-only checks are registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, `timer`, `speed`, and `fly`. Most planned combat, movement, vehicle, spear, and freecam checks remain explicitly deferred; their configuration switches are disabled and do not imply functionality.

## Requirements

- Minecraft Java Edition 1.21.11.
- Paper 1.21.11.
- Java 21 runtime; JDK 21 and Maven 3.9+ to build.
- The Maven build is configured to bundle and relocate PacketEvents 2.15.1 into the resulting APEX AC JAR. After a successful build, do not install a separate PacketEvents plugin alongside it.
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
| `autoclicker` | Combat | Experimental high-rate packet cadence heuristic. Review evidence only; not proof of automation. Requires the bundled PacketEvents bridge. |
| `packet-sanity` | Packet/movement | Checks non-finite and out-of-range movement packet values and invalid pitch values. Requires the bundled PacketEvents bridge. |
| `noswing` | Combat | Correlates accepted direct PvP hits with server-observed arm-swing events; review-only. |
| `multiaura` | Combat | Corroborative burst of accepted hits on several distinct players in a short server-tick window; excludes common area-hit cases. |
| `wallhit` | Combat | Repeated direct-hit/view-ray correlation with a precise block ray trace finding an obstruction first; review-only and conservative. |
| `timer` | Movement/packets | Experimental sustained active movement-packet arrival-rate heuristic. Requires the bundled packet bridge. |
| `speed` | Movement | Preliminary 20-tick horizontal travel heuristic with environmental exclusions; review-only. |
| `fly` | Movement | Preliminary sustained airborne rise/hover heuristic with conservative exclusions; review-only. |

All nine registered checks are **disabled by default**. They never cancel attacks or packets and do not directly punish players.

### Review and administration

- Bounded violation scores with configurable half-life and bounded recent signals.
- In-memory evidence plus asynchronous SQLite persistence (single writer, bounded queue, retention cleanup).
- Staff and console alerts are enabled by default on new installs. Each alert uses plain language and says it is not proof. Console, staff and Discord delivery have independent switches/rate limits, so a staff chat cooldown cannot suppress console or Discord notifications. Use `/apexac alerts console on|off`, `/apexac alerts status`, and `/apexac alerts test`.
- Optional asynchronous Discord webhook alerts. Webhook URLs are restricted to Discord HTTPS webhook endpoints; alerts explicitly disable `@everyone`/role mentions.
- Configurable punishment command dispatcher, disabled by default, requiring confidence, total VL, and multiple distinct checks unless configured otherwise. Default command list is empty.
- Public Bukkit service API (`ApexAcAPI`) for check registration, custom signal submission, and telemetry/evidence snapshots.
- Admin commands and permission nodes. `/apexac customize` rechecks its permission on inventory interactions and shows configured versus currently running check state. Each check declares which event types it consumes, so `/apexac checks` reports relevant dispatch counts rather than no-op callbacks.
- `/apexac ai <question>` opens a local, evidence-grounded assistant for questions such as `what did you observe?`, `why was PlayerName flagged?`, `which checks are active?`, and `explain reach`. It explains recorded observations and is not a remote generative AI.

## Build

From the directory containing `pom.xml`:

```bash
mvn --batch-mode -U clean verify
```

The expected shaded plugin JAR is `target/apex-ac-0.5.5-alpha.jar`. Paper API is `provided`; the POM configures PacketEvents 2.15.1 and SQLite JDBC for shading. PacketEvents packages are configured for relocation and its lifecycle is managed by APEX AC. The output JAR still needs a successful Maven build and inspection. A standalone PacketEvents plugin must not be installed alongside the bundled copy. GitHub Actions runs `mvn clean verify` on pushes and pull requests and uploads the JAR if the build passes.

## Install and first boot

1. Build the JAR using JDK 21 and Maven.
2. Back up the server and test on a separate Paper 1.21.11 instance first.
3. Install `apex-ac-0.5.5-alpha.jar` in `plugins/`. Remove any standalone PacketEvents JAR; APEX AC bundles its own copy.
4. Start the test server and review the console. Confirm SQLite initialization and the `Bundled PacketEvents initialized` / adapter-connected messages.
5. Review `plugins/APEXAC/` configuration files. Back up this directory before upgrading.

Do not enable checks until you've reviewed their limitations and tested them on a replica server.

## Enabling the currently implemented checks

Checks have layered master switches. All relevant switches must be true.

**Reach, AutoClicker, NoSwing, MultiAura, and WallHit** require:

- `checks.yml`: `modules.combat.enabled: true`
- `combat.yml`: `enabled: true`
- `combat.yml`: enable the individual switches for the desired checks: `checks.reach.enabled`, `checks.autoclicker.enabled`, `checks.noswing.enabled`, `checks.multiaura.enabled`, and/or `checks.wallhit.enabled`

AutoClicker additionally requires the bundled PacketEvents bridge to be initialized. NoSwing, MultiAura, and WallHit use Bukkit/Paper events and do not require PacketEvents.

**Packet Sanity and Timer** require:

- `checks.yml`: `modules.movement.enabled: true`
- `checks.yml`: `modules.packets.enabled: true`
- `movement.yml`: `enabled: true`
- `movement.yml`: enable `checks.packet-sanity.enabled: true` and/or `checks.timer.enabled: true`
- The bundled PacketEvents bridge is initialized and connected.

**Speed and Fly** require:

- `checks.yml`: `modules.movement.enabled: true`
- `movement.yml`: `enabled: true`
- `movement.yml`: set `checks.speed.enabled: true` and/or `checks.fly.enabled: true`

Speed and Fly are preliminary review heuristics, not a full movement simulator. They do not cancel movement or apply setbacks. The remaining listed check keys are placeholders for future checks and do not register or activate detection logic. `checks.noswing`, `checks.multiaura`, and `checks.wallhit` are in `combat.yml`; `checks.timer`, `checks.speed`, and `checks.fly` are in `movement.yml`. Debug file/logging sub-options not described as active are also reserved scaffolding.

## Commands and permissions

`/apexac <info|reload|debug|checks|evidence|report|alerts|customize|ai|mitigation>`

| Command | Permission | Purpose |
|---|---|---|
| `/apexac info` | `apexac.info` | Plugin, server, Java, dependency, and runtime diagnostics. |
| `/apexac reload` | `apexac.reload` | Transactionally reloads the 12 YAML files and applies history/check/violation settings. Database and PacketEvents startup changes require a restart. |
| `/apexac debug <on\|off>` | `apexac.debug` | Toggles in-memory diagnostic state; it does not rewrite `debug.yml`. |
| `/apexac checks` | `apexac.checks` | Lists registered concrete checks and enabled state. |
| `/apexac evidence <online-player> [limit]` | `apexac.evidence` | Shows recent in-memory evidence for an online player (1–20 entries). |
| `/apexac report <online-player> [limit]` | `apexac.report` | Evidence-report alias. |
| `/apexac alerts status` | `apexac.alerts` | Shows staff, console, Discord alert state and online staff recipient count. |
| `/apexac alerts on` / `off` | `apexac.alerts` | Enables/disables in-game staff alerts and saves the setting to `alerts.yml`. |
| `/apexac alerts console on` / `off` | `apexac.alerts` | Enables/disables plain-text console detection alerts. |
| `/apexac alerts test` | `apexac.alerts` | Writes a console test line and sends a test message to online players with the configured staff permission. |
| `/apexac customize [search]` | `apexac.customize` | Opens the paginated, searchable GUI. Category filters and sorting are available; only the nine implemented checks can be toggled. |
| `/apexac ai <question>` | `apexac.assistant` | Asks the local evidence analyst about recorded alerts, a player's observations, enabled checks, or mitigation status. This is deterministic and local, not a cloud generative AI. |
| `/apexac mitigation status` | `apexac.mitigation` | Shows the active mitigation state and PacketEvents connection. |
| `/apexac mitigation packet-validation on|off` | `apexac.mitigation` | Enables/disables cancellation of clearly malformed movement packet values. Requires the bundled PacketEvents bridge; off by default. |

`apexac.admin` inherits all administrative child permissions. `apexac.exempt` exempts a player from the future punishment dispatcher. Commands support separately granted child permissions too.

## Configuration files

| File | Purpose |
|---|---|
| `config.yml` | General settings, history capacity, violation score half-life. |
| `checks.yml` | Master switches for combat, movement, vehicles, and packet modules. |
| `combat.yml` | Combat module and individual combat-check switches. |
| `movement.yml` | Movement module and individual movement-check switches. |
| `vehicles.yml` | Vehicle check scaffold; no vehicle detection is implemented. |
| `mitigation.yml` | Review policy and optional strict malformed movement-packet cancellation; no movement setbacks are applied. |
| `punishments.yml` | Enforcement policy and command templates; disabled by default, with no default commands. |
| `alerts.yml` | Independent staff and console alert settings/rate limits; both enabled by default on new installations. |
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

The API exposes immutable check descriptors, bounded movement/combat history snapshots, violation snapshots, and recent in-memory evidence. Custom `DetectionCheck` implementations can be registered on the primary server thread. Such checks must override the relevant `handlesSwing()`, `handlesConfirmedHit()`, and/or `handlesPacket()` capability method; the defaults are `false`, so undeclared callbacks are not dispatched. Use `api.submitSignal(CheckSignal)` to send a signal through APEX AC's review/evidence pipeline; the pipeline schedules onto the primary thread when needed. Avoid using the API to implement unverified checks or direct punishments.

## Safety and correctness limits

- This alpha does **not** include a full client movement simulator, lag-compensated combat simulator, or validated packet timing model.
- `Player.isOnGround()` is stored only as a client-reported/untrusted flag. Do not use it alone as authoritative ground truth. Paper documents it as deprecated, client-controlled, and unreliable. See the [Paper 1.21.11 Player API](https://javadocs.papermc.io/paper/1.21.11/org/bukkit/entity/Player.html).
- `PlayerMoveEvent` state fields may not be a perfectly synchronized post-move physics snapshot. They are telemetry, not proof of cheating.
- The Reach check is heuristic and not a full rewind/target-history model. It remains disabled by default.
- AutoClicker cadence is a weak statistical signal and can be affected by packet jitter, input hardware, and server scheduling. It remains disabled by default and is review-only.
- Packet Sanity validates a narrow set of malformed values. It is not a general movement anti-cheat.
- No KillAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, AutoBlock, Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof, Fly, Speed, NoFall, Phase, vehicle, spear, or freecam check is implemented in this alpha. NoSwing, MultiAura, WallHit and Timer are implemented as narrow review signals; they are not broad coverage checks.
- The server cannot directly read a modified client's private freecam camera coordinates. Any future freecam-related logic must validate server-observable interactions only.
- Spear Jab/Charge/Lunge and mounted spear combat require separate verified models; the current Reach check excludes spear items.
- Mitigation is narrow: with `/apexac mitigation packet-validation on`, PacketEvents can cancel movement packets with non-finite or clearly out-of-range protocol position/rotation values. This is separate from the detection checks. No movement physics setbacks or general interaction cancellation are implemented.
- Punishments are disabled by default, have no default commands, and are not recommended for production until controlled validation is complete.
- SQLite persistence and Discord delivery have not been tested against a live Paper server in this environment.

## Verification status for this archive

- Java 21 pure-core compilation and smoke tests: **passed** for movement history, combat ring history, packet ring sequencing/overflow, and violation/evidence state.
- POM XML and YAML resource parsing: checked locally during packaging.
- JUnit test sources: added, but not executed.
- Full Maven `clean verify`: **not run** because Maven and downloaded Paper/PacketEvents/JUnit artifacts are unavailable in the build environment.
- Live Paper 1.21.11 startup, PacketEvents integration, SQLite runtime, Discord delivery, MSPT/GC profiling, false-positive study: **not run**.

Treat this as an **alpha source package**. The 25-batch source/acceptance breakdown is in `docs/PHASE_COMPLETION_MATRIX.md`. Run the included GitHub Actions build and then test on an isolated Paper 1.21.11 server before any production use.


## Phase 3 implementation status

This release registers nine concrete review-oriented checks: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, `timer`, `speed`, and `fly`. They are all disabled by default. The remaining roadmap checks are explicitly deferred; no placeholder check is advertised as functional. `wallhit` uses Paper ray tracing against precise collision shapes and is still a corroborative signal, not a punishment basis.

Paper documents that `Player#getPing()` is an application-layer estimate and must not be used for anti-cheat decisions. Reach therefore does not use it as a latency allowance. See `docs/PHASE3_OBSERVABILITY.md` for the limits of ESP/TriggerBot observability, modern combat timing, and test design.

## 0.5.5-alpha additions

- Plain-language alerts by default. Set `detailed-messages: true` in `alerts.yml` to include confidence, VL, optional ping/TPS, and raw evidence detail. Ping is display-only; Paper explicitly says `Player#getPing()` is not a suitable anti-cheat measurement.
- `/apexac customize [search]` opens a search/filter/sort browser. Sort modes are Name A-Z, Actually enabled first, and Category; the category filters and page controls are included. The emerald bulk-enables concrete registered checks only.
- `/apexac ai <question>` asks a local evidence analyst. Examples: `what did you observe?`, `why was PlayerName flagged?`, `which checks are active?`, and `explain reach`. It summarizes real APEX records and does not upload server/player data; it is not a cloud generative model.
- `/apexac mitigation status` reports mitigation. `/apexac mitigation packet-validation on|off` optionally cancels only clearly malformed movement packet values and requires the bundled PacketEvents bridge.
- `/apexac checks` reports event-dispatch counts, per-check signal totals, internal errors and the total signal count.
- Recent global signal history and the check registry now have explicit player/signal bounds; the assistant feed continues recording globally even when the per-player score table is full.

Movement setbacks are not implemented: this source does not include a validated 1.21.11 physics simulator. Do not enable or advertise them. No zero-false-positive guarantee is possible; the build remains review-first and is not production-ready.


## 0.5.5-alpha changes

- Configured PacketEvents 2.15.1 compile dependency, Shade relocations and lifecycle (`onLoad`/`onEnable`/disable). The final JAR build remains pending.
- Added opt-in review-only `speed` and `fly` movement heuristics using completed server-tick samples and conservative exclusions.
- Added movement-event dispatch and diagnostics counters.
- General setbacks and client-only detection remain out of scope until authoritative simulation or observable server evidence exists.
- PacketEvents is GPL-3.0-only; see the included license and notices.
