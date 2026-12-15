# Phase 5 — Testing, Optimization and Release Status (0.5.4-alpha)

**Status: partial local validation only. Not production accepted.**

## Executed in this environment

- Java runtime: OpenJDK 21.0.12.
- Selected dependency-free core classes compiled with `javac --release 21`.
- Pure-Java core, helper-window, and alert-format simulations passed:
  1. Normal finite movement packet accepted.
  2. NaN and infinite coordinates rejected.
  3. Out-of-range pitch rejected.
  4. Unrelated non-movement packet ignored by the movement validator.
  5. Global evidence returns newest-first and stays capped at 256.
  6. New signals remain in the global evidence feed when the 1,000-player score table is full.
  7. The check registry refuses a 2,049th per-player state entry.
  8. All seven implemented check IDs receive plain-language alert wording that does not claim proof.
  9. Console output is sanitized to one line.
- `CheckManager` actual source compiled with minimal Bukkit entity stubs; the dispatch smoke test confirmed only declared event handlers execute and counters match.
- `ApexAssistant` compiled against focused project/Bukkit stubs after the latest named-player evidence fallback and query-routing changes.
- `CustomizeMenu` compiled against focused Bukkit/Adventure/project stubs after the latest sorting and search changes.
- `AlertService` compiled against minimal stubs; smoke tests confirmed console delivery while staff alerts are off and Discord delivery is independent of staff cooldowns.
- `pom.xml` parsed as XML; all 13 YAML resources parsed; Maven and plugin versions match.

## Not executed / outstanding

- `mvn --batch-mode -U clean verify` and JUnit: Maven is unavailable in this environment.
- Full compile against Paper 1.21.11, Adventure, and PacketEvents 2.11.1 dependencies.
- Live Paper startup, lifecycle, reload, GUI clicks/drags, LuckPerms permissions, console/staff/Discord delivery, and packet reception/cancellation.
- SQLite persistence/restart/concurrency, Discord HTTP delivery, MSPT/CPU/heap/GC profiling, and controlled legitimate-player false-positive tests.
- Full positive/negative cheat scenarios for every planned check.

## Release decision

This is **source-only alpha**. Seven registered checks remain review-oriented and disabled by default. The optional malformed-packet guard is narrow and disabled by default. Broad combat/movement/vehicle checks and movement setbacks are not implemented. Automated punishment is not appropriate until build, live runtime, and legitimate-player testing pass. No system can be guaranteed false-positive-proof.
