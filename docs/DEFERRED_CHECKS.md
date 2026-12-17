# Detection Model Boundaries — APEX AC 0.5.9-alpha

The 49 catalogue IDs are accounted for, but they do **not** all have active evidence models: 26 are direct check registrations, 19 are active review-only telemetry models, and FakeLag, PingSpoof, PositionSpoof and RotationSpoof are intentionally inactive with no observable input. See [MODULE_AUDIT.md](MODULE_AUDIT.md) for the full audit.

That does **not** mean every client-side feature is directly observable or that every model can identify cheating by itself. The models are intentionally review-only, disabled by default, and must be calibrated on a live Paper 1.21.11 test server before wider use.

## Client-intent limits

- AimAssist, Aimbot and TriggerBot models correlate server-observed rotations, attack packets and accepted hits. The server cannot inspect the client’s aiming algorithm, crosshair state or human-versus-software input source.
- KillAura's model correlates rapid target switching and accepted-hit bursts. Legitimate multi-opponent combat can produce similar telemetry.
- Backtrack may examine packet-arrival gaps as weak context. FakeLag and PingSpoof are intentionally inert: packet-arrival gaps and Paper's coarse `Player#getPing()` estimate cannot prove deliberate latency manipulation. Re-enable only after a defensible RTT/acknowledgement model and labelled legitimate-network testing exist.
- Hitbox reviews accepted hits where the latest sampled view ray does not intersect target bounds. Event ordering can make that view sample stale.
- Criticals checks correlate client-reported ground state with server-side support and vertical motion. They do not observe the internal client critical flag or prove that the server applied an invalid critical modifier.
- AutoBlock, AutoTotem and AutoPotion models correlate blocking, hand swaps, totem pops, hotbar changes and item-use events. They cannot inspect client macros and do not observe every possible inventory packet sequence.
- ProjectileAim records launches, impacts and entity hits. Accuracy is not proof of automated aiming.
- Private ESP overlays and freecam camera coordinates remain client-only and cannot be directly read by a Minecraft server. The 49-check catalogue does not claim to expose those private render states.

## Movement and vehicle limits

- BunnyHop and Strafe are movement/input correlation models, not full client physics simulation.
- ElytraFly only reviews sustained upward gliding motion after known impulses are excluded. Firework boosts, custom movement plugins and server timing require review.
- InvalidMovement remains active review-only for out-of-world coordinates. PositionSpoof and RotationSpoof are intentionally inert because the current packet-to-next-tick comparisons are not sequence-aligned; queue delay, teleports, packet batching and rapid manual turns can cause discrepancies.
- BoatFly, VehicleFly and EntityFly review repeated upward passenger movement by mount type. They do not simulate every collision, fluid, mount attribute, steering or 1.21.11 vehicle mechanic.
- Speed, Fly, NoFall, NoSlow, WaterWalk, Jesus, Phase, NoClip, AirJump, Spider, InventoryMove, Step, HighJump and LongJump remain narrow review heuristics. They are not a complete 1.21.11 movement simulator.

## Acceptance and safety rules

1. All checks stay disabled by default and emit review evidence only.
2. A single check signal is never sufficient for an automatic ban or setback.
3. Each model uses bounded per-player state and a cooldown to limit repeated alerts.
4. Packet-based models require the bundled PacketEvents bridge and packet module.
5. Build/test success is not live-server validation. The current source still requires Paper 1.21.11 integration tests, labelled legitimate-player negative fixtures, false-positive calibration, and MSPT/heap profiling.
6. General movement setbacks, collision correction and velocity correction remain disabled/unimplemented until a version-specific movement simulator is validated.

The models are registered implementations, not guarantees of full cheat-family coverage. A server-only anti-cheat cannot honestly claim direct detection of client-private algorithms or render state.
