package com.apexac.alert;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Bounded per-player alert throttling. Uses monotonic nanoseconds, never wall-clock time. */
public final class AlertRateLimiter {
    private static final int MAX_TRACKED_PLAYERS = 2048;
    private final LinkedHashMap<UUID, Window> windows = new LinkedHashMap<>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Window> eldest) {
            return size() > MAX_TRACKED_PLAYERS;
        }
    };

    public synchronized boolean allow(UUID playerId, long nowNanos, long cooldownMillis, int maximumPerMinute) {
        if (playerId == null) return false;
        Window window = windows.computeIfAbsent(playerId, ignored -> new Window());
        long safeCooldownMillis = Math.max(0L, Math.min(60_000L, cooldownMillis));
        return window.allow(nowNanos, safeCooldownMillis * 1_000_000L,
                Math.max(1, Math.min(60, maximumPerMinute)));
    }

    public synchronized void remove(UUID playerId) {
        if (playerId != null) windows.remove(playerId);
    }

    public synchronized void clear() { windows.clear(); }

    synchronized int trackedPlayerCount() { return windows.size(); }

    private static final class Window {
        private static final long MINUTE_NANOS = 60_000_000_000L;
        private final long[] recent = new long[60];
        private int index;
        private int size;
        private long lastAlert;
        private boolean hasLastAlert;

        private boolean allow(long now, long cooldown, int maximum) {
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
            if (active >= maximum) return false;

            recent[index] = now;
            index = (index + 1) % recent.length;
            if (size < recent.length) size++;
            lastAlert = now;
            hasLastAlert = true;
            return true;
        }
    }
}
