# APEX AC 0.5.9-alpha — Local verification report

## Implemented

- Automatic flag review is wired into `ViolationPipeline` before any staff/Discord detection alert.
- Raw compatibility alert publication cannot bypass the review gate.
- Held detections remain in evidence and show rate-limited `AUTO_REVIEW` console reasons.
- Staff/Discord delivery requires a `LIKELY_GENUINE` review and a permitted episode notification attempt.
- Review work is limited to 2.5 full evaluations/player/second and 100 evaluations/server/second. Global-budget overflow defers work.
- Recent evidence is bounded to 96 observations per evaluation; reviewer state is capped at 1,024 players; player quit and plugin shutdown clear state/tasks.
- Added synthetic calibration documentation and updated CI artifact output for `0.5.9-alpha`.

## Tests executed locally

Environment: OpenJDK 21.0.12.1. Maven is not installed.

- 20/20 local deterministic review regression methods passed (10 inherited `FlagReviewEngineTest` methods + 10 `AutomaticFlagReviewerTest` methods).
- Alert routing harness passed: isolated/inconclusive flags held, raw legacy publish blocked from staff, likely-genuine review delivered once, duplicate delivery prevented, and console review diagnostics emitted.
- Pipeline burst harness passed: a short six-signal burst was coalesced, the final signal was included in the deferred review, one staff alert was sent, and the same episode was not sent twice.
- Changed reviewer, alert service/formatters, violation pipeline and runtime cleanup listener compiled with `javac --release 21` against temporary API stubs. These are syntax/contract smoke checks, not compilation against the actual Paper artifacts.
- A pure `FlagReviewEngine` microbenchmark with 96 input observations, 5,000 warm-up calls and 20,000 measured calls reported 31.170 microseconds per review in this run. This does not measure Paper MSPT, GC or total plugin overhead.
- POM XML parsed; POM and `plugin.yml` versions match `0.5.9-alpha`; all 13 resource YAML files and the GitHub Actions workflow parsed with duplicate-key rejection; workflow artifact path matches `target/apex-ac-0.5.9-alpha.jar`.

## Not verified

- Full `mvn clean verify`, because Maven is not installed here.
- Binary compilation against actual Paper 1.21.11, PacketEvents 2.15.1 and all resolved dependencies.
- Live server alert delivery, Discord webhook behavior, actual CPU/MSPT and heap behavior, and a controlled legitimate-player/cheat-client false-positive study.

## Calibration disclaimer

No ML model was trained. The reviewer is a local explainable rule engine. Synthetic fixture success validates expected code paths only; it does not prove the reviewer will correctly classify every live detection. Keep punishments disabled and use the console `AUTO_REVIEW` reason plus stored evidence during live validation.
