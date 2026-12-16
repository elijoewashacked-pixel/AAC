package com.apexac.assistant;

import com.apexac.violation.CheckSignal;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AutomaticFlagReviewerTest {
    private static final long NOW_MS = 2_000_000L;
    private static final UUID PLAYER = UUID.randomUUID();

    @Test
    void repeatedFlagsProduceAnotherNeedsReviewNoticeAfterCooldown() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        var decision = gate.evaluate(PLAYER,
                () -> List.of(signal(PLAYER, "reach", "COMBAT", 10, 0.78, 50, 20.0, NOW_MS)),
                NOW_MS, 1_000L);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, decision.review().verdict());
        assertTrue(decision.shouldAttemptStaffBroadcast());
        var next = gate.evaluate(PLAYER,
                () -> List.of(signal(PLAYER, "reach", "COMBAT", 11, 0.78, 50, 20.0, NOW_MS + 500L)),
                NOW_MS + 500L, 1_000L + 500_000_000L);
        assertFalse(next.shouldAttemptStaffBroadcast());
        var afterCooldown = gate.evaluate(PLAYER,
                () -> List.of(signal(PLAYER, "reach", "COMBAT", 12, 0.78, 50, 20.0, NOW_MS + 6_000L)),
                NOW_MS + 6_000L, 1_000L + 6_000_000_000L);
        assertTrue(afterCooldown.shouldAttemptStaffBroadcast());
    }

    @Test
    void stableIndependentEvidenceCanBeBroadcastAgainAfterCooldown() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        List<CheckSignal> signals = genuineFixture(PLAYER, NOW_MS);
        var approved = gate.evaluate(PLAYER, () -> signals, NOW_MS, 1_000L);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_GENUINE, approved.review().verdict());
        assertTrue(approved.shouldAttemptStaffBroadcast());

        var next = gate.evaluate(PLAYER, () -> signals, NOW_MS + 500L,
                1_000L + AutomaticFlagReviewer.MIN_REVIEW_INTERVAL_NANOS + 1L);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_GENUINE, next.review().verdict());
        assertFalse(next.shouldAttemptStaffBroadcast());
        var afterCooldown = gate.evaluate(PLAYER, () -> signals, NOW_MS + 6_000L,
                1_000L + 6_000_000_000L);
        assertTrue(afterCooldown.shouldAttemptStaffBroadcast());
    }

    @Test
    void highPingAndLowTpsEvidenceIsHeld() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        List<CheckSignal> signals = List.of(
                signal(PLAYER, "noslow", "MOVEMENT", 20, 0.57, 460, 15.8, NOW_MS - 2_000),
                signal(PLAYER, "noslow", "MOVEMENT", 21, 0.58, 470, 15.7, NOW_MS - 1_000),
                signal(PLAYER, "fastattack", "COMBAT", 22, 0.68, 455, 15.8, NOW_MS));
        var decision = gate.evaluate(PLAYER, () -> signals, NOW_MS, 1_000L);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_FALSE_POSITIVE, decision.review().verdict());
        assertFalse(decision.shouldAttemptStaffBroadcast());
    }

    @Test
    void historySnapshotIsSkippedInsidePerPlayerReviewInterval() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        AtomicInteger loads = new AtomicInteger();
        var first = gate.evaluate(PLAYER, () -> {
            loads.incrementAndGet();
            return List.of(signal(PLAYER, "reach", "COMBAT", 1, 0.78, 40, 20.0, NOW_MS));
        }, NOW_MS, 1_000L);
        var second = gate.evaluate(PLAYER, () -> {
            loads.incrementAndGet();
            return List.of();
        }, NOW_MS + 50L, 1_000L + 50_000_000L);
        assertTrue(first.reviewedNow());
        assertFalse(second.reviewedNow());
        assertEquals(1, loads.get());
    }

    @Test
    void unstaffedGenuineReviewRetriesNoFasterThanFiveSeconds() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        List<CheckSignal> signals = genuineFixture(PLAYER, NOW_MS);
        var first = gate.evaluate(PLAYER, () -> signals, NOW_MS, 1_000L);
        assertTrue(first.shouldAttemptStaffBroadcast());
        var tooSoon = gate.evaluate(PLAYER, () -> signals, NOW_MS + 1_000L,
                1_000L + 1_000_000_000L);
        assertFalse(tooSoon.shouldAttemptStaffBroadcast());
        var retry = gate.evaluate(PLAYER, () -> signals, NOW_MS + 6_000L,
                1_000L + 6_000_000_000L);
        assertTrue(retry.shouldAttemptStaffBroadcast());
    }

    @Test
    void historyProviderFailureFailsClosed() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        var decision = gate.evaluate(PLAYER, () -> {
            throw new IllegalStateException("synthetic history failure");
        }, NOW_MS, 1_000L);
        assertEquals(FlagReviewEngine.Verdict.INCONCLUSIVE, decision.review().verdict());
        assertTrue(decision.shouldAttemptStaffBroadcast());
    }

    @Test
    void globalReviewBudgetCapsWorkAcrossPlayers() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        int reviewed = 0;
        int deferred = 0;
        for (int i = 0; i < AutomaticFlagReviewer.MAX_GLOBAL_REVIEWS_PER_SECOND + 25; i++) {
            UUID id = UUID.nameUUIDFromBytes(("global-budget-" + i)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var decision = gate.evaluate(id, List::of, NOW_MS, 10_000L);
            if (decision.reviewedNow()) reviewed++;
            if (decision.globalLimitDeferred()) deferred++;
        }
        assertEquals(AutomaticFlagReviewer.MAX_GLOBAL_REVIEWS_PER_SECOND, reviewed);
        assertEquals(25, deferred);
        assertEquals(25L, gate.stats().globallyThrottledReviews());
    }

    @Test
    void globalReviewBudgetResetsAtTheNextSecondWindow() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        for (int i = 0; i < AutomaticFlagReviewer.MAX_GLOBAL_REVIEWS_PER_SECOND; i++) {
            UUID id = UUID.nameUUIDFromBytes(("global-reset-a-" + i)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            assertTrue(gate.evaluate(id, List::of, NOW_MS, 10_000L).reviewedNow());
        }
        UUID next = UUID.nameUUIDFromBytes("global-reset-next-window".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var decision = gate.evaluate(next, List::of, NOW_MS + 1_000L, 1_000_010_000L);
        assertTrue(decision.reviewedNow());
        assertFalse(decision.globalLimitDeferred());
    }

    @Test
    void aQuietWindowStartsANewEvidenceEpisode() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        List<CheckSignal> firstEpisode = genuineFixture(PLAYER, NOW_MS);
        var first = gate.evaluate(PLAYER, () -> firstEpisode, NOW_MS, 1_000L);
        assertTrue(first.shouldAttemptStaffBroadcast());

        long nextWindow = NOW_MS + FlagReviewEngine.REVIEW_WINDOW_MILLIS + 10_000L;
        List<CheckSignal> secondEpisode = genuineFixture(PLAYER, nextWindow);
        var second = gate.evaluate(PLAYER, () -> secondEpisode, nextWindow,
                1_000L + 180_000_000_000L);
        assertEquals(FlagReviewEngine.Verdict.LIKELY_GENUINE, second.review().verdict());
        assertTrue(second.shouldAttemptStaffBroadcast());
    }

    @Test
    void stateTableIsHardBounded() {
        AutomaticFlagReviewer gate = new AutomaticFlagReviewer();
        for (int i = 0; i < AutomaticFlagReviewer.MAX_TRACKED_PLAYERS + 20; i++) {
            UUID id = UUID.nameUUIDFromBytes(("player-" + i).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            long nowNanos = (i + 1L) * 1_000_000_000L;
            gate.evaluate(id, List::of, NOW_MS + i, nowNanos);
        }
        assertEquals(AutomaticFlagReviewer.MAX_TRACKED_PLAYERS, gate.stats().trackedPlayers());
    }

    private static List<CheckSignal> genuineFixture(UUID player, long now) {
        List<CheckSignal> signals = new ArrayList<>();
        signals.add(signal(player, "reach", "COMBAT", 10, 0.78, 55, 20.0, now - 5_000));
        signals.add(signal(player, "reach", "COMBAT", 11, 0.76, 55, 20.0, now - 4_000));
        signals.add(signal(player, "wallhit", "COMBAT", 12, 0.60, 60, 20.0, now - 3_000));
        signals.add(signal(player, "wallhit", "COMBAT", 13, 0.61, 60, 20.0, now - 2_000));
        signals.add(signal(player, "nofall", "MOVEMENT", 14, 0.66, 62, 20.0, now - 1_000));
        signals.add(signal(player, "nofall", "MOVEMENT", 15, 0.66, 62, 20.0, now));
        return List.copyOf(signals);
    }

    private static CheckSignal signal(UUID player, String id, String category, long tick,
                                      double confidence, int ping, double tps, long timestamp) {
        return new CheckSignal(player, id, id, category, tick, timestamp,
                confidence, 1.0, "controlled labelled fixture", ping, tps);
    }
}
