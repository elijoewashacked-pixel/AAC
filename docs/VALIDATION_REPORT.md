# Validation Report — 0.5.1-alpha Source Package

## 0.5.1-alpha changes not yet Maven-verified

- Added bounded `AlertRateLimiter` and four JUnit tests for cooldown, minute cap, player isolation/cleanup and maximum tracked-player bound.
- Added two JUnit tests for Discord webhook URL allow-list acceptance/rejection.
- Added persistent `/apexac alerts on|off`, status recipient counts and `/apexac alerts test`.
- Enabled staff alert delivery by default for fresh installs; existing installations can use `/apexac alerts on`. Detection checks remain disabled by default.
- Added Discord HTTP status/transport diagnostics with rate-limited warnings and shutdown service unregistration.

## Executed checks

- `AlertRateLimiter` compiled with Java 21 and a standalone smoke harness passed cooldown (including a zero-valued monotonic timestamp), per-minute cap expiry and the 2,048-player bound.
- Discord webhook allow-list standalone smoke test passed for official HTTPS endpoint acceptance and lookalike/unsafe URL rejection.
- Changed `AlertService`, `ApexAcCommand`, and `ConfigManager` compiled against temporary minimal Bukkit/API stubs for Java syntax and expected call flow only; this is not a substitute for compiling against Paper 1.21.11.

- Java 21 compilation of pure Java state/record/ring-buffer/violation/registry classes.
- Phase 3 check source syntax compilation against temporary Bukkit/Paper API stubs (not a substitute for compilation against the actual 1.21.11 artifacts).
- Executed Phase 3 helper smoke test for swing correlation, multi-target burst window, and sustained movement-packet rate window: passed.
- Custom `CoreSmoke` execution: passed movement history wrap/resize; impulse active/expired/future tick; teleport window; combat history retention; packet ring overflow/drain cursor; violation accumulation/distinct signal evidence and null-safe query; external signal bounds; registry total saturation.
- Maven POM XML parse: passed.
- All 13 bundled YAML resource files (12 configs plus `plugin.yml`): parsed successfully.
- `ConfigManager.CONFIG_FILES` resource presence and POM/plugin.yml/workflow version consistency: passed.
- ZIP integrity: checked when final archive was created.

## Test sources included

- `CheckRegistryTest`
- `PlayerSessionTest`
- `PlayerMovementTrackerTest`
- `PlayerCombatTrackerTest`
- `PlayerPacketTrackerTest`
- `ViolationEngineTest`
- `SwingCorrelationWindowTest`
- `MultiTargetBurstWindowTest`
- `MovementPacketRateWindowTest`
- `AlertRateLimiterTest` and `DiscordWebhookServiceTest` (authored; not executed with JUnit in this environment)

JUnit tests were authored but not executed in this environment.

## Not executed

- Full Maven build/test (`mvn clean verify`): Maven is unavailable and dependency resolution is not available here.
- Full compilation against real Paper 1.21.11 and PacketEvents artifacts.
- Live Paper server startup/runtime testing.
- PacketEvents callback behavior on a live server.
- SQLite/Discord integration runtime tests.
- MSPT, heap, allocation, GC and load testing.
- Controlled false-positive testing for detection checks.

## Important qualification

The pure-core smoke test does not validate Bukkit/Paper/PacketEvents method signatures or plugin runtime behavior. This archive is source-alpha only; no successful Maven build or Paper runtime is claimed.
