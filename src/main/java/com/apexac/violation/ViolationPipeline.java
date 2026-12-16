package com.apexac.violation;

import com.apexac.alert.AlertService;
import com.apexac.assistant.AutomaticFlagReviewer;
import com.apexac.check.CheckRegistry;
import com.apexac.evidence.EvidenceService;
import com.apexac.punishment.PunishmentManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Central route from a detection signal to bounded evidence, staff alerts and optional policy. */
public final class ViolationPipeline {
    private final Plugin plugin;
    private final ViolationEngine engine;
    private final CheckRegistry registry;
    private final EvidenceService evidence;
    private final AlertService alerts;
    private final PunishmentManager punishments;
    private final AutomaticFlagReviewer automaticReviewer = new AutomaticFlagReviewer();
    // One deferred end-of-burst review per player. The map is capped independently of the
    // review engine so a burst of API submissions cannot create unbounded scheduler tasks.
    private final LinkedHashMap<UUID, BukkitTask> deferredReviewTasks = new LinkedHashMap<>(64, 0.75f, true);
    private final AtomicLong acceptedSignals = new AtomicLong();
    private final ConcurrentHashMap<String, LongAdder> acceptedSignalsByCheck = new ConcurrentHashMap<>();
    private volatile CheckSignal lastAcceptedSignal;

