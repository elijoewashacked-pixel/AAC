# APEX AC 0.5.9-alpha — Automatic pre-broadcast flag review

Apply this patch over the complete APEX AC 0.5.8-alpha source tree (which already contains the 0.5.6 runtime fault latch and 0.5.7 detection additions). Extract at the repository root and preserve directory paths.

## Behavior

- Every accepted `CheckSignal` is first retained in the violation/evidence stores, then reviewed before staff or Discord alert delivery.
- Only a `LIKELY_GENUINE` review may be broadcast to staff/Discord.
- `INCONCLUSIVE` and `LIKELY_FALSE_POSITIVE` signals are held from staff/Discord, not deleted; console output records an `AUTO_REVIEW status=HELD` reason when the console channel is enabled.
- A likely-genuine evidence episode is sent once after successful staff delivery. A missing staff recipient can be retried on later signals, no faster than every five seconds.
- The legacy raw `AlertService.publish` method cannot bypass review.
- The reviewer never issues punishments; punishment policy remains separate.

## CPU and memory bounds

- Maximum one full review per player every 400 ms (2.5 per second).
- Maximum 100 full reviews per second globally. Over-budget requests are deferred rather than evaluated immediately.
- At most 96 unique observations per evaluation over a two-minute window.
- At most 1,024 per-player reviewer states and one coalesced deferred task per player.
- No external HTTP calls, cloud model, GPU inference, or data upload.

## Calibration truth

This is **not a trained ML model**. There is no labelled real-server dataset. The included synthetic regression fixtures exercise hand-labelled cases for isolated signals, corroboration, latency/TPS stress, duplicate observations, missing context, provider failure, and rate-limit behavior. This is deterministic rule calibration, not an empirical accuracy claim. Real Paper 1.21.11 sessions are still needed to estimate false-positive and false-negative rates.

## Build

The patch updates the workflow artifact path to `target/apex-ac-0.5.9-alpha.jar`. Run `mvn --batch-mode --no-transfer-progress -U clean verify` with JDK 21 and Maven; the full Maven build was not available in the patching environment.
