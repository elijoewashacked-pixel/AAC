# Console Alert Channel — Local Verification Report

## Changes in 0.5.3-alpha

- Detection alerts are logged through the plugin logger as plain-text `[APEX AC] DETECTION` lines.
- The console channel defaults to enabled and is independent of the in-game staff alert switch and staff permissions.
- Console messages carry player name/UUID, check ID/name, category, confidence, added VL, total VL, optional ping/TPS, server tick, and detail.
- Console and staff alerts use separate bounded per-player rate limiters. Console defaults to 60 messages per player per minute with no time cooldown.
- `/apexac alerts test` emits `[APEX AC] ALERT_TEST`; `/apexac alerts console on|off` persists console channel state.

## Executed locally

- Compiled `CheckSignal` and `ConsoleAlertFormatter` using Java 21.
- Ran a smoke harness that checked detection message fields, newline-safe one-line formatting, and the test marker.
- A Bukkit/Paper runtime is not present. The full Maven build and JUnit suite were not run because Maven and dependency artifacts are unavailable in this environment.
- A live server test is still required to confirm plugin logger output through Paper's console and to establish whether individual checks actually emit signals.

## Interpreting the test

`/apexac alerts test` proves only that the console alert channel is callable. It does not prove cheat detection. A `[APEX AC] DETECTION` line appears only after an implemented, enabled check emits a `CheckSignal` through the violation pipeline. If the test marker appears but no detection lines appear during a test, investigate enabled-check state and event/check execution separately.
