# Local Core Simulation Report — 0.5.2-alpha

**Scope:** deterministic simulation of pure-Java helper components only. This is not a Paper server simulation and does not verify Bukkit events, PacketEvents callbacks, plugin loading, GUI behavior, or real player physics.

## Command executed

The selected pure-Java classes and `/tmp/ApexCoreSimulation.java` were compiled with the installed Java 21 compiler and then executed. The temporary harness is not part of the distributable plugin source.

## Results

- PASS — ordinary movement update control at 20 samples/second did not meet the timer check's minimum-sample gate.
- PASS — sustained 30 samples/second over a five-second window crossed the current review threshold (30.0/s measured).
- PASS — swing-before-hit and hit-before-swing event orderings correlated within the two-tick window.
- PASS — repeated unmatched hits accumulated evidence only after the correlation window expired.
- PASS — multi-target window counted distinct player IDs, ignored duplicate targets, and reset outside its two-tick window.
- PASS — fixed packet ring retained the newest 32 of 40 samples, preserved order, and did not replay drained samples.
- PASS — violation engine retained two distinct check IDs and accumulated the associated review score.
- PASS — staff alert cooldown rejected a too-early repeat and permitted a later alert.

## Not covered

- No client, fake player, Paper world, actual entity collision, or packet socket was simulated.
- No checks against Grim or any other anti-cheat were run.
- No proof of detection coverage or false-positive rate is claimed.
- GUI opening/clicking, YAML persistence failure recovery, PacketEvents 2.11.1 runtime behavior, database, Discord, and plugin lifecycle remain untested.

The full Maven/JUnit build was not run: Maven is not installed in this environment, and outbound DNS resolution for Maven Central failed. The real acceptance test remains `mvn --batch-mode -U clean verify` followed by the isolated Paper 1.21.11 test checklist.
