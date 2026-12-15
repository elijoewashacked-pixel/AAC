# Phase 4 — Mitigation and Administration Status

**Status: review/admin infrastructure implemented; automated gameplay enforcement is deliberately inactive.**

## Batch 19 — Mitigation

- Mitigation policy and configuration flags exist.
- No automatic setback, packet cancellation, or damage correction is wired to detection signals.
- This remains non-operative until movement simulation and false-positive validation exist.

## Batch 20 — Alerts and staff tools

- `/apexac checks`, `/apexac evidence`, `/apexac report`, `/apexac alerts <status|on|off|test>`, `/apexac info`, `/apexac reload`, `/apexac debug`, and `/apexac customize`.
- `/apexac customize` opens a paginated inventory GUI listing configured check keys. Concrete registered checks can be toggled; enabling one also turns on its parent module. Planned/unimplemented entries are visibly read-only barriers. Combat, Movement, and Packet master modules have toggle controls; Vehicle is read-only because no vehicle detector is registered. The GUI currently exposes activation switches, not numeric thresholds, and rechecks `apexac.customize` during interactions. Inventory view changes are deferred to the next tick per Paper's event contract.
- Check and module setting changes are saved to YAML through a staged multi-file update with backup/rollback on a failed commit.
- Packet-dependent checks now require the Packet module as well as a live PacketEvents integration; UI status distinguishes a saved setting from an actually running check.
- Permission-gated command execution and tab completion.
- Staff alerts are enabled by default on new installations; all detection checks remain disabled by default.
- `/apexac alerts on|off` persists the setting to `alerts.yml`; `/apexac alerts test` verifies delivery to online players with the configured staff permission.
- Per-player rate limiting uses a bounded 2,048-player LRU and has unit tests for cooldown, minute caps, independent players, cleanup and memory bounds.
- Optional Discord webhooks are asynchronous, HTTPS/host restricted, payload escaped, suppress Discord mentions, and report HTTP/delivery failures without exposing webhook secrets and rate-limit repeated warnings; strict webhook URL validation is unit-tested.
- `ConfigManager` stages grouped boolean setting updates for every affected YAML file before replacement and keeps backups for rollback if a later replacement fails.
- Public Bukkit service registrations are removed during plugin shutdown, including partial-startup failure paths.

## Batch 21 — Punishment system

- Configurable console command dispatcher with confidence, total VL, distinct-check and cooldown gates.
- Disabled by default (`enabled: false`, `mode: REVIEW`, no default commands).
- The current build should not be configured to auto-ban/kick until checks have been independently validated.

## Batch 22 — Integrations and API

- SQLite evidence persistence with a bounded single-writer executor and retention cleanup.
- Optional PacketEvents bridge.
- Optional Discord webhook delivery.
- `ApexAcAPI` registered through Bukkit `ServicesManager`, exposing snapshots, evidence, custom check registration and signal submission.

Database and PacketEvents initialization changes require a full server restart; YAML reload refreshes check toggles/history/violation decay settings only.
