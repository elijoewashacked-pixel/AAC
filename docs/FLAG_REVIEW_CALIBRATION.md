# APEX AC — Flag Reviewer Calibration Notes (1.0.0-beta)

## What this is

The automatic gate currently uses `FlagReviewEngine`, a local deterministic rule-based reviewer. It is **not** a trained machine-learning model. No labelled, representative Paper 1.21.11 production dataset has been supplied, so claiming that a model was trained or that its accuracy is known would be misleading.

The current pre-release work is synthetic calibration: each fixture is labelled with the expected safe outcome, then the implementation is tested against it. This catches regressions in the rules but does not estimate real-world precision or recall.

## Labelled synthetic calibration matrix

| Input pattern | Expected outcome | Reason |
|---|---|---|
| One isolated Reach signal | `INCONCLUSIVE` | A single check is not independent confirmation. |
| Repeated evidence from multiple checks across combat and movement under stable context | `LIKELY_GENUINE` | Independent, repeated evidence meets the conservative corroboration rule. |
| A few lower-specificity signals during high ping and low TPS | `LIKELY_FALSE_POSITIVE` | The small evidence set overlaps degraded conditions. |
| Several checks from only one behavior category | `INCONCLUSIVE` | Multiple checks may share one underlying cause. |
| Repeated high-confidence malformed-protocol samples on separate ticks with stable context | `LIKELY_GENUINE` | The protocol anomaly is narrow and independently repeated over time. |
| Same check repeated on the same server tick | Deduplicated | Duplicate callbacks do not count as separate observations. |
| Observations older than two minutes | Excluded | Old evidence must not influence a current decision. |
| Missing runtime context | Cannot produce `LIKELY_GENUINE` | The reviewer cannot assess lag/TPS confounders. |
| Evidence-history provider throws | `INCONCLUSIVE` | Fail closed; never turn an internal review error into an approval. |
| More than 100 players request review in one second | Excess requests deferred | The global calculation budget bounds CPU work. |
| A player has no new signals for over two minutes | New episode | Previous notification state must not suppress a later independent episode. |

## Runtime resource bounds

- At most one full evaluation per 400 ms per player.
- At most 100 full evaluations per second across the server.
- At most 96 unique recent observations per evaluation.
- At most 1,024 cached player states.
- One coalesced deferred task per player, with a longer retry interval when the global budget is full.
- No HTTP calls, model loading, GPU use, or background inference.

The local microbenchmark is a microbenchmark of the pure review method only. It does not measure Paper tick time, allocation pressure under real server load, or actual anti-cheat plugin overhead.

## What real training/calibration would require

To train a future statistical/ML reviewer, collect consented and labelled test sessions from the target server version, including ordinary legitimate play across latency, jitter, TPS, terrain, potions, attributes, items and movement states, plus controlled known test-client behaviors. Split sessions by player/session into training, calibration and held-out evaluation sets. Do not split adjacent events from the same session across those sets; that would leak near-duplicate behavior and inflate scores. Report false-positive and false-negative rates per check and environment before tuning thresholds.

Until that corpus exists, keep the deterministic reviewer as a conservative notification gate only. Staff may receive one clearly-labelled notice for inconclusive evidence; Discord remains restricted to likely-genuine results. It is not proof of cheating, and its verdict must not trigger punishment.
