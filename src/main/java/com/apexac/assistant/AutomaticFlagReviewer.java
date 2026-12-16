package com.apexac.assistant;

import com.apexac.violation.CheckSignal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Lightweight automatic front-gate for staff alerts.
 *
 * Every accepted signal updates the player's review state, but the relatively more
 * expensive rolling evidence review runs at most once per interval per player. State is
 * bounded and kept on the server thread by ViolationPipeline.
 */
public final class AutomaticFlagReviewer {
    public static final long MIN_REVIEW_INTERVAL_NANOS = 400_000_000L;
    public static final long BROADCAST_RETRY_INTERVAL_NANOS = 5_000_000_000L;
    public static final int MAX_TRACKED_PLAYERS = 1_024;
    /** Global ceiling keeps review work bounded even on unusually high-player-count servers. */
    public static final int MAX_GLOBAL_REVIEWS_PER_SECOND = 100;

    private final FlagReviewEngine engine;
    private final LinkedHashMap<UUID, PlayerState> states = new LinkedHashMap<>(64, 0.75f, true);
    private long totalReviews;
    private long heldReviews;
    private long approvedReviews;
    private long globallyThrottledReviews;
    private long globalWindowStartNanos;
    private int globalWindowReviews;
    private boolean globalWindowInitialized;

    public AutomaticFlagReviewer() {
        this(new FlagReviewEngine());
    }

    public AutomaticFlagReviewer(FlagReviewEngine engine) {
        this.engine = engine == null ? new FlagReviewEngine() : engine;
    }

    /**
     * Reviews a player's bounded recent history. The supplier is not invoked when the
     * per-player interval has not elapsed, avoiding a history copy on every signal.
     */
    public synchronized Decision evaluate(UUID playerId,
                                          Supplier<List<CheckSignal>> recentSignals,
                                          long nowMillis,
                                          long nowNanos) {
        if (playerId == null || recentSignals == null) {
            return new Decision(inconclusive(), false, false, false);
        }

        PlayerState state = states.get(playerId);
        if (state == null) {
            state = new PlayerState();
            states.put(playerId, state);
            trimStates();
        }

        if (state.lastSignalMillis > 0L
                && nowMillis - state.lastSignalMillis > FlagReviewEngine.REVIEW_WINDOW_MILLIS) {
            state.resetEpisode();
        }
        state.lastSignalMillis = Math.max(state.lastSignalMillis, nowMillis);

        boolean reviewDue = state.lastReviewNanos == 0L
                || nowNanos - state.lastReviewNanos >= MIN_REVIEW_INTERVAL_NANOS
                || nowNanos < state.lastReviewNanos;
        boolean globalLimitDeferred = false;
        if (reviewDue) {
            if (!reserveGlobalReviewSlot(nowNanos)) {
                globallyThrottledReviews++;
                globalLimitDeferred = true;
            } else {
                List<CheckSignal> signals;
                try {
                    signals = recentSignals.get();
                } catch (RuntimeException ignored) {
                    signals = List.of();
                }
                state.lastResult = engine.review(playerId, signals, nowMillis);
                state.lastReviewNanos = nowNanos;
                totalReviews++;
                if (state.lastResult.verdict() == FlagReviewEngine.Verdict.LIKELY_GENUINE) {
                    approvedReviews++;
                } else {
                    heldReviews++;
                }
            }
        }

        FlagReviewEngine.ReviewResult result = state.lastResult == null ? inconclusive() : state.lastResult;
        // Staff should see one clearly-labelled review notice even when evidence is
        // inconclusive. Likely-false-positive episodes remain quiet. Discord stays stricter.
        boolean attemptBroadcast = result.verdict() != FlagReviewEngine.Verdict.LIKELY_FALSE_POSITIVE
                && !state.staffBroadcastDelivered
                && (state.lastBroadcastAttemptNanos == 0L
                    || nowNanos - state.lastBroadcastAttemptNanos >= BROADCAST_RETRY_INTERVAL_NANOS
                    || nowNanos < state.lastBroadcastAttemptNanos);
        if (attemptBroadcast) state.lastBroadcastAttemptNanos = nowNanos;
        return new Decision(result, attemptBroadcast, reviewDue && !globalLimitDeferred, globalLimitDeferred);
    }

    private boolean reserveGlobalReviewSlot(long nowNanos) {
        if (!globalWindowInitialized || nowNanos < globalWindowStartNanos
                || nowNanos - globalWindowStartNanos >= 1_000_000_000L) {
            globalWindowInitialized = true;
            globalWindowStartNanos = nowNanos;
            globalWindowReviews = 0;
        }
        if (globalWindowReviews >= MAX_GLOBAL_REVIEWS_PER_SECOND) return false;
        globalWindowReviews++;
        return true;
    }

    /** Mark the staff review notice as delivered only after at least one staff recipient received it. */
    public synchronized void markStaffBroadcastDelivered(UUID playerId) {
        PlayerState state = states.get(playerId);
        if (state != null) state.staffBroadcastDelivered = true;
    }

    public synchronized void remove(UUID playerId) {
        if (playerId != null) states.remove(playerId);
    }

    public synchronized void clear() {
        states.clear();
        totalReviews = heldReviews = approvedReviews = globallyThrottledReviews = 0L;
        globalWindowStartNanos = 0L;
        globalWindowReviews = 0;
        globalWindowInitialized = false;
    }

    public synchronized Stats stats() {
        return new Stats(totalReviews, heldReviews, approvedReviews, states.size(), globallyThrottledReviews);
    }

    private void trimStates() {
        while (states.size() > MAX_TRACKED_PLAYERS) {
            UUID eldest = states.keySet().iterator().next();
            states.remove(eldest);
        }
    }

    private static FlagReviewEngine.ReviewResult inconclusive() {
        return new FlagReviewEngine.ReviewResult(FlagReviewEngine.Verdict.INCONCLUSIVE,
                0, 0, 0, 0, 0, 0, List.of(),
                List.of("Not enough recent evidence has been collected yet."));
    }

    public record Decision(FlagReviewEngine.ReviewResult review,
                           boolean shouldAttemptStaffBroadcast,
                           boolean reviewedNow,
                           boolean globalLimitDeferred) { }

    public record Stats(long totalReviews, long heldReviews, long approvedReviews,
                        int trackedPlayers, long globallyThrottledReviews) { }

    private static final class PlayerState {
        private long lastSignalMillis;
        private long lastReviewNanos;
        private long lastBroadcastAttemptNanos;
        private boolean staffBroadcastDelivered;
        private FlagReviewEngine.ReviewResult lastResult;

        private void resetEpisode() {
            lastReviewNanos = 0L;
            lastBroadcastAttemptNanos = 0L;
            staffBroadcastDelivered = false;
            lastResult = null;
        }
    }
}
