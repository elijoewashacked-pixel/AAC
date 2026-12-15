# APEX AC Architecture

## Runtime flow

1. Bukkit/Paper listeners capture movement and combat events on the primary server thread.
2. PacketEvents, when installed, captures selected movement/interact packets on its callback threads and copies primitive observations into bounded per-player rings.
3. `PacketDrainTask` reuses a fixed buffer to move packet observations to the primary thread once per tick.
4. `CheckManager` dispatches only to concrete registered checks that are enabled.
5. A check emits a bounded `CheckSignal`; it does not modify gameplay.
6. `ViolationPipeline` marshals off-thread signals to the primary thread, updates `ViolationEngine`, updates check totals, records `EvidenceService`, publishes alerts and asks `PunishmentManager` to evaluate policy.
7. `EvidenceService` retains a bounded in-memory history and queues optional SQLite writes on a single worker.
8. Discord webhook sends run asynchronously and are disabled by default.

## Threading boundaries

- Bukkit `Player`, `World`, block and event APIs are accessed only on the primary thread.
- PacketEvents callbacks read packet-wrapper values and write primitive records only. They must not access Bukkit state or perform blocking I/O.
- Packet observations are drained and evaluated on the primary thread.
- SQLite connection creation, schema, cleanup, inserts and close are confined to one database worker.
- Discord uses asynchronous `HttpClient.sendAsync`.
- `ApexAcAPI.registerCheck` requires the primary thread. `submitSignal` may be called from another thread; the pipeline schedules it safely while the plugin is enabled.

## Memory bounds

- Position/rotation history: 5–500 samples per player.
- Movement impulse/teleport history: fixed small rings.
- Combat action history: fixed 16–512 entries per player.
- Packet observations: fixed 32–1024 entries per player; service currently uses a 512-entry ring and a maximum tracked-player cap.
- Violation state: maximum 1,000 tracked players, 64 check scores/player, 128 recent signals/player.
- In-memory evidence: maximum 5,000 signals.
- SQLite writer queue: 2,048 tasks; rejected writes are dropped with rate-limited warning.
- SQLite retention cleanup: configurable 1–3,650 days, or disabled with `retention.enabled: false`.

These are defensive ceilings, not a promise that a given player count will fit every server. Measure actual allocation and MSPT on the target workload.

## Safety boundaries

- Detection signals are evidence, not punishment.
- Checks do not cancel or rewrite game events/packets.
- All checks are disabled by default.
- Punishment dispatcher is disabled by default, requires multiple distinct checks by default, high confidence, and configured command templates; the default command list is empty.
- No automated setback or mitigation action is currently wired.
- `Player.isOnGround()` is retained only as a client-reported flag and is explicitly documented as untrusted. It is not an authoritative movement simulator input.

## Extension API

`ApexAcAPI` is registered through Bukkit `ServicesManager`. It returns immutable check descriptors and snapshots, exposes recent evidence and violation summaries, supports main-thread registration of a custom `DetectionCheck`, and provides `submitSignal` to route custom observations through the same evidence pipeline.


## Configuration activation boundaries

The SQLite queue capacity, journal mode and busy timeout are read from `database.yml` and clamped to safe ranges. The `debug.yml` `enabled` flag is reflected in diagnostics; the detailed log-to-file/packet/movement/combat switches remain reserved scaffolding and do not currently enable extra log streams.
