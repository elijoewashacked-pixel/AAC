package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Conservative sustained horizontal-speed review check. It measures completed server-tick
 * displacement windows, skips common acceleration/environment contexts, and never corrects
 * or punishes movement. Thresholds intentionally favor low false-positive risk over coverage.
 */
public final class SpeedCheck extends AbstractDetectionCheck {
    private static final int WINDOW_TICKS = 20;
    private static final int REQUIRED_HIGH_WINDOWS = 4;
    private static final long ALERT_COOLDOWN_MILLIS = 10_000L;
    private static final double MINIMUM_THRESHOLD = 0.46;
    private final Map<UUID, PlayerWindow> windows = new HashMap<>();

    public SpeedCheck(Consumer<CheckSignal> sink) {
        super("speed", "Sustained Horizontal Speed", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (!eligible(player, current) || !previous.worldId().equals(current.worldId())
                || current.serverTick() < previous.serverTick()) {
            windows.remove(id);
            return;
        }

        double dx = current.x() - previous.x();
        double dz = current.z() - previous.z();
        double distance = Math.hypot(dx, dz);
        if (!Double.isFinite(distance) || distance > 8.0) {
            windows.remove(id);
            return;
        }
        PlayerWindow state = windows.computeIfAbsent(id, ignored -> new PlayerWindow());
        if (!state.record(current.serverTick(), distance)) return;

        double movementAttribute = 0.10;
        AttributeInstance attribute = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attribute != null && Double.isFinite(attribute.getValue()) && attribute.getValue() > 0.0) {
            movementAttribute = attribute.getValue();
        }
        double allowedAverage = Math.max(MINIMUM_THRESHOLD, movementAttribute * 4.5);
        double average = state.averagePerTick();
        if (average > allowedAverage) state.highWindows++;
        else state.highWindows = 0;

        long now = System.currentTimeMillis();
        if (state.highWindows >= REQUIRED_HIGH_WINDOWS && now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(id, 0.56, 0.35,
                    String.format(java.util.Locale.ROOT,
                            "Sustained horizontal travel averaged %.3f blocks/tick over %d completed ticks (review threshold %.3f). Acceleration, collision, potion, and server-context checks are conservative; review evidence only.",
                            average, WINDOW_TICKS, allowedAverage));
            state.lastSignalMillis = now;
            state.highWindows = 0;
        }
    }

    private static boolean eligible(Player player, MovementStateSnapshot s) {
        if (!"SURVIVAL".equals(s.gameModeName()) && !"ADVENTURE".equals(s.gameModeName())) return false;
        if (s.recentTeleport() || s.recentImpulse() || s.inWater() || s.inLava() || s.inPowderedSnow()
                || s.gliding() || s.swimming() || s.climbing() || s.riding() || s.flying()
                || s.allowFlight() || s.riptiding()) return false;
        if (player.hasPotionEffect(PotionEffectType.SPEED) || player.hasPotionEffect(PotionEffectType.JUMP_BOOST)) return false;
        String below = s.blockBelowMaterialName().toUpperCase(java.util.Locale.ROOT);
        return !(below.contains("ICE") || below.contains("SLIME") || below.contains("HONEY")
                || below.contains("SOUL_SAND") || below.contains("SOUL_SOIL")
                || below.contains("COBWEB") || below.contains("POWDER_SNOW")
                || below.equals("WATER") || below.equals("LAVA"));
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    static final class PlayerWindow {
        private final TickDistanceWindow distanceWindow = new TickDistanceWindow(WINDOW_TICKS);
        private int highWindows;
        private long lastSignalMillis;

        boolean record(long tick, double distance) {
            return distanceWindow.record(tick, distance);
        }

        double averagePerTick() { return distanceWindow.averagePerTick(); }
    }

}
