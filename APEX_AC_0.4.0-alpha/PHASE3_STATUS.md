# Phase 3 — Detection Checks Status

**Status: intentionally partial. The full planned detection catalogue is not implemented.**

Only three concrete checks are registered by `CheckBootstrap`, and all three are disabled by default.

## Implemented checks

1. **Reach** — conservative distance-to-target-AABB heuristic on server-confirmed direct hits. Excludes projectiles, vehicles and spear items; does not implement full rewind, view-angle, or target interpolation. Review evidence only.
2. **AutoClicker** — experimental high-rate, highly regular attack-packet cadence heuristic. It can be influenced by network jitter and scheduling; review evidence only.
3. **Packet Sanity** — narrow malformed movement packet checks for non-finite/out-of-range positions and invalid pitch. Requires PacketEvents; does not cover general movement exploits.

## Planned work that remains deferred

### Combat

- KillAura, MultiAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, NoSwing, AutoBlock.
- Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof, FastAttack, NoCooldown, WallHit, InvalidInteract.
- ProjectileAim, AutoTotem and AutoPotion.

### Movement

- Fly, Speed, Timer, Jesus, Spider, Step, HighJump, LongJump, BunnyHop, Strafe.
- NoFall, Phase, Noclip, AirJump, NoSlow, InventoryMove, ElytraFly, WaterWalk, Blink, InvalidMovement, PositionSpoof and RotationSpoof.

### Vehicles and special mechanics

- BoatFly, VehicleFly and EntityFly.
- Mount-specific movement for boats/ice, horses, camels, Happy Ghasts, Nautilus and Zombie Nautilus.
- Spear Jab/Charge/Lunge and mounted spear combat.
- Freecam-related server-observable interaction validation.

These are not omitted accidentally: they require accurate 1.21.11 movement/combat simulation, special-case handling, packet semantics, and controlled false-positive testing. Registering a class with a planned name but no defensible detection logic would be misleading and unsafe for server moderation.

All deferred configuration flags remain false and are not registered as fake checks. Phase 3 cannot be marked complete until each check has actual implementation, reproducible tests, and live validation.
