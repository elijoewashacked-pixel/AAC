package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Narrow review-only checks for unusually high single-step height, jump height, or jump range.
 * They use server-observed movement only and deliberately never correct or punish movement.
 */
public final class MovementBurstCheck extends AbstractDetectionCheck {
    public enum Mode { STEP, HIGH_JUMP, LONG_JUMP }

    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;
    private final Mode mode;
    private final Map<UUID, JumpWindow> windows = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public MovementBurstCheck(String id, String name, Mode mode, Consumer<CheckSignal> sink) {
        super(id, name, CheckCategory.MOVEMENT, sink);
        this.mode = java.util.Objects.requireNonNull(mode, "mode");
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (!eligible(player, previous, current)) {
            windows.remove(id);
            return;
        }

        long tickGap = current.serverTick() - previous.serverTick();
        double dx = current.x() - previous.x();
        double dz = current.z() - previous.z();
        double horizontal = Math.hypot(dx, dz);
        double vertical = current.y() - previous.y();
        if (!Double.isFinite(horizontal) || !Double.isFinite(vertical) || horizontal > 3.0) {
            windows.remove(id);
            return;
        }

        if (mode == Mode.STEP) {
            boolean previousSupported = !MovementDetectorRules.isAirMaterial(previous.blockBelowMaterialName());
            boolean currentSupported = !MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName());
            if (MovementBurstRules.isStepOutlier(vertical, horizontal, tickGap, previousSupported, currentSupported)) {
                report(player, 0.48, 0.25,
                        String.format(java.util.Locale.ROOT,
                                "A single accepted movement sample rose %.2f blocks with %.2f horizontal displacement over %d server ticks while support was observed at both ends. Stairs, custom step attributes and plugin movement can still explain this; review only.",
                                vertical, horizontal, tickGap));
            }
            return;
        }

        JumpWindow state = windows.get(id);
        if (state == null) {
            boolean tookOff = !MovementDetectorRules.isAirMaterial(previous.blockBelowMaterialName())
                    && current.velocityY() >= 0.15 && vertical > 0.02;
            if (!tookOff) return;
            state = new JumpWindow(previous.serverTick(), previous.x(), previous.y(), previous.z());
            windows.put(id, state);
        }

        long elapsed = current.serverTick() - state.startTick;
        if (elapsed < 0L || elapsed > 12L || tickGap > 2L) {
            windows.remove(id);
            return;
        }

        state.lastTick = current.serverTick();
        state.maximumY = Math.max(state.maximumY, current.y());
        state.pathDistance += horizontal;
        double netDistance = Math.hypot(current.x() - state.startX, current.z() - state.startZ);
        double maximumRise = state.maximumY - state.startY;

        if (mode == Mode.HIGH_JUMP && MovementBurstRules.isHighJumpOutlier(
                maximumRise, Math.max(1L, elapsed), hasUnsupportedPotion(player))) {
            report(player, 0.52, 0.30,
                    String.format(java.util.Locale.ROOT,
                            "Observed jump rose %.2f blocks above its takeoff sample within %d ticks without common jump/levitation effects or a tracked external impulse. This is a movement heuristic, not a physics proof.",
                            maximumRise, Math.max(1L, elapsed)));
            windows.remove(id);
            return;
        }

        if (mode == Mode.LONG_JUMP && MovementBurstRules.isLongJumpOutlier(
                state.pathDistance, netDistance, Math.max(1L, elapsed), hasUnsupportedPotion(player))) {
            report(player, 0.52, 0.30,
                    String.format(java.util.Locale.ROOT,
                            "Airborne jump path reached %.2f blocks (net %.2f) within %d ticks without a tracked impulse or common movement effects. Knockback-like plugin motion and client/server timing can affect this; review only.",
                            state.pathDistance, netDistance, Math.max(1L, elapsed)));
            windows.remove(id);
            return;
        }

        // A landing or a clear descent after the jump episode ends the window.
        if (!MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName())
                && current.serverTick() > state.startTick && current.velocityY() <= 0.05) {
            windows.remove(id);
        } else if (current.velocityY() < -0.12 && elapsed > 8L) {
            windows.remove(id);
        }
    }

    private void report(Player player, double confidence, double vl, String detail) {
        long now = System.currentTimeMillis();
        long previous = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now < previous || now - previous < ALERT_COOLDOWN_MILLIS) return;
        cooldowns.put(player.getUniqueId(), now);
        signal(player.getUniqueId(), confidence, vl, detail);
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!previous.worldId().equals(current.worldId())) return false;
        if (!"SURVIVAL".equals(current.gameModeName()) && !"ADVENTURE".equals(current.gameModeName())) return false;
        if (current.recentTeleport() || previous.recentTeleport()
                || current.recentImpulse() || previous.recentImpulse()
                || current.inWater() || current.inLava() || current.inPowderedSnow()
                || current.gliding() || current.swimming() || current.climbing()
                || current.riding() || current.flying() || current.allowFlight() || current.riptiding()) return false;
        return !hasUnsupportedPotion(player);
    }

    private static boolean hasUnsupportedPotion(Player player) {
        return player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                || player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.SPEED);
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); cooldowns.remove(playerId); }
    @Override public void onTeleport(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); cooldowns.clear(); }

    private static final class JumpWindow {
        private final long startTick;
        private final double startX, startY, startZ;
        private double maximumY;
        private double pathDistance;
        private long lastTick;

        private JumpWindow(long startTick, double startX, double startY, double startZ) {
            this.startTick = startTick;
            this.startX = startX;
            this.startY = startY;
            this.startZ = startZ;
            this.maximumY = startY;
            this.lastTick = startTick;
        }
    }
}
