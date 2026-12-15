# APEX AC — Project Handoff (0.5.4-alpha)

## Fixed targets

- Minecraft Java Edition 1.21.11
- Paper 1.21.11
- Java 21
- Maven
- Server allocation: 11 GB total RAM
- Artifact: `com.apexac:apex-ac:0.5.4-alpha`

## Actual source state

- Phase 1 foundation and Phase 2 tracking/pipeline source are present; full dependency build and server acceptance remain pending.
- Phase 3 has seven concrete registered review checks: `reach`, `autoclicker`, `noswing`, `multiaura`, `wallhit`, `packet-sanity`, and `timer`. Other configured check names are planning entries, not working detectors. All checks are disabled by default.
- Check implementations explicitly declare swing/hit/packet event capabilities. `CheckManager` dispatches only supported event types so counters represent the events a check can actually consume.
- Phase 4 includes plain-language alerts, SQLite evidence, optional Discord, searchable/sortable GUI, local evidence assistant, and narrow optional malformed-packet cancellation. Movement setbacks and broad combat/movement mitigation are not implemented.
- Phase 5 includes selected pure-Java core/helper/alert simulations and focused stub compilations for the GUI and local evidence assistant, plus earlier dispatcher/alert stub smoke tests. Maven/JUnit, full Paper/PacketEvents compilation, live runtime, false-positive trials and performance profiling remain outstanding.

## 0.5.4-alpha additions

- Plain-language console/staff/Discord alerts by default; alert-channel switches and rate limiters are independent.
- `/apexac customize [search]` supports category filters, pagination, Name A-Z / actually-enabled-first / Category sorting, and concrete check/module toggles. Planned entries remain read-only.
- `/apexac ai <question>` is a local evidence analyst, not a generative LLM. It reports real recent signals, recorded details and runtime status without remote upload.
- `/apexac checks` shows runtime check state, relevant event dispatches, per-check accepted-signal count and errors.
- `/apexac mitigation packet-validation on|off` optionally cancels malformed movement-packet fields using PacketEvents. This is narrow protocol validation, not a movement setback simulator.
- Global recent-signal retention is independent of the per-player score cap; all per-player histories/score maps remain bounded.

## First build/test step on a machine with Maven/network access

```bash
mvn --batch-mode -U clean verify
```

Resolve actual compile/JUnit failures against Paper 1.21.11 / PacketEvents 2.11.1 before testing on an isolated Paper server.

## Non-negotiable engineering rules

1. Preserve package `com.apexac`; inspect source before every change.
2. Verify exact Paper/PacketEvents API signatures before using them.
3. Never register placeholder or empty checks.
4. Keep checks, packet cancellation and punishments disabled by default.
5. Never use `Player.isOnGround()` as authoritative ground truth.
6. Never use `Player#getPing()` as an anti-cheat RTT correction.
7. Model latency/jitter, TPS, teleport, knockback, collision, attributes, effects, fluids, mounts and world changes before movement enforcement.
8. Keep player buffers, signal history, queues and persistence bounded.
9. Keep Bukkit operations on the primary thread; database and HTTP I/O off-thread.
10. No zero-false-positive or production-readiness claim without controlled live testing.
