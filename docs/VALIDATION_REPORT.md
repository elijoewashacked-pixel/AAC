# Validation Report — 0.5.3-alpha Source Package

## Executed in this session

- Original 0.5.1-alpha ZIP integrity checked before editing; the final 0.5.3-alpha ZIP is checked again at packaging time.
- Java 21 pure-core simulation compiled and passed the eight assertions/results documented in `LOCAL_SIMULATION_REPORT.md`.
- Maven `pom.xml` parsed as valid XML.
- All 13 bundled YAML resources parsed successfully (12 configuration files plus `plugin.yml`).
- `plugin.yml` version, `/apexac customize` usage declaration, and `apexac.admin` child permission were consistency-checked.
- `javac` was invoked on the changed plugin files as a parser check; it could not type-check/compile them because Paper/Bukkit/Adventure dependencies are not installed. No syntax-form diagnostics were found, but this is not a successful build.

## Source changes in 0.5.3-alpha

- Added paginated `/apexac customize` inventory GUI.
- Added `apexac.customize` permission, tab completion and command help.
- GUI shows all config check entries. Only the seven concrete registered checks are clickable; unimplemented entries are clearly marked and cannot be enabled.
- Added master-module toggles and grouped YAML staging/rollback.
- Packet-dependent check activation now also requires the Packet module.
- Added JUnit source tests for swing correlation, multi-target windows, and movement packet-rate controls. JUnit itself was not run here.

## Not verified

- `mvn --batch-mode -U clean verify` and JUnit. Maven is not installed; outbound DNS resolution failed.
- Full compilation against Paper 1.21.11, Adventure and PacketEvents 2.11.1 artifacts.
- Live Paper startup, command permission behavior, inventory GUI clicks/drag behavior, reload, shutdown and plugin interaction.
- PacketEvents packet callbacks and client attack/movement observations.
- SQLite persistence/restart/retention and Discord webhook delivery.
- Real combat/movement physics, legitimate-player false-positive rate, or comparative Grim testing.
- CPU/MSPT, allocations, heap/GC and player-load benchmarks.

## Release qualification

This is **source-only alpha**, not a verified plugin JAR. The checks are review-only. No automatic movement setback or packet cancellation is wired. Do not enable automatic punishments in production based on this source. “False-flag-proof” cannot be guaranteed; controlled live-server testing is required.

## 0.5.3-alpha console alert channel update

- Added independent console alert delivery and a separate bounded limiter.
- Added `/apexac alerts console on|off`, status output, and a console test marker.
- Java 21 standalone compilation and smoke execution passed for `CheckSignal` + `ConsoleAlertFormatter`.
- Full Maven/JUnit and live Paper validation remain pending; see `docs/CONSOLE_ALERT_TEST_REPORT.md`.
