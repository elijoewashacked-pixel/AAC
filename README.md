# APEX AC — 1.0.0-beta

## Configure detection in-game

Use `/apexac customize` to open the paginated check configuration GUI. The GUI lists every check key present in the bundled combat, movement, and vehicle configuration files. Green/red dyes toggle settings for concrete registered checks; enabling one also enables its parent module. Entries without a registered model are shown read-only. Use the category buttons to pause/resume the Combat, Movement, Packet, or Vehicle master modules without clearing individual check settings. Vehicle models are enabled through the Vehicles category and its module switch. A check can be configured ON but still show `Currently running: NO` when its parent module is paused or a required dependency (PacketEvents) is unavailable. The GUI toggles check/module switches; it does not expose numeric threshold tuning yet.

The 49 catalogue IDs are accounted for, but they are not 49 complete detectors: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `fastattack`, `velocity`, `antiknockback`, `invalidinteract`, `packet-sanity`, `timer`, `speed`, `fly`, `nofall`, `noslow`, `waterwalk`, `jesus`, `phase`, `noclip`, `airjump`, `spider`, `inventorymove`, `step`, `highjump`, `longjump`, `blink`, `killaura`, `aimassist`, `aimbot`, `triggerbot`, `hitbox`, `criticals`, `autoblock`, `backtrack`, `fakelag`, `pingspoof`, `nocooldown`, `projectileaim`, `autototem`, `autopotion`, `bunnyhop`, `strafe`, `elytrafly`, `invalidmovement`, `positionspoof`, `rotationspoof`, `boatfly`, `vehiclefly`, and `entityfly`. Every catalogue entry now has a model, configuration path, and GUI registration. Models are evidence-only and disabled by default; several client-intent checks can only report weak telemetry correlations, not identify a cheat algorithm. The POM configures PacketEvents 2.15.1 to be bundled and relocated into the built APEX AC JAR. An optional packet guard can cancel only clearly malformed movement packets when explicitly enabled; general movement physics setbacks are not implemented.

APEX AC is a review-first Minecraft Java anti-cheat project targeting **Paper 1.21.11** and **Java 21**. This archive contains the foundation, telemetry, optional packet integration, violation/evidence pipeline, administrative tools, and a small set of conservative checks.

