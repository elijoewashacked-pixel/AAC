package com.apexac.check;

import com.apexac.combat.CombatAction;
import com.apexac.packet.PacketSample;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.movement.ImpulseRecord;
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
        check.setEnabled(enabled && check.hasObservableInput());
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

    /** Dispatches server-observed inventory, projectile and totem actions on the primary thread. */
    public void onCombatAction(Player player, CombatAction action) {
        for (DetectionCheck check : checks) if (check.isEnabled() && check.handlesCombatAction()) {
            CheckStats metric = stats.get(check.id());
            try { check.onCombatAction(player, action); metric.successes.increment(); metric.lastCallMillis = System.currentTimeMillis(); }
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

    /** Dispatches server-observed velocity/knockback events on the primary thread. */
    public void onImpulse(Player player, ImpulseRecord impulse) {
        for (DetectionCheck check : checks) if (check.isEnabled() && check.handlesImpulse()) {
            CheckStats metric = stats.get(check.id());
            metric.impulses.increment();
            try { check.onImpulse(player, impulse); metric.successes.increment(); metric.lastCallMillis = System.currentTimeMillis(); }
            catch (RuntimeException ex) { disableAfterFailure(check, metric, ex); }
        }
    }

    /** Completes the delayed response observation; disabled checks still receive it to clear pending state. */
    public void onImpulseWindowComplete(Player player, ImpulseRecord impulse) {
        for (DetectionCheck check : checks) if (check.handlesImpulse()) {
            CheckStats metric = stats.get(check.id());
            if (metric == null) continue;
            try { check.onImpulseWindowComplete(player, impulse); }
            catch (RuntimeException ex) { disableAfterFailure(check, metric, ex); }
        }
    }

    public void onTeleport(UUID playerId) {
        for (DetectionCheck check : checks) {
            try { check.onTeleport(playerId); }
            catch (RuntimeException ex) {
                CheckStats metric = stats.get(check.id());
                if (metric != null) disableAfterFailure(check, metric, ex);
            }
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
        metric.faulted = true;
        metric.faultReason = describeFailure(error);
        check.setEnabled(false);
        if (metric.failureLogged.compareAndSet(false, true) && logger != null) {
            logger.log(Level.SEVERE, "Disabled APEX AC check '" + check.id()
                    + "' after an internal error. It will remain disabled until an administrator explicitly re-enables it.", error);
        }
    }

    /** Applies persisted configuration without clearing a runtime fault latch. */
    public boolean setConfiguredEnabled(String id, boolean enabled) {
        for (DetectionCheck check : checks) {
            if (!check.id().equalsIgnoreCase(id)) continue;
            if (enabled && !check.hasObservableInput()) return false;
            CheckStats metric = stats.get(check.id());
            check.setEnabled(enabled && (metric == null || !metric.faulted));
            return true;
        }
        return false;
    }

    /** Explicit administrator re-enable. This clears the runtime fault latch and its displayed reason. */
    public boolean rearm(String id, boolean enabled) {
        for (DetectionCheck check : checks) {
            if (!check.id().equalsIgnoreCase(id)) continue;
            if (enabled && !check.hasObservableInput()) return false;
            CheckStats metric = stats.get(check.id());
            if (metric != null) {
                metric.faulted = false;
                metric.faultReason = "";
                metric.failureLogged.set(false);
            }
            check.setEnabled(enabled);
            return true;
        }
        return false;
    }

    private static String describeFailure(RuntimeException error) {
        if (error == null) return "Unknown runtime error";
        String message = error.getMessage();
        String result = error.getClass().getSimpleName();
        if (message != null && !message.isBlank()) result += ": " + message;
        result = result.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return result.length() <= 180 ? result : result.substring(0, 180);
    }

    public List<DetectionCheck> all() { return List.copyOf(checks); }

    public List<RuntimeSnapshot> runtimeSnapshots() {
        ArrayList<RuntimeSnapshot> result = new ArrayList<>(checks.size());
        for (DetectionCheck check : checks) {
            CheckStats metric = stats.get(check.id());
            if (metric == null) continue;
            result.add(new RuntimeSnapshot(check.id(), check.isEnabled(), metric.swings.sum(), metric.hits.sum(),
                    metric.packets.sum(), metric.movements.sum(), metric.impulses.sum(), metric.successes.sum(), metric.failures.sum(),
                    metric.lastCallMillis, metric.faulted, metric.faultReason));
        }
        return List.copyOf(result);
    }

    /** Explicit state change. Enabling through this method is treated as an administrator re-arm. */
    public boolean setEnabled(String id, boolean enabled) {
        return enabled ? rearm(id, true) : setConfiguredEnabled(id, false);
    }

    public void clear() {
        for (DetectionCheck check : checks) check.clear();
        checks.clear();
        stats.clear();
    }

    public record RuntimeSnapshot(String checkId, boolean enabled, long swingEvents, long hitEvents,
                                  long packetEvents, long movementEvents, long impulseEvents, long successfulCalls, long failures,
                                  long lastCallMillis, boolean faulted, String faultReason) { }

    private static final class CheckStats {
        private final LongAdder swings = new LongAdder();
        private final LongAdder hits = new LongAdder();
        private final LongAdder packets = new LongAdder();
        private final LongAdder movements = new LongAdder();
        private final LongAdder impulses = new LongAdder();
        private final LongAdder successes = new LongAdder();
        private final LongAdder failures = new LongAdder();
        private final AtomicBoolean failureLogged = new AtomicBoolean();
        private volatile long lastCallMillis;
        private volatile boolean faulted;
        private volatile String faultReason = "";
    }
}
