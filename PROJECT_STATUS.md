# APEX AC — Project Status (1.0.0-beta)

**Status:** 1.0.0-beta review build with 49 catalogue IDs (26 direct partial checks, 19 review-only telemetry models, 4 intentionally inactive network/spoof models); not production-certified. Maven `clean verify` passed on Java 21 in GitHub Actions run #257 (`dc7d991`): 112 tests passed with 0 failures/errors/skips, and the shaded JAR artifact was uploaded. Live Paper 1.21.11 validation, false-positive calibration, performance profiling, and movement/vehicle physics validation remain required. PingSpoof telemetry is deliberately inert: packet-arrival gaps and Paper's coarse ping estimate are not sufficient evidence of manipulation. No complete version-specific physics simulator or zero-false-positive guarantee exists.

**Target:** Paper 1.21.11 · Java 21 · Maven · 11 GB total server allocation  
**Release state:** source beta candidate. It is not production-ready; a live Paper acceptance test has not been run.

## Actual implementation

### Detection

The 49 catalogue IDs are accounted for, but they are not 49 complete detectors: 26 direct registrations remain Partial, 19 telemetry models are Review-only, and FakeLag/PingSpoof/PositionSpoof/RotationSpoof are Disabled because it has no defensible active input. All default OFF. See `docs/MODULE_AUDIT.md` for each module's inputs, dependencies, gaps, tests and status.

Each check declares the event types it actually consumes. The dispatcher invokes only those handlers, so the per-check event counters no longer count irrelevant no-op callbacks. Check exceptions are isolated: the failing check is disabled and its error is logged once.

### Alerts and evidence assistant

- Default console and staff alerts use plain language, identify the player and possible behavior, and say the signal is not proof.
- Console, staff, and Discord delivery use independent switches/limits. A staff cooldown must not suppress Discord or console delivery.
- Detailed console mode (`detailed-messages: true`) adds structured fields; simple mode remains the default.
- `/apexac ai <question>` is a deterministic local evidence assistant, not a remote generative model. It can explain recent observations, recorded details, player evidence, active checks, and mitigation state. It does not upload player data.
- `/apexac ai review <player>` now has an implemented player-specific review path. It summarizes recent evidence, independent check/category support and reasons, then forecasts near-term signal activity from two rolling 30-second windows. The forecast is a signal-volume trend, not a cheating probability or intent classifier.
- Every accepted signal is passed through the automatic flag reviewer before staff/Discord delivery. Staff can receive rate-limited notices for `LIKELY_GENUINE` or `INCONCLUSIVE` results; inconclusive messages are labelled NEEDS REVIEW. Further signal-driven notices may recur after the five-second reviewer retry interval, subject to separate per-player and global staff alert limits. There is no permanent per-episode broadcast latch. Discord remains limited to `LIKELY_GENUINE`; console shows held/approved review decisions and the actual staff send outcome/reason. Review recomputation is limited to 2.5 Hz per player and 100 Hz globally, short event bursts receive one deferred review, and state is capped at 1,024 players. Staff can opt out persistently with `/apexac alerts personal on|off`.
- `/apexac checks` reports running state, relevant event dispatches, accepted signals, and handler failures.

### GUI

`/apexac customize [search]` provides search, category filters, pagination, and Name A-Z / Actually-enabled-first / Category sorting. Actually-enabled-first uses live check state. Modules with observable inputs can be toggled; review-only entries are explicitly labelled, and FakeLag, PingSpoof, PositionSpoof and RotationSpoof are view-only and disabled. Icons reflect runtime enabled state. The GUI also provides category master switches.

### Mitigation