    public ViolationPipeline(Plugin plugin, ViolationEngine engine, CheckRegistry registry,
                             EvidenceService evidence, AlertService alerts, PunishmentManager punishments) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.engine = Objects.requireNonNull(engine, "engine");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.evidence = Objects.requireNonNull(evidence, "evidence");
        this.alerts = alerts;
        this.punishments = punishments;
    }

    public void accept(CheckSignal signal) {
        if (signal == null || !plugin.isEnabled()) return;
        if (!Bukkit.isPrimaryThread()) {
            try {
                Bukkit.getScheduler().runTask(plugin, () -> accept(signal));
            } catch (RuntimeException ignored) {
                // Scheduler shutdown or plugin disable can race a custom async signal;
                // drop it rather than touching Bukkit APIs from the caller thread.
            }
            return;
        }

        CheckSignal accepted = captureRuntimeContext(signal);
        engine.record(accepted);
        acceptedSignals.incrementAndGet();
        lastAcceptedSignal = accepted;
        // Count only registered check IDs, so a third-party API caller cannot grow this map
        // without bound by submitting arbitrary check names.
        if (registry.get(accepted.checkId()) != null) {
            acceptedSignalsByCheck.computeIfAbsent(accepted.checkId(), ignored -> new LongAdder()).increment();
        }
        registry.recordViolation(accepted.playerId(), accepted.checkId(), accepted.violationAdded());
        double total = engine.getTotalViolationLevel(accepted.playerId());
        evidence.record(accepted, total);
        int ping = accepted.pingMillis();
        double tps = accepted.serverTps() >= 0.0 ? accepted.serverTps() : 20.0;

        // Every signal is recorded first, then automatically reviewed against the bounded
        // recent history. History snapshots and the full review are throttled per player.
        long nowMillis = System.currentTimeMillis();
        long nowNanos = System.nanoTime();
        AutomaticFlagReviewer.Decision decision = automaticReviewer.evaluate(
                accepted.playerId(), () -> engine.getRecentSignals(accepted.playerId(), 128),
                nowMillis, nowNanos);
        if (alerts != null) {
            boolean delivered = alerts.publishReviewed(accepted, total, ping, tps,
                    decision.review(), decision.shouldAttemptStaffBroadcast());
            if (delivered) automaticReviewer.markStaffBroadcastDelivered(accepted.playerId());
        }
        // If more signals arrived inside the review throttle, schedule one coalesced review
        // after the interval. This ensures the final signal in a short burst is not left
        // permanently unevaluated merely because no further event arrives.
        if (!decision.reviewedNow()) scheduleDeferredReview(accepted.playerId(),
                decision.globalLimitDeferred() ? 20L : 10L);
        // Punishment policy remains separate from staff alert review and is disabled by
        // default. The reviewer does not turn a flag into an automatic punishment.
        if (punishments != null) punishments.evaluate(accepted, total);
    }

    /**
     * Captures coarse conditions at the point the signal enters the main-thread pipeline.
     * Ping is used only as a warning context indicator, never as movement compensation.
     */
    private CheckSignal captureRuntimeContext(CheckSignal signal) {
        Player player = Bukkit.getPlayer(signal.playerId());
        int ping = -1;
        if (player != null) {
            try {
                ping = Math.max(0, player.getPing());
            } catch (RuntimeException | LinkageError ignored) {
                // Missing ping telemetry must not block evidence acceptance.
            }
        }

        double tps = -1.0;
        try {
            double[] recentTps = Bukkit.getTPS();
            if (recentTps != null && recentTps.length > 0 && Double.isFinite(recentTps[0])) {
                tps = Math.max(0.0, Math.min(20.0, recentTps[0]));
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Missing TPS telemetry must not block evidence acceptance.
        }
        return signal.withRuntimeContext(ping, tps);
    }

    public long getAcceptedSignalCount() { return acceptedSignals.get(); }
    public long getAcceptedSignalCount(String checkId) {
        if (checkId == null) return 0L;
        LongAdder count = acceptedSignalsByCheck.get(checkId.trim().toLowerCase(java.util.Locale.ROOT));
        return count == null ? 0L : count.sum();
    }
    public CheckSignal getLastAcceptedSignal() { return lastAcceptedSignal; }
    public AutomaticFlagReviewer.Stats getAutomaticReviewStats() { return automaticReviewer.stats(); }

    public void removePlayer(UUID playerId) {
        automaticReviewer.remove(playerId);
        BukkitTask task = deferredReviewTasks.remove(playerId);
        if (task != null) task.cancel();
    }

    public void clearAutomaticReviewState() {
        for (BukkitTask task : deferredReviewTasks.values()) task.cancel();
        deferredReviewTasks.clear();
        automaticReviewer.clear();
    }

    private void scheduleDeferredReview(UUID playerId, long delayTicks) {
        if (playerId == null || deferredReviewTasks.containsKey(playerId) || !plugin.isEnabled()) return;
        if (deferredReviewTasks.size() >= AutomaticFlagReviewer.MAX_TRACKED_PLAYERS) {
            var eldest = deferredReviewTasks.entrySet().iterator();
            if (eldest.hasNext()) {
                Map.Entry<UUID, BukkitTask> entry = eldest.next();
                entry.getValue().cancel();
                eldest.remove();
            }
        }
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            deferredReviewTasks.remove(playerId);
            if (!plugin.isEnabled()) return;
            List<CheckSignal> recent = engine.getRecentSignals(playerId, 128);
            if (recent.isEmpty()) return;
            CheckSignal latest = recent.get(0); // ViolationEngine returns newest-first.
            double total = engine.getTotalViolationLevel(playerId);
            int ping = latest.pingMillis();
            double tps = latest.serverTps() >= 0.0 ? latest.serverTps() : 20.0;
            AutomaticFlagReviewer.Decision deferredDecision = automaticReviewer.evaluate(
                    playerId, () -> recent, System.currentTimeMillis(), System.nanoTime());
            if (alerts != null) {
                boolean delivered = alerts.publishReviewed(latest, total, ping, tps,
                        deferredDecision.review(), deferredDecision.shouldAttemptStaffBroadcast());
                if (delivered) automaticReviewer.markStaffBroadcastDelivered(playerId);
            }
            if (!deferredDecision.reviewedNow()) scheduleDeferredReview(playerId,
                    deferredDecision.globalLimitDeferred() ? 20L : 10L);
        }, delayTicks);
        deferredReviewTasks.put(playerId, task);
    }
}
