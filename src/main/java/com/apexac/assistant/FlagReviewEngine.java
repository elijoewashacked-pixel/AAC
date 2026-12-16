package com.apexac.assistant;

import com.apexac.violation.CheckSignal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Local, explainable flag reviewer. This is a conservative rule-based evidence reviewer,
 * not a trained ML model and not a determination of a player's intent or guilt.
 * Check weights and thresholds are provisional engineering heuristics, not measured
 * accuracy rates; live server testing is required before operational reliance.
 */
public final class FlagReviewEngine {
    public static final long REVIEW_WINDOW_MILLIS = 120_000L;
    private static final int MAX_REVIEW_SIGNALS = 96;

    public enum Verdict {
        LIKELY_GENUINE("LIKELY GENUINE FLAG"),
        LIKELY_FALSE_POSITIVE("LIKELY FALSE POSITIVE"),
        INCONCLUSIVE("INCONCLUSIVE");

        private final String display;
        Verdict(String display) { this.display = display; }
        public String display() { return display; }
    }

    public record ReviewResult(
            Verdict verdict,
            int evidenceSupport,
            int signalCount,
            int distinctChecks,
            int distinctCategories,
            int contextSamples,
            int stressedContextSamples,
            List<String> contributingChecks,
            List<String> reasons
    ) {
        public ReviewResult {
            contributingChecks = contributingChecks == null ? List.of() : List.copyOf(contributingChecks);
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }

        public int contextStressPercent() {
            return contextSamples == 0 ? -1
                    : (int) Math.round(stressedContextSamples * 100.0 / contextSamples);
        }
    }

    public ReviewResult review(UUID playerId, List<CheckSignal> source) {
        return review(playerId, source, System.currentTimeMillis());
    }

    /** Deterministic overload used by regression tests. */
    public ReviewResult review(UUID playerId, List<CheckSignal> source, long nowMillis) {
        if (playerId == null || source == null || source.isEmpty()) {
            return inconclusive("There is no recent evidence to review.");
        }

        long cutoff = nowMillis - REVIEW_WINDOW_MILLIS;
        Map<String, CheckSignal> unique = new HashMap<>();
        for (CheckSignal signal : source) {
            if (signal == null || !playerId.equals(signal.playerId())) continue;
            if (signal.timestampMillis() < cutoff || signal.timestampMillis() > nowMillis) continue;
            long eventKey = signal.serverTick() > 0L
                    ? signal.serverTick() : signal.timestampMillis() / 100L;
            unique.putIfAbsent(signal.checkId().toLowerCase(Locale.ROOT) + ':' + eventKey, signal);
        }

        List<CheckSignal> signals = new ArrayList<>(unique.values());
        signals.sort(Comparator.comparingLong(CheckSignal::timestampMillis).reversed());
        if (signals.size() > MAX_REVIEW_SIGNALS) {
            signals = new ArrayList<>(signals.subList(0, MAX_REVIEW_SIGNALS));
        }
        if (signals.isEmpty()) {
            return inconclusive("No signals for this player were recorded in the last two minutes.");
        }

        Map<String, CheckAggregate> byCheck = new HashMap<>();
        Set<String> categories = new HashSet<>();
        int contextSamples = 0;
        int stressedSamples = 0;
        int moderateSamples = 0;
        int highQualitySamples = 0;
        int packetSanitySamples = 0;
        double packetSanityConfidence = 0.0;
        double qualitySum = 0.0;

        for (CheckSignal signal : signals) {
            String id = signal.checkId().toLowerCase(Locale.ROOT);
            double reliability = reliability(id);
            double quality = reliability * signal.confidence();
            qualitySum += quality;
            categories.add(normalizeCategory(signal.category()));

            CheckAggregate aggregate = byCheck.computeIfAbsent(id, ignored -> new CheckAggregate(reliability));
            aggregate.count++;
            aggregate.confidenceSum += signal.confidence();

            // The concrete checks currently emit conservative confidence values (mostly 0.55–0.82).
            // Requiring 0.80 here would make corroboration impossible for most implemented checks.
            if (reliability >= 0.58 && signal.confidence() >= 0.55) highQualitySamples++;
            if (id.equals("packet-sanity")) {
                packetSanitySamples++;
                packetSanityConfidence += signal.confidence();
            }

            if (signal.hasRuntimeContext()) {
                contextSamples++;
                boolean stressed = (signal.pingMillis() >= 300)
                        || (signal.serverTps() >= 0.0 && signal.serverTps() < 17.5);
                boolean moderate = (signal.pingMillis() >= 180)
                        || (signal.serverTps() >= 0.0 && signal.serverTps() < 19.0);
                if (stressed) stressedSamples++;
                if (moderate) moderateSamples++;
            }
        }

        int count = signals.size();
        int checkCount = byCheck.size();
        int categoryCount = categories.size();
        double meanQuality = qualitySum / count;
        double stressRatio = contextSamples == 0 ? 0.0 : stressedSamples / (double) contextSamples;
        double moderateRatio = contextSamples == 0 ? 0.0 : moderateSamples / (double) contextSamples;
        double contextCoverage = contextSamples / (double) count;

        int repeatedChecks = 0;
        int stronglyRepeatedChecks = 0;
        boolean onlyLowSpecificityChecks = true;
        for (CheckAggregate aggregate : byCheck.values()) {
            if (aggregate.count >= 2) repeatedChecks++;
            double averageConfidence = aggregate.confidenceSum / aggregate.count;
            if (aggregate.count >= 2 && aggregate.reliability >= 0.58 && averageConfidence >= 0.55) {
                stronglyRepeatedChecks++;
            }
            if (aggregate.reliability > 0.62) onlyLowSpecificityChecks = false;
        }

        int support = calculateSupport(meanQuality, repeatedChecks, checkCount,
                categoryCount, stressRatio, moderateRatio, contextSamples > 0);

        boolean repeatedMalformedProtocol = packetSanitySamples >= 4
                && packetSanityConfidence / packetSanitySamples >= 0.94
                && contextCoverage >= 0.75
                && stressRatio <= 0.25;
        boolean crossCheckCorroboration = count >= 5
                && checkCount >= 3
                && categoryCount >= 2
                && highQualitySamples >= 4
                && stronglyRepeatedChecks >= 2
                && meanQuality >= 0.38
                && contextCoverage >= 0.75
                && stressRatio <= 0.25
                && moderateRatio <= 0.45;

        boolean likelyFalsePositive = contextSamples >= 2
                && stressRatio >= 0.50
                && count <= 5
                && checkCount <= 2
                && highQualitySamples < 2
                && onlyLowSpecificityChecks;

        Verdict verdict;
        List<String> reasons = new ArrayList<>();
        if (repeatedMalformedProtocol || crossCheckCorroboration) {
            verdict = Verdict.LIKELY_GENUINE;
            if (repeatedMalformedProtocol) {
                reasons.add("The same invalid-protocol check repeated across separate server ticks.");
            }
            if (crossCheckCorroboration) {
                reasons.add("At least three implemented checks reported repeated anomalies across combat and movement groups.");
            }
            reasons.add("Recorded server conditions were mostly stable during these observations.");
        } else if (likelyFalsePositive) {
            verdict = Verdict.LIKELY_FALSE_POSITIVE;
            reasons.add("Most observations happened during high reported ping or reduced server TPS.");
            reasons.add("The evidence is limited to one or two lower-specificity checks without independent corroboration.");
        } else {
            verdict = Verdict.INCONCLUSIVE;
            if (checkCount < 2) {
                reasons.add("Only one check has contributed evidence; independent confirmation is missing.");
            } else if (categoryCount < 2) {
                reasons.add("The observations come from one behavior group, so they may share the same underlying cause.");
            } else {
                reasons.add("There is not yet enough repeated, independent evidence under stable conditions.");
            }
            if (contextSamples == 0) {
                reasons.add("Server context was not captured for these signals, so lag effects cannot be assessed.");
            } else if (stressRatio > 0.0) {
                reasons.add("Some observations overlapped high reported ping or reduced TPS.");
            }
        }
        if (contextCoverage < 1.0) {
            reasons.add("Server context is missing for " + (count - contextSamples) + " of " + count + " observations.");
        }
        reasons.add("Evidence support is not a probability of cheating; this review never proves intent or guilt.");

        List<String> contributingChecks = byCheck.entrySet().stream()
                .sorted(Map.Entry.<String, CheckAggregate>comparingByValue(
                                Comparator.comparingInt((CheckAggregate value) -> value.count).reversed()
                                        .thenComparing(Comparator.comparingDouble((CheckAggregate value) -> value.reliability).reversed()))
                        .thenComparing(Map.Entry::getKey))
                .limit(4)
                .map(Map.Entry::getKey)
                .toList();

        return new ReviewResult(verdict, support, count, checkCount, categoryCount,
                contextSamples, stressedSamples, contributingChecks, reasons);
    }

