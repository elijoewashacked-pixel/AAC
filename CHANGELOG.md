# Changelog

## 0.5.4-alpha

### Detection and diagnostics
- Checks now declare the event types they actually consume; the dispatcher skips no-op handlers and per-check event counters reflect relevant dispatches only.
- Added a regression test fixture for event-capability dispatch and accurate per-check counters.
- Added per-check accepted-signal totals to `/apexac checks` and extended the local analyst with signal counts and bounded recorded details.
- Fixed the global recent-observation feed so it still records signals when per-player score tracking reaches its cap.
- Added a hard 2,048-player cap to the check registry's per-player violation totals.
- Check failures are isolated: the failing check is disabled and its error is logged once rather than disrupting the whole dispatcher.

### GUI, alerts and analyst
- Added category text to search and made Enabled-first sorting reflect actual runtime activation.
- Default alerts use plain language; detailed console mode uses structured searchable fields.
- Console, staff and Discord rate limits are independent; a staff-chat cooldown no longer suppresses Discord webhook delivery.
- Added `/apexac ai <question>` as a local evidence-grounded analyst (not a cloud LLM; no remote data upload).

### Mitigation
- Added opt-in PacketEvents cancellation for clearly malformed movement packet position/rotation values.
- Movement setbacks and general combat correction remain unimplemented because a verified Paper 1.21.11 movement simulator is not present.

### Validation
- Nine pure-Java simulation assertions passed under JDK 21.
- `CheckManager` event dispatch compiled and passed a minimal API-stub smoke test; `ApexAssistant` compiled against minimal project/Bukkit API stubs.
- `AlertService` compiled against minimal API stubs; separate console/staff/Discord routing smoke tests passed.
- Player-specific assistant answers fall back to the bounded global feed when per-player evidence storage is full.
- Maven/JUnit, full Paper/PacketEvents dependency compilation and live server testing remain pending.


## 0.5.3-alpha
- Added plain-text console detection alerts, enabled by default and independent of in-game staff alerts.
- Added a separate bounded console alert rate limiter (up to 60 signals per player per minute by default).
- Added `/apexac alerts console on|off`; alert status now reports console delivery state.
- `/apexac alerts test` now emits a recognizable console test line even when no staff members are online.
- Added searchable console fields for player UUID, check ID/name, category, confidence, added/total VL, ping, TPS, server tick, and details.

## 0.5.1-alpha

### Alerts and administration
- Added `/apexac alerts status|on|off|test`.
- Alert enable/disable changes are saved to `alerts.yml` using a temporary file and atomic replacement where supported; in-memory state rolls back if saving fails.
- New installations enable staff alerts by default. Detection checks remain disabled by default.
- Added a test alert that reports how many online staff recipients received it.
- Replaced unbounded per-player alert-window tracking with a 2,048-entry LRU limiter.
- Added unit tests for alert cooldowns, per-minute caps, player isolation, cleanup and memory bounds.

### Discord and lifecycle
- Tightened Discord webhook validation to official HTTPS webhook endpoints with numeric webhook IDs and non-empty tokens.
- Added rate-limited warnings for invalid URLs, non-success HTTP responses and request failures.
- Added URL allow-list unit tests.
- Unregisters Bukkit service registrations during plugin shutdown, including partial-startup failure paths.

### Verification status
- Java 21 smoke tests for the alert limiter and webhook allow-list passed.
- Changed Bukkit-facing classes were syntax/type-flow compiled against temporary minimal API stubs only.
- Full Maven/JUnit build and live Paper 1.21.11 tests remain pending; this is not a production release.

## 0.5.2-alpha

- Added `/apexac customize`, a paginated inventory GUI showing all configured combat, movement, and vehicle check keys.
- Concrete registered checks can be toggled; planned entries are clearly marked as unimplemented and cannot be activated.
- Added Combat, Movement, Packet, and Vehicle module switches and safer grouped YAML persistence with staged writes and rollback backups.
- AutoClicker now also requires the Packet module, in addition to a working PacketEvents integration.
- Added regression test fixtures for swing correlation, multi-target bursts, and movement packet-rate windows.
- Automated setbacks, packet cancellation, and production enforcement remain unimplemented/disabled pending physics validation and live testing.
