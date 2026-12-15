# APEX AC — AI Handoff (0.5.4-alpha)

## Fixed project targets

- Minecraft Java 1.21.11 / Paper 1.21.11
- Java 21 / Maven
- PacketEvents 2.11.1 optional dependency
- Preserve package namespace `com.apexac`

## Actual check inventory

Exactly seven concrete checks are registered: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, and `timer`. Every check is disabled by default. Other YAML keys are planning placeholders, not implementations.

Every check declares whether it consumes swing, confirmed-hit and/or packet events. `CheckManager` calls only supported handlers, so event counters are relevant to each concrete check. A failure disables only that check and logs its exception.

## 0.5.4-alpha source state

- Human-readable console/staff/Discord alerts by default, each with an independent switch/rate limiter. One channel's cooldown must not suppress another.
- `/apexac customize [search]`: category filters, name/actually-enabled/category sorting, pages, module toggles, and real-check toggles. Unimplemented checks remain read-only.
- `/apexac ai <question>`: local deterministic evidence assistant; summarizes actual recent signals, sanitized recorded details, player observations and current runtime state. It is not a generative LLM and makes no external calls.
- `/apexac checks`: check state, relevant event dispatch counts, per-check accepted signals and internal failures.
- `/apexac mitigation packet-validation on|off`: narrow optional cancellation of clearly malformed movement-packet values at PacketEvents receive time. Off by default.
- Global recent-signal history is bounded and independent of per-player score capacity. Per-player check state and violation records are capped.

## Important limitations

- Do not add fake/empty detectors to inflate check counts.
- There is no complete 1.21.11 movement physics simulator, so no movement setbacks/collision corrections are implemented.
- Do not use `Player#getPing()` as an anti-cheat latency/rewind allowance.
- No zero-false-positive claim. Heuristics require controlled legitimate-player testing.
- Local assistant != cloud AI. Do not describe it as a generative AI.

## Required next steps

1. Run `mvn --batch-mode -U clean verify` on JDK 21 with Maven repositories reachable.
2. Resolve all compile/JUnit failures against Paper 1.21.11 / PacketEvents 2.11.1.
3. On an isolated Paper server, test `/apexac customize` filters/sorts/page navigation, toggles, permission revocation while open, and config persistence.
4. Verify plain console/staff alert delivery and Discord route independently.
5. With PacketEvents connected, confirm movement/attack packet callbacks and test malformed-packet cancellation only in a disposable environment.
6. Run legitimate-play negative controls and document each false-positive case before enabling checks or enforcement.
7. Profile MSPT, heap, allocations and shutdown/reload behavior under representative player load.

Do not mark Phase 3, 4 or 5 complete until those tests pass. Never claim build/runtime success that was not executed.
