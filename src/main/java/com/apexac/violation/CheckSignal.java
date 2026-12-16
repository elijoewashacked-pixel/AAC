package com.apexac.violation;

import java.util.UUID;

/** A single conservative detection observation plus coarse server context captured at acceptance. */
public record CheckSignal(
        UUID playerId,
        String checkId,
        String checkName,
        String category,
        long serverTick,
        long timestampMillis,
        double confidence,
        double violationAdded,
        String detail,
        int pingMillis,
        double serverTps
) {
    /** Backwards-compatible constructor for checks, integrations and older tests. */
    public CheckSignal(UUID playerId, String checkId, String checkName, String category,
                       long serverTick, long timestampMillis, double confidence,
                       double violationAdded, String detail) {
        this(playerId, checkId, checkName, category, serverTick, timestampMillis,
                confidence, violationAdded, detail, -1, -1.0);
    }

    public CheckSignal {
        if (playerId == null) throw new IllegalArgumentException("playerId");
        if (checkId == null || checkId.isBlank()) throw new IllegalArgumentException("checkId");
        checkId = sanitize(checkId, 64).toLowerCase(java.util.Locale.ROOT);
        checkName = sanitize(checkName == null ? checkId : checkName, 96);
        if (checkName.isBlank()) checkName = checkId;
        category = sanitize(category == null ? "OTHER" : category, 32).toUpperCase(java.util.Locale.ROOT);
        if (category.isBlank()) category = "OTHER";
        serverTick = Math.max(0L, serverTick);
        long now = System.currentTimeMillis();
        if (timestampMillis <= 0L || timestampMillis > now) timestampMillis = now;
        if (!Double.isFinite(confidence)) confidence = 0.0;
        confidence = Math.max(0.0, Math.min(1.0, confidence));
        if (!Double.isFinite(violationAdded) || violationAdded < 0.0) violationAdded = 0.0;
        violationAdded = Math.min(100.0, violationAdded);
        detail = sanitize(detail, 240);
        pingMillis = pingMillis < 0 ? -1 : Math.min(10_000, pingMillis);
        if (!Double.isFinite(serverTps) || serverTps < 0.0) serverTps = -1.0;
        else serverTps = Math.min(20.0, serverTps);
    }

    /** Return a copy enriched with coarse conditions observed when APEX accepted the signal. */
    public CheckSignal withRuntimeContext(int ping, double tps) {
        return new CheckSignal(playerId, checkId, checkName, category, serverTick, timestampMillis,
                confidence, violationAdded, detail, ping, tps);
    }

    public boolean hasRuntimeContext() {
        return pingMillis >= 0 || serverTps >= 0.0;
    }

    private static String sanitize(String value, int max) {
        if (value == null) return "";
        String safe = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return safe.length() <= max ? safe : safe.substring(0, max);
    }
}