> **Status: 1.0.0-beta review release candidate; not production-certified.** The 49 catalogue IDs are accounted for, but they are not 49 complete detectors: 26 direct check registrations are Partial, 19 active telemetry models are Review-only, and FakeLag, PingSpoof, PositionSpoof and RotationSpoof are intentionally inactive because it has no defensible server-observable input. See `docs/MODULE_AUDIT.md` for the per-module inventory. AimAssist/Aimbot/TriggerBot, network-delay claims and other client-intent behaviours are inference-only; the server cannot directly inspect a client’s private algorithm or renderer. Movement and vehicle models are conservative telemetry checks, not a complete 1.21.11 physics simulator.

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
| `reach` | Combat | Conservative server-confirmed-hit distance heuristic; no rewind or ping-based allowance. |
| `autoclicker` | Combat | Experimental packet attack-attempt cadence heuristic; requires bundled PacketEvents. |
| `noswing` | Combat | Correlates accepted PvP hits with arm-swing events. |
| `multiaura` | Combat | Corroborative burst of accepted hits on distinct players; excludes common area-hit cases. |
| `wallhit` | Combat | Direct-hit and block-ray obstruction correlation; review-only. |
| `fastattack` | Combat | Repeated accepted hits at low server cooldown power; vanilla permits weakened early attacks, so this is not proof of a bypass. |
| `velocity` / `antiknockback` | Combat | Weak review heuristics for limited response to strong server-observed velocity or knockback. |
| `invalidinteract` | Combat/packets | Repeated packet attacks against nearby players outside interaction range; stale targets can resemble it. |
| `packet-sanity` | Packet/movement | Checks unambiguous malformed movement packet values; requires bundled PacketEvents. |
| `timer` | Movement/packets | Sustained movement-packet arrival-rate heuristic; requires bundled PacketEvents. |
| `speed` | Movement | Preliminary 20-tick horizontal displacement heuristic. |
| `fly` | Movement | Preliminary sustained airborne-rise/hover heuristic. |
| `nofall` | Movement | Fall-distance reset observation while descending over air; normal landing disarms the episode. |
| `noslow` | Movement | Movement during active item use compared with a conservative threshold and common exclusions. |
| `waterwalk` | Movement | Repeated near-level travel over water without swimming/riding/flight context. |
| `jesus` | Movement | Repeated water-surface travel with bounded vertical bobbing; separate from level-only WaterWalk. |
| `phase` | Movement | Repeated destination collision-overlap observation; not a complete block-physics proof. |
| `noclip` | Movement | Repeated accepted path segments crossing full occluding blocks; loaded-chunk-only ray trace, review-only. |
| `airjump` | Movement | New upward movement after a descending airborne phase without a tracked impulse; untracked plugin velocity can resemble it. |
| `spider` | Movement | Sustained upward movement beside a solid wall without a climbing state; bounded queries in loaded chunks only. |
| `inventorymove` | Movement | Sustained, directionally consistent movement while a non-player container is open; plugin GUIs can cause legitimate cases. |
| `step` | Movement | Single-sample large step-height outlier with support at both ends. |
| `highjump` | Movement | Large observed jump-height outlier with common effects excluded. |
| `longjump` | Movement | Very long airborne path/net movement in a bounded window. |
| `blink` | Packet | Repeated large single-packet position discontinuities; requires PacketEvents. |
| `killaura` | Combat/packets | Correlates packet target switching with accepted hit bursts; ordinary multi-target fights can resemble it. |
| `aimassist` / `aimbot` | Combat | Tracks narrow view-to-target angles over accepted hits; accuracy alone cannot identify an aim algorithm. |
| `triggerbot` | Combat/packets | Correlates attacks closely following rotation updates; skilled manual reactions can look similar. |
| `hitbox` | Combat/packets | Reviews accepted hits where the latest sampled view ray misses target bounds; stale rotation samples are possible. |
| `criticals` | Combat/packets | Correlates client ground claims with server support/vertical context; does not prove an invalid critical modifier. |
| `autoblock` | Combat | Correlates accepted hits with server-reported blocking; legitimate shield timing is possible. |
| `backtrack` | Combat/packets | Correlates attack packets, packet gaps and extended hit distance; cannot inspect client target history. |
| `fakelag` / `pingspoof` | Network/packets | Intentionally inactive: packet gaps and coarse `Player#getPing()` cannot distinguish ordinary network instability from manipulation. |
| `nocooldown` | Combat | Reviews adjacent-tick hits while server attack cooldown is low; overlaps FastAttack evidence and vanilla weak hits. |
| `projectileaim` | Combat | Tracks projectile launches, impacts and entity hits; accuracy is not proof of automated aim. |
| `autototem` | Combat | Correlates totem pops and rapid hand swaps; cannot distinguish manual macros from normal input. |
| `autopotion` | Combat | Correlates potion-slot changes with right-click potion-use events; manual quick-use is indistinguishable. |
| `bunnyhop` | Movement | Counts repeated supported jump takeoffs with horizontal travel; ordinary movement can produce this pattern. |
| `strafe` | Movement/packets | Reviews sustained lateral travel against recent input telemetry; requires PacketEvents and is inference-only. |
| `elytrafly` | Movement | Reviews sustained upward gliding motion after tracked impulses are excluded. |
| `invalidmovement` | Movement/packets | Reviews repeated packet coordinates outside world height/border bounds. |
| `positionspoof` / `rotationspoof` | Movement/packets | Intentionally inactive: current packet-to-next-tick comparisons are not sequence-aligned and can mistake batching, queue delay or rapid manual turns for spoofing. |
| `boatfly` / `vehiclefly` / `entityfly` | Vehicles | Reviews repeated upward passenger movement by mount type; not a complete vehicle physics simulation. |

All forty-nine registered checks are **disabled by default**. They emit review evidence only; they do not generally cancel attacks, correct movement, or directly punish players.

### Review and administration

