# APEX AC — Project Status (0.5.4-alpha)

**Target:** Paper 1.21.11 · Java 21 · Maven · 11 GB total server allocation  
**Release state:** source-only alpha. It is not production-ready; a full Maven build and live Paper acceptance test have not been run in this environment.

## Actual implementation

### Detection

Seven concrete review checks are registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, and `timer`. They are opt-in and disabled by default. Other YAML entries are planning placeholders and are not detectors. See `docs/IMPLEMENTED_CHECKS.md` and `docs/DEFERRED_CHECKS.md`.

Each check declares the event types it actually consumes. The dispatcher invokes only those handlers, so the per-check event counters no longer count irrelevant no-op callbacks. Check exceptions are isolated: the failing check is disabled and its error is logged once.

### Alerts and evidence assistant

- Default console and staff alerts use plain language, identify the player and possible behavior, and say the signal is not proof.
- Console, staff, and Discord delivery use independent switches/limits. A staff cooldown must not suppress Discord or console delivery.
- Detailed console mode (`detailed-messages: true`) adds structured fields; simple mode remains the default.
- `/apexac ai <question>` is a deterministic local evidence assistant, not a remote generative model. It can explain recent observations, recorded details, player evidence, active checks, and mitigation state. It does not upload player data.
- `/apexac checks` reports running state, relevant event dispatches, accepted signals, and handler failures.

### GUI

`/apexac customize [search]` provides search, category filters, pagination, and Name A-Z / Actually-enabled-first / Category sorting. Actually-enabled-first uses live check state. Only registered checks can be toggled; unimplemented entries are read-only barriers. The GUI also provides module switches.

### Mitigation

- Optional PacketEvents receive-time validation can cancel movement packets containing non-finite or clearly out-of-range position/rotation values. It is disabled by default and requires a running PacketEvents bridge.
- Commands: `/apexac mitigation status` and `/apexac mitigation packet-validation on|off`.
- General movement setbacks, collision correction, velocity correction, and broad combat interaction cancellation are not implemented. No validated 1.21.11 movement simulator is included; this is not Grim-equivalent enforcement.
- Punishments remain disabled by default and have no default commands.

## 0.5.4-alpha correctness improvements

- Global recent-signal history remains useful even when per-player score storage reaches its cap.
- Per-player violation state is bounded; the registry and global evidence feed have fixed caps.
- Check event dispatch is capability-based, and diagnostics now count only event types a check actually handles.
- Enabled-first sorting reflects runtime state rather than the saved YAML value.
- The local assistant includes sanitized, bounded recorded details in its observation summary.
- Console, staff, and Discord alert limits are independent, preventing one channel's cooldown from suppressing another.

## Validation actually performed

- OpenJDK 21 compiled selected dependency-free core classes with `javac --release 21`.
- Pure-Java simulations passed for packet-value validation, bounded/newest-first evidence, global feed behavior at the 1,000-player cap, the 2,048-player registry cap, Timer rate-window controls, MultiAura target-window handling, swing/hit correlation, readable alerts for all seven checks, and console line sanitization.
- `CheckManager` compiled with minimal Bukkit entity stubs and an event-routing smoke test passed.
- `ApexAssistant` compiled against focused project/Bukkit stubs after the latest player-evidence fallback and query-routing changes. This verifies Java type flow against the stubbed signatures, not the real Paper API.
- `AlertService` compiled against minimal stubs and channel smoke tests passed for console-with-staff-disabled and Discord independent of staff cooldown.
- `CustomizeMenu` compiled against focused Bukkit/Adventure stubs after the final GUI changes.
- `pom.xml` parsed as XML; all 13 bundled YAML resources parsed and the Maven/plugin version declarations matched.

## Not verified

- Full `mvn --batch-mode -U clean verify` and JUnit execution. Maven is not installed here and dependency resolution is unavailable.
- Full compilation against the actual Paper 1.21.11, Adventure, and PacketEvents 2.11.1 artifacts.
- Live Paper startup, packet callbacks/cancellation, GUI clicks/drags, command permissions, reload/shutdown, SQLite, or Discord webhook delivery.
- Movement physics, collision correction, combat correction, MSPT/heap profiling, or legitimate-player false-positive trials.

## Phase status

| Phase | Status |
|---|---|
| 1 — Foundation | Source present; build and Paper runtime acceptance pending. |
| 2 — Tracking/engine | Source present; full integration acceptance pending. |
| 3 — Detection | Partial: seven concrete review checks; the broader catalogue remains deferred. |
| 4 — Administration/mitigation | Alerts, GUI, local evidence assistant, and narrow malformed-packet guard present; general setbacks not implemented. |
| 5 — Verification/release | Partial local/stub tests only; Maven/JUnit, live integration, false-positive and performance gates remain open. |

Do not call this production-ready or false-positive-proof. Do not use a single signal as a ban decision.
