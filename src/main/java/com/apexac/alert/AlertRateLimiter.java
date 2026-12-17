package com.apexac.alert;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Bounded per-player alert throttling with an optional independent global staff window. */
public final class AlertRateLimiter {
    private static final int MAX_TRACKED_PLAYERS = 2048;
    private final LinkedHashMap<UUID, Window> windows = new LinkedHashMap<>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Window> eldest) {
            return size() > MAX_TRACKED_PLAYERS;
        }
    };
    private final Window globalWindow = new Window();

    public synchronized boolean allow(UUID playerId, long nowNanos, long cooldownMillis, int maximumPerMinute) {
        if (playerId == null) return false;
        Window window = windows.computeIfAbsent(playerId, ignored -> new Window());
        long safeCooldownMillis = safeCooldown(cooldownMillis);
        if (!window.canAllow(nowNanos, safeCooldownMillis * 1_000_000L,
                Math.max(1, Math.min(60, maximumPerMinute)))) return false;
        window.record(nowNanos);
        return true;
    }

    /**
     * Atomically applies both per-player and global limits. A denied global check does
     * not consume the player's own cooldown/window, so one busy player cannot poison
     * another player's next eligible attempt.
     */
    public synchronized boolean allow(UUID playerId, long nowNanos,
                                      long playerCooldownMillis, int maximumPerPlayerPerMinute,
                                      long globalCooldownMillis, int maximumGlobalPerMinute) {
        if (playerId == null) return false;
        Window playerWindow = windows.computeIfAbsent(playerId, ignored -> new Window());
        long playerCooldown = safeCooldown(playerCooldownMillis) * 1_000_000L;
        long globalCooldown = safeCooldown(globalCooldownMillis) * 1_000_000L;
        int playerMaximum = Math.max(1, Math.min(60, maximumPerPlayerPerMinute));
        int globalMaximum = Math.max(1, Math.min(60, maximumGlobalPerMinute));
        if (!playerWindow.canAllow(nowNanos, playerCooldown, playerMaximum)
                || !globalWindow.canAllow(nowNanos, globalCooldown, globalMaximum)) return false;
        playerWindow.record(nowNanos);
        globalWindow.record(nowNanos);
        return true;
    }

    private static long safeCooldown(long millis) {
        return Math.max(0L, Math.min(60_000L, millis));
    }

    public synchronized void remove(UUID playerId) {
        if (playerId != null) windows.remove(playerId);
    }

    public synchronized void clear() {
        windows.clear();
        globalWindow.clear();
    }

    synchronized int trackedPlayerCount() { return windows.size(); }

    private static final class Window {
        private static final long MINUTE_NANOS = 60_000_000_000L;
        private final long[] recent = new long[60];
        private int index;
        private int size;
        private long lastAlert;
        private boolean hasLastAlert;

        private boolean canAllow(long now, long cooldown, int maximum) {
            if (hasLastAlert) {
                long elapsed = now - lastAlert;
                if (elapsed >= 0L && elapsed < cooldown) return false;
            }

            int active = 0;
            for (int i = 0; i < size; i++) {
                long timestamp = recent[(index - 1 - i + recent.length) % recent.length];
                long age = now - timestamp;
                if (age >= 0L && age < MINUTE_NANOS) active++;
            }
            return active < maximum;
        }

        private void record(long now) {
            recent[index] = now;
            index = (index + 1) % recent.length;
            if (size < recent.length) size++;
            lastAlert = now;
            hasLastAlert = true;
        }

        private void clear() {
            java.util.Arrays.fill(recent, 0L);
            index = size = 0;
            lastAlert = 0L;
            hasLastAlert = false;
        }
    }
}
