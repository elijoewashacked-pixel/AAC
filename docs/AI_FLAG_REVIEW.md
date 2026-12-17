# APEX AC Local Flag Review

## Purpose

`FlagReviewEngine` evaluates the quality of recorded APEX signals. It is not a player-guilt classifier, a trained machine-learning model, or an enforcement system. It is a deterministic, explainable rule engine that runs locally; it does not upload player or server data.

Command: `/apexac ai review <player>`.

## Review inputs

- Up to 96 unique observations for one player.
- A rolling two-minute window.
- Check ID, category, signal confidence, server tick and timestamp.
- A ping estimate and the server's rolling TPS captured when the signal enters the main-thread violation pipeline.

Ping is only a coarse network-condition warning. It is not treated as RTT truth and is never used to compensate reach or movement thresholds. Missing context blocks a likely-genuine result rather than being silently treated as ideal conditions.

Observations from the same check on the same server tick are deduplicated. This prevents duplicated event callbacks from being treated as independent confirmation.

## Outcomes

### LIKELY GENUINE FLAG

Requires either repeated malformed-protocol observations on separate ticks with high signal confidence and mostly stable captured context, or at least five observations from three checks across two behavior groups. The broader path also requires at least four observations from checks with reliability weight >=0.58 and signal confidence >=0.55, at least two checks repeated, a mean weighted signal quality >=0.38, and mostly stable captured context. These cutoffs were set against the confidence ranges emitted by the current checks; they are provisional, not empirically calibrated.

This says the recorded anomaly is more likely genuine. It does not prove the client used a cheat, explain intent, or authorize a punishment.

### LIKELY FALSE POSITIVE

Used only when evidence is limited to one or two lower-specificity checks and at least half of the captured observations coincide with high reported ping or reduced server TPS.

This is a context-based warning that the signal may be unreliable, not proof that the player is innocent or that the check is broken.

### INCONCLUSIVE

The default outcome when neither of the above evidence patterns is met. A lack of evidence is not proof of innocence.

## Evidence-support score

The 0–100 score combines check-specific reliability weights, signal confidence, repeated observations, independent checks/behavior groups, and penalties for degraded recorded context. The weights are engineering judgments based on the current implementation, not measured detection accuracy. It is not a percentage chance that the player is cheating.

## Safety constraints

- No automatic bans, kicks, setbacks, or packet cancellation are triggered by this reviewer.
- The reviewer is deliberately conservative. One flag or one check cannot produce a likely-genuine outcome (except repeated high-confidence malformed protocol observations on separate ticks).
- Low TPS and high reported ping reduce support; missing context prevents a likely-genuine classification.
- Thresholds are engineering starting points, not scientifically calibrated probabilities. The reviewer has only local synthetic regression coverage so far; it still requires labelled legitimate and controlled test sessions on the target Paper build before production use.
- The reviewer runs locally and does not call a cloud AI service.


## Automatic pre-broadcast gate (0.5.9-alpha)

The same review rules are called automatically by `ViolationPipeline` before staff/Discord notifications. `LIKELY_GENUINE` results are eligible for staff and Discord; `INCONCLUSIVE` results are eligible for staff-only NEEDS REVIEW messages; `LIKELY_FALSE_POSITIVE` results remain in evidence and are withheld from staff/Discord. Console records the review result and actual staff send outcome/reason. There is no permanent per-episode broadcast latch: subsequent signal-driven staff attempts are spaced at least five seconds apart and are subject to the AlertService per-player limiter. The console's SENT status means the Bukkit recipient send call succeeded, not that a client acknowledgement was received.

The full history review is throttled to at most 2.5 calculations per second per player and 100 calculations per second globally. If more events arrive inside the throttle window, a single deferred review is scheduled ten server ticks later so the tail of a short burst is not missed. The reviewer caches at most 1,024 player states and clears a player's state on quit. `/apexac checks` shows the review counters.

This remains a deterministic rule-based classifier, not a trained model. Synthetic regression fixtures test expected positive/negative paths, but real model training and statistical threshold calibration require labelled real sessions. Do not treat its verdict as proof or use it as an automatic punishment trigger.
