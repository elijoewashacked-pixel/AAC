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
 * Review-only sustained movement while a non-player container inventory is open.
 * Plugin GUIs and server-side pushes can cause legitimate examples, so this check never
 * cancels movement and requires a long, directionally consistent sequence.
 */
public final class InventoryMoveCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_MOVING_TICKS = 8;
    private static final int MAX_WINDOW_TICKS = 32;
    private static final double MAX_PATH_DISTANCE = 5.0;
    private static final long ALERT_COOLDOWN_MILLIS = 15_000L;
    private final Map<UUID, PlayerWindow> windows = new HashMap<>();

    public InventoryMoveCheck(Consumer<CheckSignal> sink) {
        super("inventorymove", "Movement With Container Open", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (current.serverTick() <= previous.serverTick()) return;
        if (!eligible(player, previous, current)) {
            windows.remove(id);
            return;
        }

        String inventoryType = player.getOpenInventory() == null
                ? "CRAFTING" : player.getOpenInventory().getType().name();
        if (!MovementDetectorRules.isContainerInventory(inventoryType)) {
            windows.remove(id);
            return;
        }

        long tick = current.serverTick();
        double dx = current.x() - previous.x();
        double dz = current.z() - previous.z();
        double distance = Math.hypot(dx, dz);
        if (!Double.isFinite(distance) || distance < 0.06 || distance > 0.65) {
            PlayerWindow existing = windows.get(id);
            if (existing != null && tick > existing.lastTick) existing.reset(tick);
            return;
        }

        PlayerWindow state = windows.computeIfAbsent(id, ignored -> new PlayerWindow());
        if (tick <= state.lastTick) return;
        if (state.lastTick != Long.MIN_VALUE && tick != state.lastTick + 1L) state.reset(tick);
        if (state.lastTick == Long.MIN_VALUE) state.reset(tick);
        state.lastTick = tick;
        state.movingTicks++;
        state.pathDistance += distance;
        state.netX += dx;
        state.netZ += dz;
        double netDistance = Math.hypot(state.netX, state.netZ);

        if (!MovementDetectorRules.isSustainedInventoryMovement(state.movingTicks,
                netDistance, state.pathDistance)) {
            if (state.movingTicks >= MAX_WINDOW_TICKS || state.pathDistance >= MAX_PATH_DISTANCE) {
                state.reset(tick);
            }
            return;
        }

        long now = System.currentTimeMillis();
        if (now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(id, 0.57, 0.30,
                    String.format(java.util.Locale.ROOT,
                            "Player moved %.2f blocks in a mostly consistent direction over %d observed ticks while a %s container was open. Plugin menus, external pushes and custom controls can cause this; review only.",
                            netDistance, state.movingTicks, inventoryType));
            state.lastSignalMillis = now;
        }
        state.reset(tick);
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!previous.worldId().equals(current.worldId())) return false;
        if (!"SURVIVAL".equals(current.gameModeName()) && !"ADVENTURE".equals(current.gameModeName())) return false;
        if (current.recentTeleport() || current.recentImpulse() || previous.recentImpulse()
                || current.inWater() || current.inLava() || current.inPowderedSnow()
                || current.gliding() || current.swimming() || current.climbing() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding()
                || current.sprinting() || previous.sprinting()) return false;
        return !player.hasPotionEffect(PotionEffectType.SPEED)
                && !player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                && !player.hasPotionEffect(PotionEffectType.LEVITATION);
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class PlayerWindow {
        private long lastTick = Long.MIN_VALUE;
        private int movingTicks;
        private double pathDistance;
        private double netX;
        private double netZ;
        private long lastSignalMillis;

        private void reset(long tick) {
            lastTick = tick;
            movingTicks = 0;
            pathDistance = 0.0;
            netX = 0.0;
            netZ = 0.0;
        }
    }
}
