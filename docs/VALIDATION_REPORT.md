# Validation Report — APEX AC 0.5.4-alpha

## Executed locally

- Java runtime: OpenJDK 21.0.12.
- Selected dependency-free Java classes compiled with `javac --release 21`.
- Pure-Java core simulation passed: normal movement packet acceptance; NaN/infinite-coordinate and invalid-pitch rejection; non-movement packet exclusion; bounded newest-first evidence; global-feed behavior at the per-player cap; and the 2,048-player registry cap.
- Separate detection-helper simulation passed: ordinary 20/s Timer control, sustained 30/s review fixture, duplicate/out-of-order timestamp rejection, MultiAura target de-duplication/window reset, and swing/hit correlation in either callback order.
- Alert-format simulation passed for all seven concrete checks, plain-language non-guilt wording, sanitized one-line detailed console output, and the console alert test marker.
- `CustomizeMenu` compiled against focused minimal Bukkit/Adventure/project stubs.
- `ApexAssistant` compiled against focused minimal Bukkit/project stubs after the latest named-player evidence fallback and query-routing changes.
- `CheckManager` dispatcher and `AlertService` delivery paths were previously type-flow smoke-tested against minimal API stubs. Stub tests do not prove actual Paper/PacketEvents binary compatibility.
- A full-source Java parser pass reported no syntax or duplicate-method diagnostics. Type compilation still requires external dependencies.
- `pom.xml` parsed as XML, all 13 YAML resources parsed, and the Maven/plugin version declarations matched `0.5.4-alpha`.
- Plugin version, command declarations, and key permission nodes were checked.

## Not executed

- Maven/JUnit: Maven is unavailable in this environment. Full `mvn --batch-mode -U clean verify` was not run.
- Full compile against actual Paper 1.21.11, Adventure, and PacketEvents 2.11.1 artifacts.
- Live Paper startup, commands, permissions, GUI clicks/drags, reload/shutdown, packet reception, or malformed-packet cancellation.
- SQLite persistence/restart/concurrency, real Discord webhook HTTP delivery, performance profiling, or controlled legitimate-player false-positive trials.
- Full modified-client cheat simulation or comprehensive movement/combat physics simulation.

## Source scope

- Seven concrete registered checks: Reach, AutoClicker, NoSwing, MultiAura, WallHit, PacketSanity, and Timer.
- Other check keys are planning placeholders, read-only in the GUI, and do not detect anything.
- Alerts are simple by default and state that a signal is not proof.
- `/apexac ai` is a deterministic local evidence assistant, not a remote generative AI.
- Optional mitigation can cancel only clearly malformed movement packet values when PacketEvents is available and the operator enables it. General movement setbacks and combat correction are not implemented.

## Qualification

This is a source-only alpha package, not a built or live-tested JAR. Zero false positives cannot be guaranteed. Phase 5 remains open until Maven/JUnit, live integration, performance, and legitimate-player tests pass.