- Bounded violation scores with configurable half-life and bounded recent signals.
- In-memory evidence plus asynchronous SQLite persistence (single writer, bounded queue, retention cleanup).
- Console and staff alert channels are enabled by default on new installs. Console records automatic review outcomes; staff receive rate-limited, clearly-labelled notices for likely-genuine or inconclusive evidence. Further signal-driven notices may recur after the five-second reviewer retry interval, subject to both per-player and global staff alert limits. Discord remains limited to likely-genuine episodes. Channels have independent rate limits. Use `/apexac alerts console on|off`, `/apexac alerts personal on|off`, `/apexac alerts status`, and `/apexac alerts test`.
- Optional asynchronous Discord webhook alerts. Webhook URLs are restricted to Discord HTTPS webhook endpoints; alerts explicitly disable `@everyone`/role mentions.
- Configurable punishment command dispatcher, disabled by default, requiring confidence, total VL, and multiple distinct checks unless configured otherwise. Default command list is empty.
- Public Bukkit service API (`ApexAcAPI`) for check registration, custom signal submission, and telemetry/evidence snapshots.
- Admin commands and permission nodes. `/apexac customize` rechecks its permission on inventory interactions and shows configured versus currently running check state. Each check declares which event types it consumes, so `/apexac checks` reports relevant dispatch counts rather than no-op callbacks.
- `/apexac ai <question>` opens a local evidence assistant. It can explain observations and run an evidence-quality review with `/apexac ai review PlayerName`. The same reviewer now runs automatically before staff/Discord alerts are eligible: staff receive **CORROBORATED REVIEW** notices for likely-genuine episodes or **NEEDS REVIEW** notices for inconclusive episodes; later signals can trigger another notice after cooldown. Likely-false-positive episodes remain held. Discord receives only likely-genuine episodes. It is deterministic and local, not a cloud or trained ML model.

## AI flag review

Automatic pre-broadcast gating details: `docs/AUTOMATIC_REVIEW_GATE.md`. The reviewer runs for each accepted signal, coalesces bursts, and decides whether staff/Discord may be notified. `INCONCLUSIVE` does not mean clean; it means the evidence is not corroborated. Staff may receive rate-limited NEEDS REVIEW notices, including repeat notices after the retry interval; Discord is withheld.

Use `/apexac ai review PlayerName` (or ask `is PlayerName cheating?`) to review a player's recent APEX signals. The reviewer examines the last two minutes, removes duplicate same-check/same-tick observations, compares independent checks and behavior groups, and considers the ping estimate and rolling server TPS captured when each signal entered the main-thread evidence pipeline. Ping is used only as a coarse warning context; it is not used to add reach allowance or compensate movement.

The result is one of three outcomes:

- **LIKELY GENUINE FLAG** — repeated evidence is corroborated by separate checks under mostly stable recorded conditions, or the same clearly malformed protocol pattern repeats across separate ticks. This means the observed anomaly is more likely real; it does not prove cheating.
- **LIKELY FALSE POSITIVE** — evidence is limited to low-specificity checks and most observations coincide with high reported ping or reduced TPS.
- **INCONCLUSIVE** — there is not enough independent evidence, server context is missing, or the observations do not meet either rule set.

The review also lists the checks that contributed to the result. The 0–100 value is **evidence support, not a probability that the player is cheating**. The reviewer is deterministic, local and explainable. It is not a trained machine-learning model and does not call an external AI service. Automatic review is mandatory before notifications: staff notices are rate-limited and can recur on later signals after the five-second retry interval; Discord requires likely-genuine. Likely-false-positive episodes are held. Recalculation is rate-limited to at most 2.5 times per second per player, with a single deferred review after short bursts and a 1,024-player LRU cap; raw signals are still kept in bounded evidence. Likely-false-positive signals are held from staff; inconclusive signals can produce rate-limited staff-only NEEDS REVIEW notices, including repeat notices after cooldown. The rules must never be used as an automatic ban decision and require labelled live-server calibration before thresholds are trusted. See `docs/AI_FLAG_REVIEW.md` and `docs/AUTOMATIC_REVIEW_GATE.md`.

## Build

From the directory containing `pom.xml`:

```bash
mvn --batch-mode -U clean verify
```

The expected shaded plugin JAR is `target/apex-ac-1.0.0-beta.jar`. Paper API is `provided`; the POM configures PacketEvents 2.15.1 and SQLite JDBC for shading. PacketEvents packages are configured for relocation and its lifecycle is managed by APEX AC. The output JAR should still be inspected and tested on a Paper server. A standalone PacketEvents plugin must not be installed alongside the bundled copy. GitHub Actions runs `mvn clean verify` on pushes and pull requests and uploads the JAR if the build passes.

## Install and first boot

1. Build the JAR using JDK 21 and Maven.
2. Back up the server and test on a separate Paper 1.21.11 instance first.
3. Install `apex-ac-1.0.0-beta.jar` in `plugins/`. Remove any standalone PacketEvents JAR; APEX AC bundles its own copy.
4. Start the test server and review the console. Confirm SQLite initialization and the `Bundled PacketEvents initialized` / adapter-connected messages.
5. Review `plugins/APEXAC/` configuration files. Back up this directory before upgrading.

