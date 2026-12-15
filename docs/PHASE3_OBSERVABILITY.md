# Client Modification Observability — APEX AC 1.21.11

## Block ESP

A block ESP highlight is a client-side rendering overlay. The server does not receive a packet saying that the client outlined a block, so APEX AC cannot directly detect the visual feature. A server may validate suspicious consequences—out-of-range block interactions, interactions through solid collision shapes, or statistically unusual mining patterns—but those are indirect signals and must not be presented as definitive ESP detection. Ordinary resource searching, branch mining and knowledge of world generation are legitimate explanations.

## TriggerBot and modern combat timing

The server cannot directly observe the client's crosshair state or whether an attack was initiated by a person or an automation module. It can observe movement/rotation packets, entity-attack packets, accepted damage events, weapon/item context and server-side state.

For modern 1.21.11 combat, distinguish **attack attempts** from **accepted hits/damage**. A client can send repeated attack attempts while the server's combat cooldown prevents additional damage. Raw CPS alone is therefore not a reliable modern-PvP detection rule. Correlate attack intent, accepted hits, item context, target state and packet timestamps; use evidence only when several independent signals agree.

Do not create humanized timing rules or a client-side attack automation routine as part of APEX AC. For authorized validation, use deterministic test fixtures that inject synthetic timing sequences into the server-side check pipeline and assert the expected evidence outcome.

## Evasion and blind spots

The client can vary input timing and rotations, while network jitter changes packet arrival times. The server must not equate packet-arrival intervals with exact client input times. It should use long bounded windows, account for packet gaps/bursts, and avoid a ban or setback from a single timing anomaly.

## 1.21.11 Paper API notes

- Paper's `Player#getPing()` is an application-layer latency estimate and its Javadoc explicitly says not to use it for anti-cheat decisions.
- `World#rayTraceBlocks` uses precise block collision shapes and may load chunks; keep ray length short and only call it on relevant confirmed interactions.
- `Player#isOnGround()` is documented as client-controlled/unreliable; use it as context only, not ground truth.