- Optional PacketEvents receive-time validation can cancel movement packets containing non-finite or clearly out-of-range position/rotation values. It is disabled by default and requires a running PacketEvents bridge.
- Block-collision correction is enabled by default on new installations and can revert a short move only when the translated server hitbox newly overlaps an already-loaded block collision shape. Existing saved settings are preserved. It skips teleports, recent external impulses, flight/vehicle/glide/swim/climb/riptide/liquid contexts, exempt players, missing movement history and unknown/unloaded chunks. The guard is separately configurable; existing installations with the old disabled setting must enable it with `/apexac mitigation collision-correction on`.
- Optional extreme direct-Reach mitigation cancels only direct `ENTITY_ATTACK` PvP hits far beyond the current interaction range plus a conservative margin. It requires stable reported ping/TPS, sufficient movement history and no recent teleport/impulse; uncertainty fails open. It does not perform historical target rewind or Hitbox validation and is disabled by default.
- Commands: `/apexac mitigation status`, `/apexac mitigation packet-validation on|off`, `/apexac mitigation collision-correction on|off`, and `/apexac mitigation combat-reach on|off`.
- General movement setbacks, full velocity correction and broad combat interaction cancellation are not implemented. No validated 1.21.11 movement simulator is included; this is not Grim-equivalent enforcement. The collision guard requires live testing before operational use.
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

## 1.0.0-beta automatic-review gate

- Staff/Discord alert delivery is gated by the automatic reviewer inside `ViolationPipeline`; the previous raw `AlertService.publish` entry point cannot bypass the gate.
- Likely-false-positive signals remain stored with a console `AUTO_REVIEW` hold; inconclusive signals remain stored and can produce rate-limited staff-only NEEDS REVIEW notices.
- Likely-genuine and inconclusive signals can trigger staff send attempts; inconclusive notices are labelled NEEDS REVIEW. Subsequent signal-driven attempts are spaced at least five seconds apart and also pass the per-player alert limiter. Attempts are not permanently latched after the first send, so later flags can recur after cooldown. Discord remains likely-genuine only. Bukkit exposes no client acknowledgement; the console reports whether the server-side send call succeeded and why it was skipped.
- Player quit removes the automatic reviewer state. The LRU hard cap remains a second bound.
- `/apexac checks` includes review counters for quick operation diagnostics.

## Patch-local validation actually performed

- The earlier 24-entry registry note was stale. The current source audit counts 49 catalogue IDs: 26 direct check registrations, 19 active review-only telemetry models and four inactive network/spoof entries.
- Latest Java 21 GitHub Actions run #257 at commit `dc7d991` completed Maven `clean verify`: 112 tests passed, 0 failures, 0 errors and 0 skipped. The shaded JAR artifact upload succeeded. Local Maven execution and live Paper testing were not performed.
- OpenJDK 21 pure-Java checks are run against the dependency-free movement-rule helper; results are recorded in the accompanying patch report.
- Parsed `pom.xml` as XML and parsed all bundled YAML resources; duplicate keys and plugin/POM version mismatches are checked before packaging.

## Not verified

- Live Paper startup, packet callbacks/cancellation, GUI clicks/drags, command permissions, reload/shutdown, SQLite, or Discord webhook delivery.
- Live behavior of the new block-collision correction, movement physics, combat correction, MSPT/heap profiling, and legitimate-player false-positive trials.

## Phase status

| Phase | Status |
|---|---|
| 1 — Foundation | Source present; build and Paper runtime acceptance pending. |
| 2 — Tracking/engine | Source present; full integration acceptance pending. |
| 3 — Detection | All 49 catalogue IDs are accounted for (26 Partial, 19 Review-only, 4 Disabled); no module is certified Complete. Direct client-intent observability and complete version-specific physics remain limited and require live validation. |
| 4 — Administration/mitigation | Alerts, GUI, local evidence review/forecast, malformed-packet guard and opt-in narrow block-collision correction present; general physics setbacks remain unimplemented. |
| 5 — Verification/release | CI Maven build passes in run #257 (`dc7d991`), 112 tests pass; live integration, false-positive and performance gates remain open. |

Do not call this production-ready or false-positive-proof. Do not use a single signal as a ban decision.

## Detection expansion note

The current working tree adds five concrete review-only movement checks: `airjump`, `spider`, `inventorymove`, `jesus`, and `noclip`. They are wired through `CheckBootstrap`, disabled by default in `movement.yml`, and have plain-language alert descriptions plus deterministic predicate tests. They remain preliminary and require live Paper 1.21.11 validation.
