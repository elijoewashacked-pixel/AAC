# Implemented Checks

Only the following concrete checks are registered in `CheckBootstrap` in this alpha package. Each check's config switch and its category/master switches default to false.

## `reach`

- Input: server-confirmed direct entity damage event.
- Compares the attacker's eye position to the nearest point on the target bounding box.
- Uses the attacker's `ENTITY_INTERACTION_RANGE` attribute when available, a conservative tolerance, and a capped latency allowance.
- Skips projectile damage, vehicle states, non-survival/adventure game modes, and spear items.
- Emits low-confidence review evidence; never cancels damage.
- Known limit: no full historical rewind for attacker/target positions; no target velocity interpolation or block-shape/occlusion model. Treat as experimental and test on a replica before enabling.

## `autoclicker`

- Input: PacketEvents entity attack packet timestamps captured with `System.nanoTime`.
- Requires a minimum burst size and a high attack rate combined with very low interval variation.
- Emits low-confidence review evidence only, then clears its window to reduce duplicate alerts.
- Known limit: packet jitter, burst delivery, input devices, server load and client implementations influence cadence. It is not proof of automation and should never be used alone for punishment.

## `packet-sanity`

- Input: PacketEvents movement packet data.
- Checks non-finite coordinates, values outside a conservative representable range, non-finite rotation and pitch outside the protocol range.
- Emits high-confidence evidence only for malformed values; does not cancel the packet.
- Known limit: this is deliberately narrow and does not classify normal movement or detect general movement cheats.

## Not implemented

All other checks in the project roadmap remain deferred. See `DEFERRED_CHECKS.md`.
