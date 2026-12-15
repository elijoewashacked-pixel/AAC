# Deferred Detection Checks

The configuration scaffold intentionally lists future checks, but the following are **not implemented or registered**. Their config keys are inert while false.

## Combat

- KillAura, MultiAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, NoSwing, AutoBlock.
- Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof, FastAttack, NoCooldown, WallHit, InvalidInteract.
- ProjectileAim, AutoTotem, AutoPotion.

## Movement

- Fly, Speed, Timer, Jesus, Spider, Step, HighJump, LongJump, BunnyHop, Strafe.
- NoFall, Phase, Noclip, AirJump, NoSlow, InventoryMove, ElytraFly, WaterWalk, Blink, InvalidMovement, PositionSpoof, RotationSpoof.

## Vehicles and special behavior

- BoatFly, VehicleFly, EntityFly.
- Mount-specific physics for boats on ice, horses, camels, Happy Ghasts, Nautilus and Zombie Nautilus.
- Spear Jab/Charge/Lunge and mounted spear combat.
- Freecam-related interaction validation.

## Why these are deferred

A robust implementation needs exact target-version mechanics, a server-observable state model, latency/TPS/collision/environment exemptions, packet semantics where appropriate, controlled legitimate-player scenarios, repeatable cheat test scenarios, and regression tests. Adding a class with a familiar check ID but no defensible detection logic would falsely imply capability and could lead to unjustified flags or punishments.

The package does not claim detection of client-private camera coordinates. Freecam can only be approached through server-observable interaction validation.
