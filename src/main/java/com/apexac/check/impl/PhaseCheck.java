package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Shulker;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.util.BoundingBox;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only collision-overlap detector. Reports repeated consecutive moving destinations whose
 * (slightly shrunk) player hitbox overlaps solid block collision. It only inspects already-loaded
 * chunks, and skips teleport/impulse/vehicle/flight contexts and nearby entities that can push
 * or move collision (vehicles, shulkers, falling blocks). Not a full block-physics proof.
 */
public final class PhaseCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_TICKS = 3;
    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;
    private final Map<UUID, OverlapWindow> windows = new HashMap<>();

    public PhaseCheck(Consumer<CheckSignal> sink) {
        super("phase", "Collision Overlap", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (current.serverTick() <= previous.serverTick()) return;
        OverlapWindow state = windows.get(id);

        if (!eligible(player, previous, current)) {
            if (state != null) state.reset();
            return;
        }
        double travel = Math.sqrt(square(current.x() - previous.x())
                + square(current.y() - previous.y()) + square(current.z() - previous.z()));
        // A player merely standing inside a placed block is not moving through it.
        if (!Double.isFinite(travel) || travel < 0.03 || travel > 4.0) {
            if (state != null) state.reset();
            return;
        }
        World world = player.getWorld();
        BoundingBox box = hitbox(current);
        if (!overlapsSolidCollision(world, box) || nearbyMovingCollision(world, box)) {
            if (state != null) state.reset();
            return;
        }

        if (state == null) {
            state = new OverlapWindow();
            windows.put(id, state);
        }
        long tick = current.serverTick();
        if (tick <= state.lastTick) return;
        if (state.lastTick != Long.MIN_VALUE && tick - state.lastTick > 2L) state.reset();
        state.lastTick = tick;
        state.ticks++;

        if (state.ticks >= REQUIRED_TICKS) {
            long now = System.currentTimeMillis();
            if (now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
                signal(id, 0.56, 0.35,
                        "The player's destination overlapped solid block collision for " + state.ticks
                                + " consecutive moving ticks. Setbacks, unusual block collisions and client/server timing can affect this; review only.");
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
        return !(current.recentTeleport() || current.recentImpulse() || previous.recentImpulse()
                || current.gliding() || current.swimming() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding());
    }

    /** Player hitbox at the sample, shrunk so ordinary edge contact and thin blocks do not count. */
    private static BoundingBox hitbox(MovementStateSnapshot s) {
        double half = 0.3 - 0.1;
        double height = s.sneaking() ? 1.5 : 1.8;
        return new BoundingBox(s.x() - half, s.y() + 0.15, s.z() - half,
                s.x() + half, s.y() + height - 0.1, s.z() + half);
    }

    private static boolean overlapsSolidCollision(World world, BoundingBox box) {
        int minX = (int) Math.floor(box.getMinX());
        int maxX = (int) Math.floor(box.getMaxX());
        int minY = (int) Math.floor(box.getMinY());
        int maxY = (int) Math.floor(box.getMaxY());
        int minZ = (int) Math.floor(box.getMinZ());
        int maxZ = (int) Math.floor(box.getMaxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) return false; // never load chunks
                for (int y = minY; y <= maxY; y++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.isPassable() || isAmbiguousBlock(block.getType().name())) continue;
                    if (block.getCollisionShape().overlaps(box.clone().shift(-x, -y, -z))) return true;
                }
            }
        }
        return false;
    }

    /** Blocks whose collision legitimately changes or is shared with entities. */
    private static boolean isAmbiguousBlock(String name) {
        return name.contains("PISTON") || name.contains("SHULKER_BOX") || name.contains("SCAFFOLDING")
                || name.contains("POWDER_SNOW") || name.contains("BAMBOO") || name.contains("DOOR")
                || name.contains("GATE") || name.contains("CHEST") || name.contains("DRIPSTONE");
    }

    private static boolean nearbyMovingCollision(World world, BoundingBox box) {
        return !world.getNearbyEntities(box.clone().expand(1.0),
                entity -> entity instanceof Vehicle || entity instanceof Shulker
                        || entity instanceof FallingBlock).isEmpty();
    }

    private static double square(double v) { return v * v; }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class OverlapWindow {
        private long lastTick = Long.MIN_VALUE;
        private int ticks;
        private long lastSignalMillis;

        private void reset() {
            lastTick = Long.MIN_VALUE;
            ticks = 0;
        }
    }
}
