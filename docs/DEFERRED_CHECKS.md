# Deferred Detection Checks — 0.5.2-alpha

The following configuration switches are scaffolding only. They remain false and are **not registered** by `CheckBootstrap`. Do not describe them as implemented.

## Combat

- KillAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, AutoBlock.
- Velocity, AntiKnockback, Backtrack, FakeLag, PingSpoof, FastAttack, NoCooldown.
- InvalidInteract, ProjectileAim, AutoTotem, AutoPotion.

## Movement

- Fly, Speed, Jesus, Spider, Step, HighJump, LongJump, BunnyHop, Strafe.
- NoFall, Phase, Noclip, AirJump, NoSlow, InventoryMove, ElytraFly, WaterWalk, Blink, InvalidMovement, PositionSpoof, RotationSpoof.

## Vehicles and special mechanics

- BoatFly, VehicleFly and EntityFly.
- Mount-specific simulation for boats/ice boats, horses, camels, Happy Ghasts, Nautilus and Zombie Nautilus.
- Spear Jab/Charge/Lunge and mounted spear combat.
- Freecam-related server-observable interaction validation.

## Why these remain deferred

These checks need a verified 1.21.11 movement/combat simulator, carefully correlated packet and event histories, environmental and collision exclusions, reproducible legitimate-player scenarios, and controlled false-positive testing. A simplistic single-threshold implementation would misclassify ordinary gameplay.

The server cannot directly observe a client's private ESP overlay or freecam camera coordinates. It can only validate server-observable interactions and other consequences. TriggerBot automation is also not directly observable; the server can correlate view/attack packet timing and accepted hits, but timing alone is not reliable proof.
