package com.apexac.assistant;

import com.apexac.violation.CheckSignal;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagReviewEngineTest {
    private final FlagReviewEngine reviewer = new FlagReviewEngine();
    private final UUID player = UUID.randomUUID();
    private final long now = 2_000_000L;

    @Test
    void singleObservationIsInconclusive() {
        var result = reviewer.review(player, List.of(signal("reach", "COMBAT", 10, 0.95, 45, 20.0, now)), now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, result.verdict());
        assertEquals(1, result.signalCount());
    }

    @Test
    void realisticImplementedCheckConfidencesCanBeCorroborated() {
        // These values are aligned with the current check implementations, not idealized 0.95 signals.
        List<CheckSignal> signals = List.of(
                signal("reach", "COMBAT", 10, 0.78, 55, 20.0, now - 5_000),
                signal("reach", "COMBAT", 11, 0.76, 55, 20.0, now - 4_000),
                signal("wallhit", "COMBAT", 12, 0.60, 60, 20.0, now - 3_000),
                signal("wallhit", "COMBAT", 13, 0.61, 60, 20.0, now - 2_000),
                signal("nofall", "MOVEMENT", 14, 0.66, 62, 20.0, now - 1_000),
                signal("nofall", "MOVEMENT", 15, 0.66, 62, 20.0, now));
        var result = reviewer.review(player, signals, now);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_GENUINE, result.verdict());
        assertEquals(6, result.signalCount());
        assertEquals(3, result.distinctChecks());
        assertEquals(2, result.distinctCategories());
        assertTrue(result.contributingChecks().contains("reach"));
        assertTrue(result.contributingChecks().contains("wallhit"));
        assertTrue(result.evidenceSupport() >= 50);
    }

    @Test
    void isolatedWeakSignalsDuringSevereLagAreLikelyFalsePositive() {
        List<CheckSignal> signals = List.of(
                signal("noslow", "MOVEMENT", 20, 0.55, 460, 15.8, now - 2_000),
                signal("noslow", "MOVEMENT", 21, 0.58, 470, 15.7, now - 1_000),
                signal("fastattack", "COMBAT", 22, 0.52, 455, 15.8, now));
        var result = reviewer.review(player, signals, now);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_FALSE_POSITIVE, result.verdict());
        assertEquals(100, result.contextStressPercent());
    }


    @Test
    void multipleChecksFromOnlyOneBehaviorGroupRemainInconclusive() {
        List<CheckSignal> signals = List.of(
                signal("waterwalk", "MOVEMENT", 30, 0.70, 50, 20.0, now - 5_000),
                signal("waterwalk", "MOVEMENT", 31, 0.70, 50, 20.0, now - 4_000),
                signal("phase", "MOVEMENT", 32, 0.56, 50, 20.0, now - 3_000),
                signal("phase", "MOVEMENT", 33, 0.56, 50, 20.0, now - 2_000),
                signal("speed", "MOVEMENT", 34, 0.56, 50, 20.0, now - 1_000));
        var result = reviewer.review(player, signals, now);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, result.verdict());
        assertEquals(1, result.distinctCategories());
    }

    @Test
    void stressedServerContextPreventsGenuineVerdict() {
        List<CheckSignal> signals = List.of(
                signal("reach", "COMBAT", 40, 0.78, 460, 15.5, now - 5_000),
                signal("reach", "COMBAT", 41, 0.76, 460, 15.5, now - 4_000),
                signal("wallhit", "COMBAT", 42, 0.60, 455, 15.7, now - 3_000),
                signal("wallhit", "COMBAT", 43, 0.61, 455, 15.7, now - 2_000),
                signal("nofall", "MOVEMENT", 44, 0.66, 460, 15.5, now - 1_000),
                signal("nofall", "MOVEMENT", 45, 0.66, 460, 15.5, now));
        var result = reviewer.review(player, signals, now);
        assertTrue(result.verdict() != FlagReviewEngine.Verdict.LIKELY_GENUINE);
    }

    @Test
    void repeatedMalformedProtocolObservationsNeedSeparateTicks() {
        List<CheckSignal> signals = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            signals.add(signal("packet-sanity", "PACKET", 100 + i, 0.99, 50, 20.0, now - i * 250L));
        }
        var result = reviewer.review(player, signals, now);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_GENUINE, result.verdict());
    }

    @Test
    void sameCheckSameTickDuplicatesAreCountedOnce() {
        List<CheckSignal> signals = List.of(
                signal("reach", "COMBAT", 42, 0.99, 50, 20.0, now),
