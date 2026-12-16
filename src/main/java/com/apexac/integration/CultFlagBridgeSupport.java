package com.apexac.integration;

import java.util.Locale;
import java.util.Map;

/** Pure helpers for normalizing and throttling upstream CultAC evidence. */
final class CultFlagBridgeSupport {
    static final long DEDUPE_WINDOW_NANOS = 2_000_000_000L;
    static final long STALE_WINDOW_NANOS = 60_000_000_000L;
    static final int MAX_TRACKED_KEYS = 4_096;

    private CultFlagBridgeSupport() { }

    static String stableCheckId(String stableKey, String displayName) {
        String source = stableKey == null || stableKey.isBlank() ? displayName : stableKey;
        if (source == null || source.isBlank()) source = "unknown";
        String normalized = source.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]", "-")
                .replaceAll("-+", "-");
        if (normalized.isBlank()) normalized = "unknown";
        if (normalized.length() > 56) normalized = normalized.substring(0, 56);
        return "cultac." + normalized;
    }

    /** Caller must serialize access to the map. */
    static boolean admit(Map<String, Long> lastSeen, String key, long nowNanos) {
        Long previous = lastSeen.get(key);
        if (previous != null && nowNanos >= previous
                && nowNanos - previous < DEDUPE_WINDOW_NANOS) {
            return false;
        }
        lastSeen.put(key, nowNanos);
        return true;
    }

    /** Removes stale keys before a new distinct key is added to a full map. */
    static void pruneStale(Map<String, Long> lastSeen, long nowNanos) {
        lastSeen.entrySet().removeIf(entry -> nowNanos >= entry.getValue()
                && nowNanos - entry.getValue() > STALE_WINDOW_NANOS);
    }
}
