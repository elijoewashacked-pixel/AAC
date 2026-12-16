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