Do not enable checks until you've reviewed their limitations and tested them on a replica server.

## Enabling the currently implemented checks

Checks have layered master switches. All relevant switches must be true.

**Combat models** require the Combat module and `combat.yml: enabled: true`; packet-dependent models (including KillAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals and network telemetry) also require the Packet module and a connected PacketEvents bridge.

- `checks.yml`: `modules.combat.enabled: true`
- `combat.yml`: `enabled: true`
- `combat.yml`: enable individual `checks.<id>.enabled` switches for the desired combat model. Packet-dependent combat models also require `checks.yml: modules.packets.enabled: true` and the bundled PacketEvents bridge.

AutoClicker additionally requires the bundled PacketEvents bridge to be initialized. NoSwing, MultiAura, and WallHit use Bukkit/Paper events and do not require PacketEvents.

**Packet Sanity and Timer** require:

- `checks.yml`: `modules.movement.enabled: true`
- `checks.yml`: `modules.packets.enabled: true`
- `movement.yml`: `enabled: true`
- `movement.yml`: enable `checks.packet-sanity.enabled: true` and/or `checks.timer.enabled: true`
- The bundled PacketEvents bridge is initialized and connected.

**Movement models** require the Movement module and `movement.yml: enabled: true`. Packet-backed movement models (InvalidMovement, PositionSpoof, RotationSpoof, and Strafe) also require the Packet module.

- `checks.yml`: `modules.movement.enabled: true`
- `movement.yml`: `enabled: true`
- `movement.yml`: enable the individual `checks.<id>.enabled` switches for the desired movement model. Packet-dependent models (`blink`, `packet-sanity`, `timer`, `invalidmovement` and `strafe` (PositionSpoof and RotationSpoof remain inactive)) also require `checks.yml: modules.packets.enabled: true` and PacketEvents.

Speed, Fly, NoFall, NoSlow, WaterWalk, Jesus, Phase, NoClip, AirJump, Spider, InventoryMove, Step, HighJump, LongJump, BunnyHop, Strafe and ElytraFly are review heuristics, not a full movement simulator. They do not cancel movement or apply setbacks. All catalogue keys now map to registered model implementations; however, some only provide low-confidence telemetry correlations and must not be treated as definitive cheat detections. Debug file/logging sub-options not described as active are reserved scaffolding.


**Vehicle models** require:

- `checks.yml`: `modules.vehicles.enabled: true`
- `vehicles.yml`: `enabled: true`
- Enable the individual `checks.boatfly.enabled`, `checks.vehiclefly.enabled` and/or `checks.entityfly.enabled` switches.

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
| `/apexac customize [search]` | `apexac.customize` | Opens the paginated, searchable GUI. Modules with observable inputs can be toggled; review-only models are labelled, and FakeLag, PingSpoof, PositionSpoof and RotationSpoof are view-only and disabled. Packet-dependent models require PacketEvents. |
| `/apexac ai <question>` | `apexac.assistant` | Explains recorded observations and check status. |
| `/apexac ai review <player>` | `apexac.assistant` | Reviews recent evidence, reports verdict reasons and a 30-second signal-activity trend/forecast. The forecast is not a cheating probability and never punishes. |
| `/apexac mitigation status` | `apexac.mitigation` | Shows the active mitigation state and PacketEvents connection. |
| `/apexac mitigation packet-validation on|off` | `apexac.mitigation` | Enables/disables cancellation of clearly malformed movement packet values. Requires PacketEvents; off by default. |
| `/apexac mitigation collision-correction on|off` | `apexac.mitigation` | Enables/disables narrow correction when a short move newly intersects an already-loaded block collision shape. Enabled by default on new installs; existing saved settings are preserved. Not a general physics setback. |
| `/apexac mitigation combat-reach on|off` | `apexac.mitigation` | Enables/disables an extreme direct-melee reach guard using current target bounds. Off by default; no historical rewind or Hitbox validation. |

`apexac.admin` inherits all administrative child permissions. `apexac.exempt` exempts a player from the future punishment dispatcher. Commands support separately granted child permissions too.

## Configuration files

