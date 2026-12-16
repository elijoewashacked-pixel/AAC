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
 * Review-only signal for repeated near-level horizontal travel directly on top of a water block
 * while the player is not in a swimming, riding, flying or gliding state. Counts distinct
 * observed movement ticks only, resets on gaps/invalid context, and keeps its alert cooldown.
 */
public final class WaterWalkCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_TICKS = 12;
    private static final long ALERT_COOLDOWN_MILLIS = 15_000L;
    private final Map<UUID, SurfaceWindow> windows = new HashMap<>();

    public WaterWalkCheck(Consumer<CheckSignal> sink) {
        super("waterwalk", "Water Surface Travel", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (current.serverTick() <= previous.serverTick()) return;
        SurfaceWindow state = windows.get(id);

        if (!eligible(player, previous, current)) {
            if (state != null) state.reset();
            return;
        }
        double horizontal = Math.hypot(current.x() - previous.x(), current.z() - previous.z());
        double vertical = current.y() - previous.y();
        // Cheap scalar gates run before any block access.
        if (!Double.isFinite(horizontal) || horizontal < 0.05 || horizontal > 1.0
                || !Double.isFinite(vertical) || Math.abs(vertical) > 0.02) {
            if (state != null) state.reset();
            return;
        }
        if (!isOnWaterSurface(player.getWorld(), current)) {
            if (state != null) state.reset();
            return;
        }

        if (state == null) {
            state = new SurfaceWindow();
            windows.put(id, state);
        }
        long tick = current.serverTick();
        if (tick <= state.lastTick) return; // distinct observed ticks only
        if (state.lastTick != Long.MIN_VALUE && tick - state.lastTick > 2L) state.reset();
        state.lastTick = tick;
        state.ticks++;

        if (state.ticks >= REQUIRED_TICKS) {
            long now = System.currentTimeMillis();
            if (now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
                signal(id, 0.70, 0.35,
                        "Level horizontal movement directly above a water block for " + state.ticks
                                + " distinct observed ticks while not swimming, riding or flying. Water mechanics, plugins and timing can affect this; review only.");
                state.lastSignalMillis = now;
            }
            state.reset();
        }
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
        return !(player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.JUMP_BOOST));
    }

    /** Loaded-chunk, two-block lookup; never loads chunks. */
    private static boolean isOnWaterSurface(World world, MovementStateSnapshot sample) {
        int x = (int) Math.floor(sample.x());
        int z = (int) Math.floor(sample.z());
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return false;
        int feetY = (int) Math.floor(sample.y());
        int belowY = (int) Math.floor(sample.y() - 0.05);
        Material below = world.getBlockAt(x, belowY, z).getType();
        if (below != Material.WATER) return false;
        Material feet = world.getBlockAt(x, feetY, z).getType();
        return feet != Material.WATER && feet != Material.LILY_PAD && feet != Material.BUBBLE_COLUMN
                && feet != Material.SEAGRASS && feet != Material.TALL_SEAGRASS && feet != Material.KELP;
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class SurfaceWindow {
        private long lastTick = Long.MIN_VALUE;
        private int ticks;
        private long lastSignalMillis;

        private void reset() {
            lastTick = Long.MIN_VALUE;
            ticks = 0;
        }
    }
}
