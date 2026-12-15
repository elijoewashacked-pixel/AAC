# Changelog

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
