> Historical record: this review/handoff was superseded by the integrated Batch 5–9 implementation. See `PROJECT_STATUS.md` and the current phase status documents for authoritative status.

# APEX AC — Phase 2 Batch 5 Handoff

Current package: Phase 1 foundation plus integrated Phase 2 Batch 5 movement tracking.

## First actions for the next developer

1. Inspect the complete source, particularly `ApexAcPlugin`, `MovementTrackingService`, and `MovementTrackerListener`.
2. Run `mvn -U clean verify` with Java 21 and the Paper 1.21.11 API dependency. Do not infer success from static inspection.
3. Fix any compile/test failures before doing new feature work.
4. Test on a disposable Paper 1.21.11 server: join/quit cleanup, normal walking/rotation, teleports across worlds, plugin warps, player velocity changes, entity knockback, explosion knockback, and plugin disable/re-enable.
5. Review the untrusted ground flag and event callback timing. Do not use the client-reported ground bit as authoritative evidence.
6. Do not add cheat checks or punishments in Batch 5.

## Batch status

- Batch 5 source integrated and statically reviewed.
- Maven/JUnit and live-server verification still required.
- Batch 6 has not started.

## Next planned batch

Batch 6 — Combat Tracking Engine. Start only after the user approves Batch 5 and the project build is verified.
