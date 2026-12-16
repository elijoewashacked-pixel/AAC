# APEX Anti-Cheat Foundation Comparison

**Decision date:** 2026-12-16  
**APEX target:** Paper 1.21.11, Java 21  
**Reviewed source revisions:**

- APEX: 02f1384759ec41982984b85e2b21980f591c52e9
- VoidAC: blackowlzz/Void@a8a9bcfcfb5c060b321e607a06ee65c1052311c7
- CultAC: CultAC/CultAC@f957751f696b7dd1dfa6b644070418613b15d6cd
- Grim: GrimAnticheat/Grim@e626f1ed95114c7ea3b8f140a38d7e360bea62db

## Conclusion

Do not merge the three projects' engines or install all three anti-cheat plugins together. They share the Grim code lineage and overlapping packet, prediction, check, and setback responsibilities. Combining them would create duplicate observations and competing movement correction paths rather than three independent layers of protection.

For APEX, the recommended architecture is:

1. CultAC as the single authoritative movement-simulation runtime. Its Java movement pipeline is a distinct implementation with its own prediction context, world/collision model, uncertainty handling, and replay-oriented tests.
2. APEX as the administration, evidence, and review layer. It can ingest completed CultAC Bukkit flag events without intercepting or changing CultAC's checks.
3. Grim as the upstream reference and regression benchmark. Keep comparing protocol/version behavior and upstream fixes, but do not run a second Grim-derived simulation alongside CultAC.
4. VoidAC as a selective check reference. Review individual checks and port only distinct checks after source-level review, compatibility work, attribution, and false-positive testing. Void's current prediction runner follows the same movement-check path as Grim's; it is not a second independent movement simulator.

This is a staged integration decision, not a claim that APEX has already been replaced by CultAC's engine. The current patch adds an optional APEX-to-CultAC evidence bridge. The simulator itself remains in the CultAC plugin/runtime.

## Source comparison

| Project | What the source actually provides | Fit for APEX |
|---|---|---|
| Grim 2.0 | Mature packet-aware, latency-compensated Java movement prediction, version-specific movement/collision behavior, vehicle prediction, and a large check system. Its current code remains the reference baseline for movement correctness. | Reference implementation and benchmark, not an additional runtime when CultAC is used. |
| VoidAC | Grim-derived check framework and movement prediction path plus a broader catalogue of extra checks and operational features. Its PredictionRunner forwards to the same MovementCheckRunner pattern as Grim. | Source of individually reviewed check ideas. Avoid importing its full overlapping engine. |
| CultAC | Grim-derived plugin framework, but replaces the Grim 2.0 prediction engine with a separate 3.0-style Java simulation pipeline and replaces PacketEvents with its own packet/network pipeline. Adds a separate Bedrock simulation path through Geyser. | Strongest candidate for the one movement-simulation foundation, with a plugin API for APEX integration. |
| APEX AC | Maven/Java 21 Paper plugin with PacketEvents, Bukkit-thread movement snapshots, telemetry checks, evidence storage, staff alerts, and a deterministic evidence reviewer. It does not currently contain a complete reverse vanilla movement simulator. | Keep the APEX evidence/administration features; do not mistake its snapshot heuristics for a full physics engine. |

### Important compatibility differences

- APEX currently builds with Maven and Java 21. CultAC is a multi-module Gradle project with a JDK 25 build toolchain and Java 21 release targets. Its loader/runtime packaging, custom packet pipeline, and internal player/world model are not drop-in source folders for APEX.
- CultAC's prediction engine expects Cult-owned compensated state and client transaction/tick boundaries. APEX's current Bukkit MovementTrackingService snapshots are collected on the primary server thread and cannot safely stand in for that packet-time state.
- CultAC documents Paper 1.21.11 support. Its repository also documents limits and incomplete validation areas, especially for some Bedrock behavior. No source review can establish zero false positives.
- CultAC's Bukkit legacy FlagEvent is fired asynchronously. The bridge therefore copies only immutable event values and sends a CheckSignal through APEX's existing thread-safe pipeline. It does not call Bukkit player/world APIs from the event callback.
- CultAC's Paper plugin advertises the GrimAC compatibility alias. Running CultAC alongside Grim or another Grim-derived full anti-cheat is not the architecture chosen here.

## Implemented in this branch

The optional bridge uses the Grim-compatible API versions that the reviewed CultAC source declares:

- ac.grim.grimac:GrimAPI:1.6.0.9
- ac.grim.grimac:grim-bukkit-internal:1.6.0.9

Both are Maven provided dependencies: APEX compiles against the API, while CultAC supplies the runtime implementation. CultAC is an optional Paper soft dependency; the bridge bootstrap is loaded reflectively only when CultAC is installed and the bridge is enabled.

The bridge:

- listens only for completed CultAC Bukkit FlagEvent events;
- never cancels the event or changes packets, setbacks, or punishments;
- does not treat every raw prediction offset as a flag;
- namespaces check IDs as cultac.<stable-check-key>;
- rate-limits duplicate player/check events to one per two seconds;
- bounds its cooldown table to 4,096 keys and prunes stale entries;
- labels imported evidence as external and does not copy CultAC violation levels into APEX violation levels;
- is disabled by default at integrations.yml -> cultac-bridge.enabled.

To trial the bridge, install a compatible CultAC build on the same Paper server, set CultAC's observe-only: true, then explicitly set APEX's cultac-bridge.enabled: true and restart. APEX then stores CultAC signals in its own evidence pipeline. Use the two plugins' staff tools to compare observations. Turning on the bridge does not activate APEX's own checks or enable punishments.

## False-positive and release gates

No zero-false-positive claim is made. CI unit tests establish code regression behavior, not real-world detection accuracy.

Before enabling any enforcement or setbacks, the project still needs:

1. Successful CI compilation and unit tests for the APEX branch.
2. A live Paper 1.21.11 startup test with CultAC and APEX installed together.
3. Event lifecycle tests: join/quit/reload/disable, bridge disabled, CultAC absent, and CultAC present.
4. Observe-only sessions covering ordinary movement, sprint/jump, stairs/slabs, liquids, elytra, vehicles, knockback, block changes, teleports, high ping, and reduced TPS.
5. A labelled legitimate-player test set and separately labelled controlled test cases. Track false-positive rate per check and per session; do not turn an evidence-support score into a probability.
6. Performance profiling under expected player counts.

All APEX checks and mitigation must stay disabled by default until each individual check passes those gates. CultAC's own observe-only mode should be used during the initial comparison. APEX must not automatically punish based on imported CultAC evidence.

## Licensing and attribution

The reviewed upstream projects are GPL-family projects, and APEX's POM declares GPL-3.0-only. This bridge links to public Cult/Grim API artifacts but does not copy their movement engine source files. Any future source-port from Grim, VoidAC, or CultAC must retain required copyright notices, source attribution, and compatible license terms; add the upstream notices before distributing such a port.