    private static int calculateSupport(double meanQuality, int repeatedChecks, int checkCount,
                                        int categoryCount, double stressRatio, double moderateRatio,
                                        boolean hasContext) {
        double score = meanQuality * 62.0;
        score += Math.min(18.0, repeatedChecks * 6.0);
        score += Math.min(12.0, Math.max(0, checkCount - 1) * 4.0);
        score += Math.min(8.0, Math.max(0, categoryCount - 1) * 8.0);
        if (hasContext) score -= stressRatio * 22.0 + moderateRatio * 8.0;
        return (int) Math.round(Math.max(0.0, Math.min(100.0, score)));
    }

    private static double reliability(String checkId) {
        return switch (checkId) {
            case "packet-sanity" -> 0.94;
            case "reach" -> 0.72;
            case "wallhit" -> 0.68;
            case "multiaura" -> 0.66;
            case "phase" -> 0.61;
            case "waterwalk" -> 0.58;
            case "nofall" -> 0.55;
            case "timer" -> 0.54;
            case "noswing" -> 0.51;
            case "fastattack" -> 0.50;
            case "autoclicker" -> 0.49;
            case "fly" -> 0.45;
            case "speed" -> 0.44;
            case "noslow" -> 0.42;
            default -> 0.35;
        };
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) return "OTHER";
        return category.trim().toUpperCase(Locale.ROOT);
    }

    private static ReviewResult inconclusive(String reason) {
        return new ReviewResult(Verdict.INCONCLUSIVE, 0, 0, 0, 0, 0, 0,
                List.of(), List.of(reason, "A lack of evidence does not prove the player is clean.",
                        "Evidence support is not a probability of cheating; this review never proves intent or guilt."));
    }

    private static final class CheckAggregate {
        private final double reliability;
        private int count;
        private double confidenceSum;
        private CheckAggregate(double reliability) { this.reliability = reliability; }
    }
}
