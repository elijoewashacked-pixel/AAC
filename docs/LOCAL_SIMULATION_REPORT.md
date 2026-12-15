# Local Java Simulation Report — APEX AC 0.5.4-alpha

**Scope:** selected dependency-free Java classes, focused helper-window simulations, and small API-stub smoke tests. This is not a live Paper server, a modified Minecraft client, PacketEvents runtime, or full physics simulation.

## Environment and build limits

- OpenJDK 21.0.12.
- Selected source compiled with `javac --release 21`.
- Maven is not installed in this environment. The complete Maven/JUnit build and dependency resolution were not run.

## Executed simulations

### Packet, evidence, and registry core — 9 assertions passed

1. A normal finite movement sample is accepted.
2. NaN and infinite coordinates are rejected.
3. An out-of-range pitch value is rejected.
4. Non-movement packet samples are ignored by the movement validator.
5. The global evidence feed returns newest-first and stays capped at 256 signals.
6. A global signal remains visible when the per-player score table reaches its 1,000-player cap.
7. Check-registry per-player state stays capped at 2,048 players.
8. All seven registered check IDs produce plain-language alerts that explicitly say a flag is not proof.
9. Console alert text neutralizes newline injection in a player name.

### Detection helper windows — 12 assertions passed

- A five-second 20 updates/second fixture does not reach the Timer check's 122-sample minimum, so it yields no review-rate result.
- A sustained 30 updates/second fixture calculates approximately 30.0/s and exceeds the configured 26/s review threshold.
- Duplicate/out-of-order timestamps are rejected.
- MultiAura target counting removes duplicate target IDs, counts distinct targets, and resets on expiry or out-of-order ticks.
- Swing-before-hit and swing-after-hit callbacks correlate inside the two-tick window.
- Unmatched hits only add to the miss count after the correlation window expires.

### Alert delivery and assistant smoke tests

- `AlertService` compiled against minimal Bukkit/config/Discord stubs. Console delivery worked while staff chat was disabled; Discord delivery remained independent of staff cooldowns.
- `ApexAssistant` compiled against focused project/Bukkit stubs and summarized a real recorded signal plus sanitized detail. Its answer explicitly says a signal is not proof.
- `CheckManager` was previously compiled against minimal Bukkit stubs; the dispatcher smoke test confirmed only declared event handlers execute and the counters track those events.
- `CustomizeMenu` was previously compiled against focused Bukkit/Adventure stubs after search/sort/GUI changes.

### Configuration/package consistency

- `pom.xml` parsed as valid XML.
- All 13 YAML resources parsed successfully.
- Maven and plugin version declarations both equal `0.5.4-alpha`.
- Source archive integrity was checked with `unzip -t`.

## Not verified

- `mvn --batch-mode -U clean verify` and JUnit execution.
- Compilation against the actual Paper 1.21.11, Adventure, and PacketEvents 2.11.1 artifacts.
- Live Paper startup, command permissions, GUI interactions, reload/shutdown, PacketEvents packet reception, or packet cancellation.
- Actual cheat clients or all positive/negative cheating scenarios.
- Legitimate-player false-positive rates, movement physics, collision correction, combat correction, performance, database persistence, or real Discord HTTP delivery.

## Implementation scope

Seven concrete review checks are registered: Reach, AutoClicker, NoSwing, MultiAura, WallHit, PacketSanity, and Timer. Every check is disabled by default. Other configuration entries are planning placeholders, not detectors.

Alerts are plain-language by default and explicitly say that a warning is not proof. `/apexac ai <question>` is a local deterministic evidence assistant, not a remote generative model; it reports data already recorded by APEX.

The only mitigation implemented is opt-in PacketEvents cancellation of clearly malformed movement packet values. General movement setbacks, collision correction, and broad combat correction are not implemented.

This archive is a **source-only alpha**, not a built/accepted production JAR. No false-positive-free guarantee is possible.
