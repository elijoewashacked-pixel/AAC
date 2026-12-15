# Phase 1 batch map

This consolidated source tree contains the Phase 1 foundation across the four planned batches.

## Batch 1 — Core foundation
- `src/main/java/com/apexac/ApexAcPlugin.java`
- `src/main/java/com/apexac/check/Check.java`
- `src/main/java/com/apexac/check/CheckCategory.java`
- `src/main/java/com/apexac/check/AbstractCheck.java`

## Batch 2 — Configuration, tracking and managers
- `src/main/java/com/apexac/config/ConfigManager.java`
- `src/main/java/com/apexac/player/PlayerSession.java`
- `src/main/java/com/apexac/player/PlayerTracker.java`
- `src/main/java/com/apexac/check/CheckRegistry.java`
- `src/main/java/com/apexac/mitigation/MitigationPolicy.java`
- `src/main/java/com/apexac/diagnostics/DiagnosticsService.java`

## Batch 3 — Commands, listeners and utilities
- `src/main/java/com/apexac/command/ApexAcCommand.java`
- `src/main/java/com/apexac/listener/PlayerLifecycleListener.java`
- `src/main/java/com/apexac/util/MessageFormatter.java`

## Batch 4 — Build, resources and documentation
- `pom.xml`
- `src/main/resources/plugin.yml`
- 12 YAML configuration resources
- `README.md`, `docs/PHASE1_STATUS.md`, `docs/VALIDATION_REPORT.md`, `docs/AI_HANDOFF.md`
- `.github/workflows/build.yml`

## Source reconstruction note

The original Batches 1 and 3 code exports were not present as standalone files in the workspace, while the available Batch 2 text was an earlier snapshot. The consolidated source therefore uses the approved architecture and subsequent review corrections, but it is a normalized reconstruction rather than a byte-for-byte merge of each earlier pasted batch. Keep any local copies for comparison before replacing an existing project.
