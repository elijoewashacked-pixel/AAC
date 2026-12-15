> Historical record: this review/handoff was superseded by the integrated Batch 5–9 implementation. See `PROJECT_STATUS.md` and the current phase status documents for authoritative status.

# Batch 5 Review Notes — Movement Tracking Engine

## Corrections applied to the submitted draft

1. **Ground-state trust:** the field is now named `clientReportedOnGround`; its Javadoc warns that the Player API value is client-controlled/deprecated and must not be treated as authoritative.
2. **Knockback attribution:** removed the `EntityDamageByEntityEvent` handler that inferred knockback from damage and sampled the player's current velocity. Uses Paper 1.21.11 `io.papermc.paper.event.entity.EntityKnockbackEvent` and its supplied knockback vector/cause instead.
3. **Velocity-event semantics:** `PlayerVelocityEvent` remains separately tagged as `VELOCITY_EVENT`; its vector represents the velocity that will be sent, not necessarily a delta.
4. **Teleport/setback distinction:** normal plugin/unknown teleports are no longer marked as anti-cheat setbacks. The listener records them with `setback=false`.
5. **World identity:** position snapshots and teleport records carry source/destination world UUIDs.
6. **Impulse lifetime:** expiry is computed from applied tick and lifetime. The per-tick object-replacement method was removed. Negative age windows and future-tick records are handled safely.
7. **Configuration integration:** movement history capacity uses the existing `config.yml` `max-history-samples` setting and can resize existing trackers after reload.
8. **Lifecycle integration:** `ApexAcPlugin` initializes the movement service, registers its listener, seeds already-online players, and clears movement data on disable.
9. **Tests:** expanded tests cover chronological ring-buffer wrap, resizing, impulse expiry/future timestamps, teleport age windows, and cleanup.

## API references checked

- Paper 1.21.11 `Bukkit.getCurrentTick()`
- Paper 1.21.11 `PlayerMoveEvent` / `PlayerTeleportEvent`
- Paper 1.21.11 `PlayerVelocityEvent`
- Paper 1.21.11 `io.papermc.paper.event.entity.EntityKnockbackEvent` and its `Cause` enum
- Paper 1.21.11 `Entity` / `Player` movement state methods

## Checks executed

- `javac 21.0.12.1` compiled the pure-Java movement records and tracker.
- A standalone smoke harness executed ring-buffer wrap/order, resize, impulse active/expired/future-tick handling, teleport age windows, and cleanup assertions; all passed.
- POM XML parsing passed.
- All 13 YAML resources parsed successfully and matched the expected resource filename set.

## Remaining review caveats

- No full Maven build or JUnit run is claimed. Maven is not installed, and the Paper Maven repository could not be resolved from this environment.
- No live Paper server run is claimed.
- Ground state is only the client-reported flag plus a block-below material hint; collision-shape-based server grounding remains future work.
- Movement event callback timing means destination coordinates and sampled player context may not be perfectly synchronized.
- The movement service is tracking infrastructure only; no detection checks or punishment logic were added.
