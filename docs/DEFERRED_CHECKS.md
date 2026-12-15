# Deferred Detection Checks — 0.5.4-alpha

These checks are **not implemented** and cannot detect anything in this build, regardless of config switches or GUI labels:

## Combat

- KillAura variants beyond narrow multi-target corroboration, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, AutoBlock.
- Velocity/AntiKnockback, Backtrack, FakeLag, PingSpoof, FastAttack, NoCooldown.
- InvalidInteract, ProjectileAim, AutoTotem, AutoPotion.

## Movement

- Fly, Speed, Jesus, Spider, Step, HighJump, LongJump, BunnyHop, Strafe, NoFall, Phase, Noclip, AirJump, NoSlow, InventoryMove, ElytraFly, WaterWalk, Blink, InvalidMovement, PositionSpoof, RotationSpoof.

## Vehicles / special mechanics

- BoatFly, VehicleFly, EntityFly, and mount-specific simulation for horses, camels, Happy Ghasts, Nautilus and Zombie Nautilus.
- Spear Jab/Charge/Lunge simulation and mounted spear combat.
- General freecam detection.

## Why these remain deferred

Movement checks require verified 1.21.11 physics, collision sampling, effect/attribute/environment modelling, velocity/knockback correlation, teleport and state invalidation, and legitimate-player regression scenarios. Simple velocity thresholds are not a safe replacement. Aim and automation checks also require multiple independent observations and must remain review-only until false-positive testing is completed.

The server cannot inspect a player's private ESP overlay or camera position. It can only validate server-visible consequences such as interactions and accepted attacks. No plugin can guarantee detection of every client modification or guarantee zero false positives.
