package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only path-crossing check. It looks for repeated accepted movement segments whose
 * player-centre ray crosses a full occluding block and ends clearly beyond the hit face.
 * It samples only already-loaded chunks and never moves or punishes the player.
 *
 * This is a narrow complementary signal to PhaseCheck, not a general collision simulator.
 */
public final class NoclipCheck extends AbstractDetectionCheck {
    private static final long WINDOW_MILLIS = 6_000L;
    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;
    private final Map<UUID, CandidateWindow> windows = new HashMap<>();

    public NoclipCheck(Consumer<CheckSignal> sink) {
        super("noclip", "Solid-Block Path Crossing", CheckCategory.MOVEMENT, sink);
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

        double dx = current.x() - previous.x();
        double dy = current.y() - previous.y();
        double dz = current.z() - previous.z();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!Double.isFinite(distance) || distance < 0.65 || distance > 2.50) return;

        World world = player.getWorld();
        double eyeOffset = current.sneaking() ? 0.75 : 0.90;
        Location from = new Location(world, previous.x(), previous.y() + eyeOffset, previous.z());
        Location to = new Location(world, current.x(), current.y() + eyeOffset, current.z());
        Vector segment = to.toVector().subtract(from.toVector());
        Vector direction = segment.clone().normalize();

        // Do not ray trace into unloaded chunks: this check must not trigger chunk loads.
        if (!pathChunksLoaded(world, from, direction, distance)) return;
        if (world.getBlockAt(from.getBlockX(), from.getBlockY(), from.getBlockZ()).getType().isOccluding()
                || world.getBlockAt(to.getBlockX(), to.getBlockY(), to.getBlockZ()).getType().isOccluding()) {
            return;
        }

        RayTraceResult hit = world.rayTraceBlocks(from, direction, distance, FluidCollisionMode.NEVER, true);
        if (hit == null || hit.getHitBlock() == null || !hit.getHitBlock().getType().isOccluding()) return;

        double beyond = hit.getHitPosition().distance(to.toVector());
        if (!NoclipRules.isCandidate(distance, beyond)) return;

        long now = System.currentTimeMillis();
        CandidateWindow state = windows.computeIfAbsent(id, ignored -> new CandidateWindow());
        if (state.firstMillis == 0L || now < state.firstMillis || now - state.firstMillis > WINDOW_MILLIS) {
            state.firstMillis = now;
            state.count = 0;
        }
        state.count++;
        if (state.count < 2) return;

        if (now >= state.lastSignalMillis && now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(id, 0.57, 0.30,
                    String.format(java.util.Locale.ROOT,
                            "Two accepted movement segments crossed a full occluding block and ended at least 0.45 blocks beyond its ray-hit face (segment=%.2f, beyond=%.2f). Custom teleports, unusual collision plugins or server corrections can still explain this; review only.",
                            distance, beyond));
            state.lastSignalMillis = now;
        }
        state.firstMillis = now;
        state.count = 0;
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!previous.worldId().equals(current.worldId())
                || !player.getWorld().getUID().equals(current.worldId())) return false;
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) return false;
        if (current.recentTeleport() || previous.recentTeleport()
                || current.recentImpulse() || previous.recentImpulse()
                || current.gliding() || current.swimming() || current.climbing() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding()
                || player.getVelocity().lengthSquared() > 1.0) return false;
        return true;
    }

    private static boolean pathChunksLoaded(World world, Location from, Vector direction, double distance) {
        int steps = Math.max(2, (int) Math.ceil(distance * 2.0));
        for (int i = 0; i <= steps; i++) {
            double fraction = (double) i / steps;
            double x = from.getX() + direction.getX() * distance * fraction;
            double z = from.getZ() + direction.getZ() * distance * fraction;
            if (!world.isChunkLoaded(((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4)) return false;
        }
        return true;
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void onTeleport(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class CandidateWindow {
        private long firstMillis;
        private int count;
        private long lastSignalMillis;
    }
}
