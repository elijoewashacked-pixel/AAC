package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.ImpulseRecord;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Conservative, review-only response check for a specific server-observed impulse source.
 *
 * <p>This is not a knockback physics simulator. It only records a candidate event, waits
 * four server ticks, and emits weak evidence when a sufficiently large horizontal impulse
 * has almost no observed response in a clear, ordinary movement context. Plugins, input
 * counter-steering, collision changes, and timing can all create legitimate exceptions.</p>
 */
public final class ImpulseResponseCheck extends AbstractDetectionCheck {
    public static final long REVIEW_DELAY_TICKS = 4L;
    private static final double MIN_KNOCKBACK = 0.42;
    private static final double MIN_VELOCITY = 0.50;
    private static final double MAX_DISPLACEMENT = 0.12;

    private final ImpulseRecord.ImpulseSource source;
    private final Map<UUID, PendingImpulse> pending = new HashMap<>();

    public ImpulseResponseCheck(String id, String name, ImpulseRecord.ImpulseSource source,
                                Consumer<CheckSignal> sink) {
        super(id, name, CheckCategory.COMBAT, sink);
        this.source = java.util.Objects.requireNonNull(source, "source");
    }

    @Override public boolean handlesImpulse() { return true; }
    @Override public boolean handlesMovement() { return true; }

    /** Cancels pending evidence as soon as movement or a teleport explains the sample. */
    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || current == null) return;
        PendingImpulse state = pending.get(player.getUniqueId());
        if (state == null) return;
        if (!state.worldId().equals(current.worldId()) || current.recentTeleport()) {
            pending.remove(player.getUniqueId());
            return;
        }
        double displacement = Math.hypot(current.x() - state.x(), current.z() - state.z());
        if (!Double.isFinite(displacement) || displacement > MAX_DISPLACEMENT) {
            pending.remove(player.getUniqueId());
        }
    }

    @Override
    public void onImpulse(Player player, ImpulseRecord impulse) {
        if (player == null || impulse == null) return;
        if (impulse.source() != source) {
            // A second external-motion event makes the original response ambiguous.
            pending.remove(player.getUniqueId());
            return;
        }
        if (!eligible(player)) return;
        double horizontal = Math.hypot(impulse.vectorX(), impulse.vectorZ());
        double minimum = source == ImpulseRecord.ImpulseSource.KNOCKBACK ? MIN_KNOCKBACK : MIN_VELOCITY;
        if (!Double.isFinite(horizontal) || horizontal < minimum) return;

        Location origin = player.getLocation();
        if (origin.getWorld() == null) return;
        pending.put(player.getUniqueId(), new PendingImpulse(impulse, origin.getWorld().getUID(),
                origin.getX(), origin.getY(), origin.getZ(), horizontal));
    }

    @Override
    public void onImpulseWindowComplete(Player player, ImpulseRecord impulse) {
        if (player == null || impulse == null) return;
        PendingImpulse state = pending.get(player.getUniqueId());
        if (state == null || !state.impulse().equals(impulse)) return;
        pending.remove(player.getUniqueId());

        if (!isEnabled() || !player.isOnline() || !eligible(player)
                || !player.getWorld().getUID().equals(state.worldId())) return;

        long elapsed = (long) Bukkit.getCurrentTick() - state.impulse().appliedTick();
        if (elapsed < 3L || elapsed > 6L) return;

        Location current = player.getLocation();
        double displacement = Math.hypot(current.getX() - state.x(), current.getZ() - state.z());
        if (!ImpulseResponseRules.shouldReport(state.horizontalImpulse(), displacement,
                elapsed, hasClearImpulseLane(player.getWorld(), state))) return;

        signal(player.getUniqueId(), 0.52, 0.25,
                String.format(java.util.Locale.ROOT,
                        "A %.3f horizontal %s impulse had only %.3f blocks of net horizontal displacement after %d ticks in a clear-lane sample. This is weak review evidence, not proof; counter-input and plugin physics can affect response.",
                        state.horizontalImpulse(),
                        source == ImpulseRecord.ImpulseSource.KNOCKBACK ? "knockback" : "velocity",
                        displacement, elapsed));
    }

    private static boolean eligible(Player player) {
        if (player.getGameMode() != org.bukkit.GameMode.SURVIVAL
                && player.getGameMode() != org.bukkit.GameMode.ADVENTURE) return false;
        if (player.isInsideVehicle() || player.isGliding() || player.isSwimming()
                || player.isClimbing() || player.isInWater() || player.isInLava()
                || player.isInPowderedSnow() || player.isFlying() || player.getAllowFlight()
                || player.isRiptiding() || player.isDead()) return false;
        if (player.hasPotionEffect(org.bukkit.potion.PotionEffectType.LEVITATION)
                || player.hasPotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS)) return false;

        String below = player.getLocation().getBlock().getRelative(0, -1, 0).getType().name();
        return !(below.contains("COBWEB") || below.contains("HONEY") || below.contains("SOUL_SAND")
                || below.contains("SOUL_SOIL") || below.contains("POWDER_SNOW")
                || below.contains("BERRY_BUSH") || below.contains("SLIME") || below.contains("ICE"));
    }

    /** Avoids treating an impulse aimed directly into a nearby wall as a missed response. */
    private static boolean hasClearImpulseLane(World world, PendingImpulse state) {
        double length = state.horizontalImpulse();
        if (length <= 0.0) return false;
        double dx = state.impulse().vectorX() / length;
        double dz = state.impulse().vectorZ() / length;
        for (double distance : new double[]{0.35, 0.70, 1.05}) {
            int x = (int) Math.floor(state.x() + dx * distance);
            int z = (int) Math.floor(state.z() + dz * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) return false;
            int feetY = (int) Math.floor(state.y() + 0.15);
            int bodyY = (int) Math.floor(state.y() + 1.0);
            Block feet = world.getBlockAt(x, feetY, z);
            Block body = world.getBlockAt(x, bodyY, z);
            if (!feet.isPassable() || !body.isPassable()) return false;
        }
        return true;
    }

    @Override public void onQuit(UUID playerId) { pending.remove(playerId); }
    @Override public void onTeleport(UUID playerId) { pending.remove(playerId); }
    @Override public void clear() { pending.clear(); }

    private record PendingImpulse(ImpulseRecord impulse, UUID worldId,
                                  double x, double y, double z, double horizontalImpulse) { }
}
