package com.apexac.integration;

import ac.grim.grimac.api.events.FlagEvent;
import com.apexac.violation.CheckSignal;
import com.apexac.violation.ViolationPipeline;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Copies completed CultAC check flags into APEX evidence.
 *
 * This listener never cancels or modifies CultAC events, packets, setbacks, or punishments.
 * It listens only to CultAC's Bukkit FlagEvent, not every movement prediction offset.
 * The event is asynchronous, so only immutable values are copied before ViolationPipeline
 * safely schedules evidence processing onto the server thread.
 */
@SuppressWarnings("removal")
public final class CultFlagBridgeListener implements Listener {
    private final ViolationPipeline pipeline;
    private final Logger logger;
    private final Map<String, Long> lastSeen = new LinkedHashMap<>();
    
    public CultFlagBridgeListener(ViolationPipeline pipeline, Logger logger) {
        this.pipeline = pipeline;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCultFlag(FlagEvent event) {
        if (event == null || pipeline == null) return;
        try {
            UUID playerId = event.getUser() == null ? null : event.getUser().getUniqueId();
            if (playerId == null || event.getCheck() == null) return;

            String checkName = safe(event.getCheck().getCheckName(), "CultAC check");
            String stableKey = safe(event.getCheck().getStableKey(), checkName);
            String checkId = CultFlagBridgeSupport.stableCheckId(stableKey, checkName);
            String dedupeKey = playerId + ":" + checkId;
            long nowNanos = System.nanoTime();
            if (!admit(dedupeKey, nowNanos)) return;

            String verbose = safe(event.getVerbose(), "");
            String detail = "Upstream CultAC flag (" + stableKey + ")";
            if (!verbose.isBlank()) detail += ": " + verbose;

            // This confidence is only a conservative ingestion weight, not a measured
            // probability that the upstream detection is correct.
            CheckSignal signal = new CheckSignal(
                    playerId,
                    checkId,
                    checkName + " (CultAC)",
                    "EXTERNAL",
                    0L, // CultAC Bukkit events do not expose the originating client tick.
                    System.currentTimeMillis(),
                    0.55,
                    0.0, // Upstream VL is not mixed into APEX's independently configured VL.
                    detail,
                    -1,
                    -1.0
            );
            pipeline.accept(signal);
        } catch (RuntimeException | LinkageError ex) {
            if (logger != null) {
                logger.log(Level.FINE, "Could not ingest an upstream CultAC flag into APEX evidence.", ex);
            }
        }
    }

    private synchronized boolean admit(String key, long nowNanos) {
        if (!lastSeen.containsKey(key) && lastSeen.size() >= CultFlagBridgeSupport.MAX_TRACKED_KEYS) {
            CultFlagBridgeSupport.pruneStale(lastSeen, nowNanos);
            if (lastSeen.size() >= CultFlagBridgeSupport.MAX_TRACKED_KEYS) return false;
        }
        return CultFlagBridgeSupport.admit(lastSeen, key, nowNanos);
    }

    public synchronized void clear() {
        lastSeen.clear();
    }

    private static String safe(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String normalized = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return normalized.length() > 160 ? normalized.substring(0, 160) : normalized;
    }
}
