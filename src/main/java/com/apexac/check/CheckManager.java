package com.apexac.check;

import com.apexac.combat.CombatAction;
import com.apexac.packet.PacketSample;
import com.apexac.movement.MovementStateSnapshot;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Event-driven check dispatcher with per-check runtime counters and failure isolation. */
public final class CheckManager {
    private final CheckRegistry registry;
    private final List<DetectionCheck> checks = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final ConcurrentHashMap<String, CheckStats> stats = new ConcurrentHashMap<>();
    private final Logger logger;

    public CheckManager(CheckRegistry registry) { this(registry, null); }
    public CheckManager(CheckRegistry registry, Logger logger) {
        this.registry = java.util.Objects.requireNonNull(registry, "registry");
        this.logger = logger;
    }

    public void register(DetectionCheck check, boolean enabled) {
        check.setEnabled(enabled);
        registry.register(check);
        checks.add(check);
        stats.put(check.id(), new CheckStats());
    }

    public void onSwing(Player player, CombatAction action) {
        for (DetectionCheck check : checks) if (check.isEnabled() && check.handlesSwing()) {
            CheckStats metric = stats.get(check.id());
            metric.swings.increment();
            try { check.onSwing(player, action); metric.successes.increment(); metric.lastCallMillis = System.currentTimeMillis(); }
            catch (RuntimeException ex) { disableAfterFailure(check, metric, ex); }
        }
    }

    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        for (DetectionCheck check : checks) if (check.isEnabled() && check.handlesConfirmedHit()) {
            CheckStats metric = stats.get(check.id());
            metric.hits.increment();
            try { check.onConfirmedHit(attacker, target, action); metric.successes.increment(); metric.lastCallMillis = System.currentTimeMillis(); }
            catch (RuntimeException ex) { disableAfterFailure(check, metric, ex); }
        }
    }

    public void onPacket(Player player, PacketSample sample) {
        for (DetectionCheck check : checks) if (check.isEnabled() && check.handlesPacket()) {
            CheckStats metric = stats.get(check.id());
            metric.packets.increment();
            try { check.onPacket(player, sample); metric.successes.increment(); metric.lastCallMillis = System.currentTimeMillis(); }
            catch (RuntimeException ex) { disableAfterFailure(check, metric, ex); }
        }
    }

    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        for (DetectionCheck check : checks) if (check.isEnabled() && check.handlesMovement()) {
            CheckStats metric = stats.get(check.id());
            metric.movements.increment();
            try { check.onMovement(player, previous, current); metric.successes.increment(); metric.lastCallMillis = System.currentTimeMillis(); }
            catch (RuntimeException ex) { disableAfterFailure(check, metric, ex); }
        }
    }

    public void onQuit(UUID playerId) {
        for (DetectionCheck check : checks) {
            try { check.onQuit(playerId); }
            catch (RuntimeException ex) {
                CheckStats metric = stats.get(check.id());
                if (metric != null) disableAfterFailure(check, metric, ex);
            }
        }
    }

    private void disableAfterFailure(DetectionCheck check, CheckStats metric, RuntimeException error) {
        metric.failures.increment();
        check.setEnabled(false);
        if (metric.failureLogged.compareAndSet(false, true) && logger != null) {
            logger.log(Level.SEVERE, "Disabled APEX AC check '" + check.id() + "' after an internal error. Check the stack trace before re-enabling it.", error);
        }
    }

    public List<DetectionCheck> all() { return List.copyOf(checks); }

    public List<RuntimeSnapshot> runtimeSnapshots() {
        ArrayList<RuntimeSnapshot> result = new ArrayList<>(checks.size());
        for (DetectionCheck check : checks) {
            CheckStats metric = stats.get(check.id());
            if (metric == null) continue;
            result.add(new RuntimeSnapshot(check.id(), check.isEnabled(), metric.swings.sum(), metric.hits.sum(),
                    metric.packets.sum(), metric.movements.sum(), metric.successes.sum(), metric.failures.sum(), metric.lastCallMillis));
        }
        return List.copyOf(result);
    }

    public boolean setEnabled(String id, boolean enabled) {
        for (DetectionCheck check : checks) if (check.id().equalsIgnoreCase(id)) { check.setEnabled(enabled); return true; }
        return false;
    }

    public void clear() {
        for (DetectionCheck check : checks) check.clear();
        checks.clear();
        stats.clear();
    }

    public record RuntimeSnapshot(String checkId, boolean enabled, long swingEvents, long hitEvents,
                                  long packetEvents, long movementEvents, long successfulCalls, long failures, long lastCallMillis) { }

    private static final class CheckStats {
        private final LongAdder swings = new LongAdder();
        private final LongAdder hits = new LongAdder();
        private final LongAdder packets = new LongAdder();
        private final LongAdder movements = new LongAdder();
        private final LongAdder successes = new LongAdder();
        private final LongAdder failures = new LongAdder();
        private final AtomicBoolean failureLogged = new AtomicBoolean();
        private volatile long lastCallMillis;
    }
}
