## Detection expansion patch (for 0.5.9-alpha)

- Added concrete review-only `airjump`, `spider`, and `inventorymove` checks and registered all three in `CheckBootstrap`.
- Added plain-language alert titles/reasons and kept each new config switch OFF by default.
- Added deterministic movement predicate tests plus local positive/negative event-handler smoke fixtures.
- Updated the current implemented/deferred check catalogues and Phase 3 status.
- This patch does not complete the entire anti-cheat catalogue; advanced combat, movement physics, vehicle, spear and client-only checks remain deferred.

# Changelog

## 0.5.9-alpha — Automatic pre-broadcast flag review

- Wired the local evidence reviewer directly into the ViolationPipeline so every accepted signal is retained and considered automatically before staff/Discord alert delivery.
- Staff and Discord now receive only a `LIKELY_GENUINE` review episode; `INCONCLUSIVE` and `LIKELY_FALSE_POSITIVE` signals are held from those channels, never deleted from evidence.
- Console diagnostics show `AUTO_REVIEW` decisions and the reason a signal was held or approved, subject to the existing bounded console rate limiter.
- Added per-player review throttling (at most 2.5 review calculations/second), a hard global cap of 100 full reviews/second, lazy recent-history snapshots, a 1,024-player LRU state cap, one coalesced deferred review after event bursts, and one staff broadcast per evidence episode with a five-second retry when no eligible staff recipient receives it.
- Added `/apexac checks` automatic-review counters and player-quit cleanup for reviewer state.
- Added regression tests for inconclusive gating, likely-false-positive gating, corroborated approval, duplicate-broadcast prevention, per-player and global review throttling, retry spacing, history-provider failure, quiet-window episode reset, and state-cap behavior.
- The reviewer is still a deterministic heuristic, not a trained ML model. Synthetic fixtures calibrate expected paths; real labelled server sessions are still required to measure false-positive/false-negative rates. No automatic punishment is triggered by reviewer verdicts.

## 0.5.8-alpha — Evidence-based flag review

- Added a local, deterministic `FlagReviewEngine` with three outcomes: likely genuine flag, likely false positive, and inconclusive.
- Added `/apexac ai review <player>`; player-specific flag explanations and latest-observation summaries also include the review.
- Captures ping estimate and rolling server TPS when a signal enters the main-thread evidence pipeline; preserves the legacy nine-argument `CheckSignal` constructor.
- Deduplicates same-check observations from the same server tick and limits reviews to a bounded two-minute evidence window.
- Uses confidence thresholds matched to the current checks' actual emitted ranges, with repeated independent checks and stable recorded context required for a likely-genuine result; degraded isolated evidence may be marked likely false positive; otherwise defaults to inconclusive.
- Reports which checks contributed to the review and resolves player names as exact username tokens to avoid reviewing a similarly named player.
- Added regression coverage for corroboration, lag-confounded evidence, duplicate events, stale signals, missing context, and player isolation.
- The evidence-support score is not a cheating probability. The reviewer is not a trained ML model, does not upload data, and never punishes.

## 0.5.7-alpha

- Registered five additional concrete review checks: `fastattack`, `nofall`, `noslow`, `waterwalk`, and `phase`.
- Added fall-distance context to immutable movement snapshots.
- Fixed NoFall state so normal landings disarm the previous fall episode.
- Changed WaterWalk to count distinct observed ticks, preserve cooldown after a signal, and reset cleanly across event gaps.
- Added NoSlow exclusions for sprint transitions and high-slipperiness support blocks.
- Removed per-hit temporary array allocation from FastAttack's bounded window pruning.
- Added deterministic movement-rule regression tests and corrected the implemented/deferred check documentation.
- Added plain-language alert titles and explanations for all fourteen registered check IDs.
- Preserved source compatibility for the previous `MovementStateSnapshot` constructor shape and strictly capped cooldown-sample storage.
- All checks remain disabled by default; no general movement setback or automated punishment is enabled.

## 0.5.6-alpha

- Added a runtime fault latch for checks that throw internal exceptions.
- Prevented config reloads from silently re-enabling faulted checks.
- Added sanitized fault reasons to `/apexac checks` and the customization GUI.
- Explicit GUI re-enable clears the fault latch while retaining the historical error counter.
- Added regression coverage for fault, reload, and explicit re-arm behavior.

## 0.5.5-alpha

- Configured PacketEvents 2.15.1 as a compile dependency with Maven shading and unique APEX relocation namespaces.
- Added PacketEvents lifecycle management and duplicate standalone-plugin guard.
- Added opt-in `speed` and `fly` review-only movement checks.
- Added movement event dispatch and movement callback diagnostics.
- Kept general movement setbacks and high-uncertainty checks deferred.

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
