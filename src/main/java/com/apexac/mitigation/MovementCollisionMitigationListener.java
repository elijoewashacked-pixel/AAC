package com.apexac.mitigation;

import com.apexac.ApexAcPlugin;
import com.apexac.movement.MovementTrackingService;
import com.apexac.movement.PlayerMovementTracker;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.BoundingBox;

import java.util.Objects;

/**
 * Optional collision-only movement correction.
 *
 * <p>This is not a physics setback system. It only reverts an ordinary short move when the
 * translated server hitbox newly intersects an already-loaded block collision shape. It
 * skips teleports, external impulses, special movement, exempt players and unknown chunks.</p>
 */
public final class MovementCollisionMitigationListener implements Listener {
    private final ApexAcPlugin plugin;
    private final MovementTrackingService tracking;

    public MovementCollisionMitigationListener(ApexAcPlugin plugin, MovementTrackingService tracking) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.tracking = Objects.requireNonNull(tracking, "tracking");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!plugin.isCollisionCorrectionEnabled() || event instanceof PlayerTeleportEvent) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || from.getWorld() == null || to.getWorld() == null
                || !from.getWorld().getUID().equals(to.getWorld().getUID())) return;

        Player player = event.getPlayer();
        if (player.hasPermission("apexac.exempt")) return;
        GameMode mode = player.getGameMode();
        boolean eligible = (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE)
                && !player.isFlying()
                && !player.getAllowFlight()
                && !player.isInsideVehicle()
                && !player.isGliding()
                && !player.isSwimming()
                && !player.isClimbing()
                && !player.isRiptiding()
                && !player.isInWater()
                && !player.isInLava()
                && !player.isInPowderedSnow();
        if (!eligible) return;

        long tick = Bukkit.getCurrentTick();
        PlayerMovementTracker tracker = tracking.get(player.getUniqueId());
        // Missing history is uncertainty, not permission to correct. Require enough samples
        // to establish that this is an ordinary tracked movement transition.
        if (tracker == null || tracker.getHistorySize() < 2) return;
        boolean recentTeleport = tracker.wasRecentlyTeleported(tick, 8);
        boolean recentImpulse = tracker.hasActiveImpulse(tick,
                PlayerMovementTracker.DEFAULT_IMPULSE_WINDOW_TICKS);

        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double dz = to.getZ() - from.getZ();
        double distanceSquared = dx * dx + dy * dy + dz * dz;
        if (!Double.isFinite(distanceSquared) || distanceSquared > 2.25) return;

        // PlayerMoveEvent fires before Bukkit applies the destination. Translate the live
        // server hitbox by the event delta instead of trusting client-reported ground flags.
        BoundingBox fromBox = player.getBoundingBox();
        BoundingBox toBox = fromBox.clone().shift(dx, dy, dz);
        CollisionState fromCollision = collisionState(from.getWorld(), fromBox);
        CollisionState toCollision = collisionState(to.getWorld(), toBox);
        if (fromCollision == CollisionState.UNKNOWN || toCollision == CollisionState.UNKNOWN) return;

        boolean shouldCorrect = MovementMitigationRules.shouldCorrect(
                true, eligible, false, recentTeleport, recentImpulse,
                fromCollision == CollisionState.COLLIDES,
                toCollision == CollisionState.COLLIDES,
                distanceSquared);
        if (shouldCorrect) {
            // Preserve the player's intended look direction while rejecting only the
            // colliding position; a wall must not make the player snap their camera.
            Location corrected = from.clone();
            corrected.setYaw(to.getYaw());
            corrected.setPitch(to.getPitch());
            event.setTo(corrected);
        }
    }

    private static CollisionState collisionState(World world, BoundingBox box) {
        int minX = floor(box.getMinX());
        int maxX = floor(Math.nextDown(box.getMaxX()));
        int minY = floor(box.getMinY());
        int maxY = floor(Math.nextDown(box.getMaxY()));
        int minZ = floor(box.getMinZ());
        int maxZ = floor(Math.nextDown(box.getMaxZ()));
        if (minY < world.getMinHeight() || maxY >= world.getMaxHeight()) return CollisionState.UNKNOWN;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) return CollisionState.UNKNOWN;
                for (int y = minY; y <= maxY; y++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.isPassable()) continue;
                    BoundingBox localBox = box.clone().shift(-x, -y, -z);
                    if (block.getCollisionShape().overlaps(localBox)) return CollisionState.COLLIDES;
                }
            }
        }
        return CollisionState.CLEAR;
    }

    private static int floor(double value) { return (int) Math.floor(value); }

    private enum CollisionState { CLEAR, COLLIDES, UNKNOWN }
}
