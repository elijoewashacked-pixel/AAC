# Implemented Checks — 0.5.4-alpha

The registry currently contains **seven concrete checks**. Only these checks can produce evidence. The other names in `combat.yml`, `movement.yml`, and `vehicles.yml` are planning/config entries, not active detectors.

## Combat

- `reach`: Repeated server-confirmed direct PvP hits beyond a conservative entity interaction range. Spear/projectile/vehicle cases are excluded. It does not rewind historical target positions and it uses no ping-derived reach extension.
- `autoclicker`: Narrow packet attack-attempt cadence heuristic. It is not actual accepted-hit CPS and cannot prove automation by itself.
- `noswing`: Correlates accepted direct PvP hits with arm-swing events in a short server-tick window.
- `multiaura`: Corroborative signal for several distinct accepted direct PvP targets in a short two-tick burst; common area-hit weapon cases are excluded.
- `wallhit`: Repeated accepted direct PvP hits where a precise current block ray trace appears to intersect before the target. This remains sensitive to timing and partial-block edge cases.

## Movement / packets

- `packet-sanity`: Detects non-finite/extreme coordinates and out-of-range pitch in observed client movement packets.
- `timer`: Review-only signal for a sustained high movement packet arrival rate over a five-second window. Packet timing is not a substitute for server-side physics simulation.

## Runtime configuration

All checks default off. Select an implemented check in `/apexac customize`, or use the **Enable implemented checks** button. The category and packet master switches are enabled as required. Packet-backed checks require a successfully running PacketEvents adapter.

`/apexac checks` reports whether each check is active, event-dispatch counts, accepted signal totals for that check, internal errors, and the global signal-pipeline count. The `/apexac ai <question>` local analyst can summarize actual recent observations and check state; it is not a generative LLM.

## Limitations

No check is false-flag-proof. There is no complete 1.21.11 movement simulator, lag-compensated combat rewind, robust aim model, vehicle simulator, or client-only ESP/freecam detector. See `DEFERRED_CHECKS.md` and the controlled test plan. Do not enable automatic punishments on this alpha.
