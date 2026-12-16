# APEX AC — Project Status (0.5.9-alpha)

**Status:** Expanded review alpha; not production-certified. The source POM configures PacketEvents 2.15.1 as a compile dependency with Shade relocation; lifecycle setup is implemented. The final shaded JAR has not been built or inspected here. Seventeen concrete checks are registered, including preliminary movement and combat review heuristics. No general movement simulator, broad combat model, vehicle simulator, or zero-false-positive guarantee exists. Full Maven build and live Paper 1.21.11 validation remain required.

**Target:** Paper 1.21.11 · Java 21 · Maven · 11 GB total server allocation  
**Release state:** source-only alpha. It is not production-ready; a full Maven build and live Paper acceptance test have not been run in this environment.

## Actual implementation

### Detection

Seventeen concrete checks are registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `fastattack`, `packet-sanity`, `timer`, `speed`, `fly`, `nofall`, `noslow`, `waterwalk`, `phase`, `airjump`, `spider`, and `inventorymove`. They are opt-in and disabled by default. Other YAML entries are planning placeholders and are not detectors. See `docs/IMPLEMENTED_CHECKS.md` and `docs/DEFERRED_CHECKS.md`.

Each check declares the event types it actually consumes. The dispatcher invokes only those handlers, so the per-check event counters no longer count irrelevant no-op callbacks. Check exceptions are isolated: the failing check is disabled and its error is logged once.

### Alerts and evidence assistant

- Default console and staff alerts use plain language, identify the player and possible behavior, and say the signal is not proof.
- Console, staff, and Discord delivery use independent switches/limits. A staff cooldown must not suppress Discord or console delivery.
- Detailed console mode (`detailed-messages: true`) adds structured fields; simple mode remains the default.
- `/apexac ai <question>` is a deterministic local evidence assistant, not a remote generative model. It can explain recent observations, recorded details, player evidence, active checks, and mitigation state. It does not upload player data.
- Every accepted signal is now passed through the automatic flag reviewer before staff/Discord delivery. Only `LIKELY_GENUINE` episodes can broadcast; console shows held/approved review decisions. Review recomputation is limited to 2.5 Hz per player and 100 Hz globally, short event bursts receive one deferred review, and state is capped at 1,024 players.
- `/apexac checks` reports running state, relevant event dispatches, accepted signals, and handler failures.

### GUI

`/apexac customize [search]` provides search, category filters, pagination, and Name A-Z / Actually-enabled-first / Category sorting. Actually-enabled-first uses live check state. Only registered checks can be toggled; unimplemented entries are read-only barriers. The GUI also provides module switches.

### Mitigation

- Optional PacketEvents receive-time validation can cancel movement packets containing non-finite or clearly out-of-range position/rotation values. It is disabled by default and requires a running PacketEvents bridge.
- Commands: `/apexac mitigation status` and `/apexac mitigation packet-validation on|off`.
- General movement setbacks, collision correction, velocity correction, and broad combat interaction cancellation are not implemented. No validated 1.21.11 movement simulator is included; this is not Grim-equivalent enforcement.
- Punishments remain disabled by default and have no default commands.

## 0.5.7-alpha correctness improvements

- Registered five additional concrete checks: FastAttack, NoFall, NoSlow, WaterWalk, and Phase. All remain opt-in and review-only.
- Fixed FastAttack window pruning to reuse a bounded scratch buffer instead of allocating on every accepted hit.
- NoFall now clears an armed fall episode after a normal landing, preventing a later unrelated fall from being linked to the previous episode.
- WaterWalk counts distinct observed movement ticks only and retains cooldown state after an alert.
- NoSlow excludes sprint transitions and high-slipperiness surfaces to reduce momentum-related false positives.
- Added deterministic tests for fall-reset, landing reset, water-surface sample, distinct-tick counting, and item-use threshold rules.

## 0.5.5-alpha correctness improvements

- Global recent-signal history remains useful even when per-player score storage reaches its cap.
- Per-player violation state is bounded; the registry and global evidence feed have fixed caps.
- Check event dispatch is capability-based, and diagnostics now count only event types a check actually handles.
- Enabled-first sorting reflects runtime state rather than the saved YAML value.
- The local assistant includes sanitized, bounded recorded details in its observation summary.
- Console, staff, and Discord alert limits are independent, preventing one channel's cooldown from suppressing another.

## 0.5.9-alpha automatic-review gate

- Staff/Discord alert delivery is gated by the automatic reviewer inside `ViolationPipeline`; the previous raw `AlertService.publish` entry point cannot bypass the gate.
- Inconclusive and likely-false-positive signals remain stored, with a console `AUTO_REVIEW` line explaining the hold.
- A likely-genuine episode attempts one staff notification; if no eligible staff recipient receives it, subsequent signal-driven retries are spaced at least five seconds apart. A successful delivery marks the episode as notified.
- Player quit removes the automatic reviewer state. The LRU hard cap remains a second bound.
- `/apexac checks` includes review counters for quick operation diagnostics.

## Patch-local validation actually performed

- Verified the 17 registry entries against the concrete check classes and config keys for the current local detection-expansion working tree.
- Added deterministic JUnit regression tests for movement-rule predicates (fall reset, normal landing disarm, distinct observed ticks, water-surface sample bounds, and item-use speed thresholds). The JUnit suite was not executable in this environment because Maven and resolved test dependencies are unavailable.
- OpenJDK 21 pure-Java checks are run against the dependency-free movement-rule helper; results are recorded in the accompanying patch report.
- Parsed `pom.xml` as XML and parsed all bundled YAML resources; duplicate keys and plugin/POM version mismatches are checked before packaging.

## Not verified

- Full `mvn --batch-mode -U clean verify` and JUnit execution. Maven is not installed here and dependency resolution is unavailable.
- Full compilation against the actual Paper 1.21.11, Adventure, and PacketEvents 2.15.1 artifacts.
- Live Paper startup, packet callbacks/cancellation, GUI clicks/drags, command permissions, reload/shutdown, SQLite, or Discord webhook delivery.
- Movement physics, collision correction, combat correction, MSPT/heap profiling, or legitimate-player false-positive trials.

## Phase status

| Phase | Status |
|---|---|
| 1 — Foundation | Source present; build and Paper runtime acceptance pending. |
| 2 — Tracking/engine | Source present; full integration acceptance pending. |
| 3 — Detection | Partial: seventeen concrete review checks; the broader catalogue remains deferred. |
| 4 — Administration/mitigation | Alerts, GUI, local evidence assistant, and narrow malformed-packet guard present; general setbacks not implemented. |
| 5 — Verification/release | Partial local/stub tests only; Maven/JUnit, live integration, false-positive and performance gates remain open. |

Do not call this production-ready or false-positive-proof. Do not use a single signal as a ban decision.

## Detection expansion note

The current working tree adds three concrete review-only movement checks: `airjump`, `spider`, and `inventorymove`. They are wired through `CheckBootstrap`, disabled by default in `movement.yml`, and have plain-language alert descriptions plus deterministic predicate tests. They remain preliminary and require full Maven/JUnit and live Paper 1.21.11 validation.
