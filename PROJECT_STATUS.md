# APEX AC — Master Project Status

**Package:** 0.5.2-alpha source candidate  
**Target:** Paper 1.21.11, Java 21, 11 GB total server RAM allocation  
**Overall state:** Core architecture/admin/evidence foundation and seven review-oriented detection checks are present. Alert administration and bounded throttling were improved in 0.5.2-alpha. The planned Phase 3 detection catalogue and production verification remain incomplete.

## Phase summary

| Phase | State | Notes |
|---|---|---|
| 1 — Foundation | Source present; runtime acceptance pending | Normalized project structure, configs, commands and lifecycle. Full Maven/live Paper verification remains required. |
| 2 — Detection Engine | Source present; integration verification pending | Movement/combat/packet telemetry, optional PacketEvents, violation/evidence pipeline, check framework and public API. |
| 3 — Detection Checks | Expanded but partial | Seven concrete review-only checks: reach, autoclicker, noswing, multiaura, wallhit, packet-sanity and timer. Most planned checks remain explicitly deferred. |
| 4 — Mitigation and Administration | Source improved; live integration verification pending | Staff alert toggles/test command, bounded rate limiter, Discord delivery diagnostics, SQLite, commands and punishment configuration. Automatic setbacks/punishments remain disabled by default. |
| 5 — Testing and Release | Partial; not production-signed | Unit tests added; Maven/JUnit, actual Paper/PacketEvents integration, live false-positive tests and performance profiling still required. |

## Concrete checks in this package

1. `reach` — repeated server-confirmed hit distance outliers; does not use Paper `Player#getPing()` for anti-cheat decisions.
2. `autoclicker` — experimental attack-attempt packet cadence heuristic, not a modern combat cooldown verdict.
3. `noswing` — accepted direct PvP hit / arm animation correlation.
4. `multiaura` — narrow multi-target accepted-hit burst, excluding sword/spear/projectile cases.
5. `wallhit` — repeated view-ray / precise block occlusion correlation on direct PvP hits.
6. `packet-sanity` — malformed movement packet values.
7. `timer` — sustained active movement packet rate.

All seven checks are disabled by default and only emit review evidence. No check cancels gameplay or directly punishes. See `docs/IMPLEMENTED_CHECKS.md`, `docs/DEFERRED_CHECKS.md` and `PHASE3_STATUS.md`.

## 0.5.2-alpha changes

- Added `/apexac customize` paginated inventory GUI. It lists configured combat, movement and vehicle checks; only concrete registered checks are clickable, unavailable planned checks are marked read-only, and permission is rechecked during GUI interactions, and inventory view changes are scheduled for the next tick. The GUI currently toggles checks/modules; it does not yet expose numeric thresholds.
- Enabling a concrete check also enables its parent category; packet-dependent checks additionally enable the Packet module but still require a live PacketEvents bridge.
- Category buttons allow pausing/resuming Combat, Movement and Packet modules without losing per-check settings; Vehicle is read-only because no vehicle detector is implemented.
- Grouped YAML settings are staged with backups and rollback attempts on a failed multi-file commit.
- Added `/apexac alerts status|on|off|test`; on/off persists to `alerts.yml`.
- New installations have staff alerts enabled by default; checks remain disabled by default. Existing installations can enable alerts with `/apexac alerts on`.
- Replaced the unbounded per-player alert window map with a bounded 2,048-entry LRU rate limiter and added unit tests.
- Added explicit Discord HTTP failure logging (rate-limited), strict HTTPS webhook URL validation, and tests for accepted/rejected webhook URL forms.
- Unregister Bukkit API service registrations on plugin shutdown.

## Verified in this environment

- Java 21 pure-core simulation passed ordinary movement-rate controls, a sustained 30/s test fixture, both swing/hit callback orderings, multi-target deduplication/window reset, packet-ring overflow/drain order, violation aggregation and alert cooldown.
- Maven POM parsed as XML; all 13 bundled YAML resources parsed.
- Current `plugin.yml` version, `customize` command declaration and admin permission inheritance were checked. The duplicate command-registration return was removed; GUI permission is revalidated on interactions.
- Paper 1.21.11 `Bukkit.createInventory(..., Component)` and `InventoryDragEvent#getRawSlots()` usage was checked against Paper Javadocs.
- A syntax-oriented `javac` pass found no syntax-form diagnostics in the changed sources, but could not type-check them because Paper/Bukkit/Adventure artifacts are absent.

## Not verified

- Full Maven `clean verify` and JUnit execution: Maven is not installed in this environment, and outbound DNS resolution fails.
- Full compilation against actual Paper and PacketEvents artifacts.
- Live Paper 1.21.11 startup, PacketEvents behavior, SQLite, Discord, reload and permissions.
- False-positive testing with legitimate clients, competitive PvP and modern spear/vehicle interactions.
- MSPT/heap/GC/allocation profiling.

## Release decision

This is an **alpha source package**, not a production-ready anti-cheat. Do not enable punishments or use these checks as sole ban criteria. Phase 3 is still partial; no claims are made for client-private ESP/freecam state or unimplemented movement/vehicle/spear checks.


## 0.5.2-alpha work-in-progress

- Added a paginated `/apexac customize` inventory GUI with actual-check toggles, category master switches, and explicit read-only entries for unimplemented checks.
- Grouped YAML boolean updates are staged before replacement, with backups used to roll back already-committed files if a later replacement fails.
- AutoClicker now requires the Packet module in addition to PacketEvents.
- Added unit-test fixtures for swing correlation, multi-target windows, and movement packet-rate windows.
- This source update is **not build-verified** here: Maven is unavailable, and outbound DNS failed. No Paper server or PacketEvents runtime is present.
- Automated movement setbacks/packet cancellation remain unimplemented and disabled; do not treat this release as equivalent to Grim or production-ready.
