package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only wall-climb pattern detector. It checks a tiny, loaded-block neighborhood only
 * after a qualifying upward movement sample; it never loads chunks or changes movement.
 */
public final class SpiderCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_TICKS = 8;
    private static final int MAX_WINDOW_TICKS = 12;
    private static final long ALERT_COOLDOWN_MILLIS = 15_000L;
    private static final int[][] DIRECTION_OFFSETS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private final Map<UUID, PlayerWindow> windows = new HashMap<>();

    public SpiderCheck(Consumer<CheckSignal> sink) {
        super("spider", "Repeated Wall Climbing", CheckCategory.MOVEMENT, sink);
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

        double dx = current.x() - previous.x();
        double dz = current.z() - previous.z();
        double horizontal = Math.hypot(dx, dz);
        double vertical = current.y() - previous.y();
        boolean airborne = MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName());
        // Cheap scalar gates run before any block access. Wall checks are only performed
        // for upward movement candidates, keeping the hot movement path bounded.
        if (!Double.isFinite(vertical) || vertical < 0.025 || vertical > 0.65
                || !Double.isFinite(horizontal) || horizontal < 0.005 || horizontal > 0.65
                || !airborne) {
            resetOnNonCandidate(id, current.serverTick());
            return;
        }
        if (!MovementDetectorRules.isWallClimbSample(vertical, horizontal,
                hasVerticalWall(player.getWorld(), current), airborne, false)) {
            resetOnNonCandidate(id, current.serverTick());
            return;
        }

        PlayerWindow state = windows.computeIfAbsent(id, ignored -> new PlayerWindow());
        if (current.serverTick() <= state.lastTick) return;
        if (state.lastTick != Long.MIN_VALUE && current.serverTick() != state.lastTick + 1L) {
            state.reset(current.serverTick() - 1L, previous.y());
        }
        if (state.ticks == 0) state.startY = previous.y();
        state.lastTick = current.serverTick();
        state.ticks++;
        state.verticalRise = current.y() - state.startY;
        state.horizontalTravel += horizontal;

        if (!MovementDetectorRules.isSustainedWallClimb(state.ticks, state.verticalRise,
                state.horizontalTravel)) {
            if (state.ticks >= MAX_WINDOW_TICKS || state.horizontalTravel > 3.0
                    || state.verticalRise > 2.0) state.reset(current.serverTick(), current.y());
            return;
        }

        long now = System.currentTimeMillis();
        if (now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(id, 0.58, 0.30,
                    String.format(java.util.Locale.ROOT,
                            "Repeated upward movement beside a solid two-block wall: %.2f vertical blocks over %d consecutive observed ticks. The extended window is intended to filter ordinary jumps, but custom movement plugins and collision timing can still affect this; review only.",
                            state.verticalRise, state.ticks));
            state.lastSignalMillis = now;
        }
        state.reset(current.serverTick(), current.y());
    }

    private void resetOnNonCandidate(UUID id, long tick) {
        PlayerWindow state = windows.get(id);
        if (state != null && tick > state.lastTick) state.reset(tick, Double.NaN);
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!previous.worldId().equals(current.worldId())
                || !player.getWorld().getUID().equals(current.worldId())) return false;
        if (!"SURVIVAL".equals(current.gameModeName()) && !"ADVENTURE".equals(current.gameModeName())) return false;
        if (current.recentTeleport() || current.recentImpulse() || previous.recentImpulse()
                || current.inWater() || current.inLava() || current.inPowderedSnow()
                || current.gliding() || current.swimming() || current.climbing() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding()) return false;
        if (player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                || player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)) return false;
        return MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName());
    }

    /** Checks at most eight blocks in already-loaded chunks; never calls getChunkAt/load. */
    private static boolean hasVerticalWall(World world, MovementStateSnapshot sample) {
        int x = floor(sample.x());
        int z = floor(sample.z());
        int lowY = floor(sample.y() + 0.35);
        int highY = floor(sample.y() + 1.15);
        if (highY <= lowY) highY = lowY + 1;
        for (int[] direction : DIRECTION_OFFSETS) {
            int wallX = x + direction[0];
            int wallZ = z + direction[1];
            if (!world.isChunkLoaded(wallX >> 4, wallZ >> 4)) continue;
            Material low = world.getBlockAt(wallX, lowY, wallZ).getType();
            Material high = world.getBlockAt(wallX, highY, wallZ).getType();
            if (isWallMaterial(low) && isWallMaterial(high)) return true;
        }
        return false;
    }

    private static boolean isWallMaterial(Material material) {
        if (material == null || !material.isSolid()) return false;
        String name = material.name();
        return !(name.contains("LADDER") || name.contains("VINE") || name.contains("SCAFFOLDING"));
    }

    private static int floor(double value) { return (int) Math.floor(value); }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class PlayerWindow {
        private long lastTick = Long.MIN_VALUE;
        private int ticks;
        private double startY;
        private double verticalRise;
        private double horizontalTravel;
        private long lastSignalMillis;

        private void reset(long tick, double y) {
            lastTick = tick;
            ticks = 0;
            startY = y;
            verticalRise = 0.0;
            horizontalTravel = 0.0;
        }
    }
}