| File | Purpose |
|---|---|
| `config.yml` | General settings, history capacity, violation score half-life. |
| `checks.yml` | Master switches for combat, movement, vehicles, and packet modules. |
| `combat.yml` | Combat module and individual combat-check switches. |
| `movement.yml` | Movement module and individual movement-check switches. |
| `vehicles.yml` | Vehicle module switch and per-mount review-model settings. |
| `mitigation.yml` | Optional malformed-packet blocking and extreme direct-reach guard are off by default. Narrow block-collision correction is enabled by default on new installs; existing saved settings are preserved. General movement physics setbacks and historical combat rewind are not implemented. |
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

The API exposes immutable check descriptors, bounded movement/combat history snapshots, violation snapshots, and recent in-memory evidence. Custom `DetectionCheck` implementations can be registered on the primary server thread. Such checks must override the relevant `handlesSwing()`, `handlesConfirmedHit()`, `handlesCombatAction()`, and/or `handlesPacket()` capability method; the defaults are `false`, so undeclared callbacks are not dispatched. Use `api.submitSignal(CheckSignal)` to send a signal through APEX AC's review/evidence pipeline; the pipeline schedules onto the primary thread when needed. Avoid using the API to implement unverified checks or direct punishments.

## Safety and correctness limits

- This alpha does **not** include a full client movement simulator, lag-compensated combat simulator, or validated packet timing model.
- `Player.isOnGround()` is stored only as a client-reported/untrusted flag. Do not use it alone as authoritative ground truth. Paper documents it as deprecated, client-controlled, and unreliable. See the [Paper 1.21.11 Player API](https://javadocs.papermc.io/paper/1.21.11/org/bukkit/entity/Player.html).
- `PlayerMoveEvent` state fields may not be a perfectly synchronized post-move physics snapshot. They are telemetry, not proof of cheating.
- The Reach check is heuristic and not a full rewind/target-history model. It remains disabled by default.
- AutoClicker cadence is a weak statistical signal and can be affected by packet jitter, input hardware, and server scheduling. It remains disabled by default and is review-only.
- Packet Sanity validates a narrow set of malformed values. It is not a general movement anti-cheat.
- The catalogue accounts for 49 IDs: 26 direct check registrations, 19 active review-only telemetry models and four inactive network/spoof entries. The telemetry models correlate target switching, view alignment, rotation-to-attack timing, attack-time ground claims, blocking state, action cooldown, packet gaps and projectile outcomes. Movement models observe jump cadence, lateral movement, gliding rise, packet/world bounds and server/packet disagreement. Vehicle models inspect repeated vertical movement while mounted. These signals do not directly expose client-side aim code, triggerbot intent, actual ping manipulation, private ESP/freecam rendering, or a version-complete vehicle/movement physics state. See `docs/DEFERRED_CHECKS.md` for the remaining observability limits.
- The server cannot directly read a modified client's private freecam camera coordinates. Any future freecam-related logic must validate server-observable interactions only.
- Spear Jab/Charge/Lunge and mounted spear combat require separate verified models; the current Reach check excludes spear items.
- Mitigation is narrow and conservative. `/apexac mitigation packet-validation on` lets PacketEvents cancel clearly malformed movement packet values. `/apexac mitigation collision-correction on` reverts only a short move whose translated server hitbox newly overlaps an already-loaded block collision shape. `/apexac mitigation combat-reach on` cancels only direct `ENTITY_ATTACK` PvP hits far beyond the current interaction range, and fails open under uncertain network, TPS, movement, teleport or impulse context. This is not historical Reach rewind, Hitbox validation, a full physics simulator or a general setback engine; packet validation and the combat reach guard are disabled by default; collision correction is enabled by default on new installs. Existing installations preserve their saved setting. All require live Paper 1.21.11 testing.
- Punishments are disabled by default, have no default commands, and are not recommended for production until controlled validation is complete.
- SQLite persistence and Discord delivery have not been tested against a live Paper server in this environment.

## Verification status for this archive

- Full Maven `clean verify` on Java 21: **passed** in GitHub Actions run #227 for commit `056ea67` (2026-12-17); 109 tests passed with 0 failures/errors/skips and the shaded plugin JAR artifact was uploaded. Live Paper 1.21.11 startup/integration and false-positive testing have not been completed.
- Live Paper 1.21.11 startup, PacketEvents integration, SQLite runtime, Discord delivery, MSPT/GC profiling, false-positive study: **not run**.

Treat this as an **alpha source package**. The 25-batch source/acceptance breakdown is in `docs/PHASE_COMPLETION_MATRIX.md`. Run the included GitHub Actions build and then test on an isolated Paper 1.21.11 server before any production use.


## Phase 3 implementation status

This release accounts for 49 catalogue IDs but does not contain 49 complete detectors; see `docs/MODULE_AUDIT.md` and `docs/IMPLEMENTED_CHECKS.md` for exact scope and limits. They are all disabled by default. Models that cannot distinguish client intent from legitimate behaviour emit only weak correlation evidence. `wallhit` uses Paper ray tracing against precise collision shapes and is still a corroborative signal, not a punishment basis.

Paper documents that `Player#getPing()` is an application-layer estimate and must not be used for anti-cheat decisions. Reach therefore does not use it as a latency allowance. See `docs/PHASE3_OBSERVABILITY.md` for the limits of ESP/TriggerBot observability, modern combat timing, and test design.

## 1.0.0-beta evidence review

- `/apexac ai review PlayerName` classifies recent evidence as likely genuine, likely false positive, or inconclusive.
- The review is an explainable local rule score, not a trained ML model or a probability of guilt. It uses APEX-recorded signals and coarse ping/TPS context captured when each signal was accepted. No data is uploaded.
- The reviewer requires corroborated observations before returning likely genuine; degraded context and low-specificity isolated signals can produce likely false positive; all other cases remain inconclusive.
- The reviewer includes a bounded trend forecast comparing the latest 30 seconds with the preceding 30 seconds and estimates the next 30-second signal count if the recent rate continues. It predicts APEX signal activity only, not cheating or intent.
- The reviewer does not ban, kick, setback or cancel actions. Staff must inspect raw evidence and perform live-server validation.
- Every accepted detection signal is automatically reviewed before staff/Discord delivery. Only a `LIKELY_GENUINE` episode is eligible for those channels; other outcomes stay in evidence and appear as rate-limited `AUTO_REVIEW` console lines. Full reviews are capped at 2.5/player/second and 100/server/second, use bounded histories/state, and defer work when the global budget is full; see `docs/AUTOMATIC_REVIEW_GATE.md` and `docs/FLAG_REVIEW_CALIBRATION.md`.

## 0.5.5-alpha additions

- Plain-language alerts by default. Set `detailed-messages: true` in `alerts.yml` to include confidence, VL, optional ping/TPS, and raw evidence detail. Ping is display-only; Paper explicitly says `Player#getPing()` is not a suitable anti-cheat measurement.
- `/apexac customize [search]` opens a search/filter/sort browser. Sort modes are Name A-Z, Actually enabled first, and Category; the category filters and page controls are included. The emerald bulk-enables concrete registered checks only.
- `/apexac mitigation status` reports mitigation. `/apexac mitigation packet-validation on|off` optionally cancels only clearly malformed movement packet values and requires the bundled PacketEvents bridge. `/apexac mitigation combat-reach on|off` controls the separate extreme direct-melee hard-limit guard.
- `/apexac checks` reports event-dispatch counts, per-check signal totals, internal errors and the total signal count.
- Recent global signal history and the check registry now have explicit player/signal bounds; the assistant feed continues recording globally even when the per-player score table is full.

General movement physics setbacks remain unimplemented because this source does not include a validated 1.21.11 physics simulator. A separate opt-in collision guard can reject only short moves that newly intersect loaded block collision shapes; it is not equivalent to a physics setback system and has not yet been validated on a live Paper server. No zero-false-positive guarantee is possible; the build remains review-first and is not production-ready.


## 0.5.5-alpha changes

- Configured PacketEvents 2.15.1 compile dependency, Shade relocations and lifecycle (`onLoad`/`onEnable`/disable). (At the time, the final JAR build was pending.)
- Added opt-in review-only `speed` and `fly` movement heuristics using completed server-tick samples and conservative exclusions.
- Added movement-event dispatch and diagnostics counters.
- General setbacks and client-only detection remain out of scope until authoritative simulation or observable server evidence exists.
- PacketEvents is GPL-3.0-only; see the included license and notices.


## 0.5.6-alpha — Runtime check fault latch

- A check that throws an internal runtime exception is immediately disabled and marked `FAULTED`.
- YAML reloads preserve the fault latch instead of silently re-enabling the failed check.
- `/apexac checks` displays the sanitized last failure reason and historical failure count.
- `/apexac customize` displays the fault state and the steps needed to re-arm the check.
- Explicitly turning a saved check OFF and then ON from the GUI re-arms it after the underlying issue is reviewed.
- This is a reliability/diagnostics change; it does not add new cheat detections or enable automatic punishments.
