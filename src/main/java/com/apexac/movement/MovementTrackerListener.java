package com.apexac.movement;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.util.Vector;
import com.apexac.check.CheckManager;
import com.apexac.check.impl.ImpulseResponseCheck;
import org.bukkit.plugin.Plugin;

import java.util.Objects;

/** Feeds movement snapshots and external-motion markers; it never cancels or modifies events. */
public final class MovementTrackerListener implements Listener {
    private final Plugin plugin;
    private final MovementTrackingService trackingService;
    private final CheckManager checkManager;

    public MovementTrackerListener(Plugin plugin, MovementTrackingService trackingService, CheckManager checkManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.trackingService = Objects.requireNonNull(trackingService, "trackingService");
        this.checkManager = Objects.requireNonNull(checkManager, "checkManager");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        trackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), player.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        // PlayerTeleportEvent subclasses PlayerMoveEvent; the teleport handler records the transition.
        if (event instanceof PlayerTeleportEvent) return;
        Location to = event.getTo();
        if (to == null) return;
        Player player = event.getPlayer();
        var tracker = trackingService.getOrCreate(player.getUniqueId());
        MovementStateSnapshot previous = tracker.getLatestSnapshot();
        MovementStateSnapshot current = trackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), to);
        checkManager.onMovement(player, previous, current);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || from.getWorld() == null || to.getWorld() == null) return;

        // A PLUGIN/UNKNOWN teleport is not automatically an anti-cheat setback.
        // APEX AC must explicitly mark its own setbacks when it later performs one.
        TeleportRecord record = new TeleportRecord(
                Bukkit.getCurrentTick(),
                System.currentTimeMillis(),
                from.getWorld().getUID(),
                to.getWorld().getUID(),
                from.getX(), from.getY(), from.getZ(),
                to.getX(), to.getY(), to.getZ(),
                event.getCause().name(),
                false
        );
        Player player = event.getPlayer();
        trackingService.recordTeleport(player.getUniqueId(), record);
        checkManager.onTeleport(player.getUniqueId());
        // Teleport callbacks occur before the destination state is fully synchronized.
        // Capture a fresh state on the next server task rather than mixing old-world flags
        // with the destination coordinates from the event.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                trackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), player.getLocation());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerVelocity(PlayerVelocityEvent event) {
        Vector velocity = event.getVelocity();
        Player player = event.getPlayer();
        long tick = Bukkit.getCurrentTick();
        boolean followsKnockback = hasRecentNonVelocityImpulse(player.getUniqueId(), tick);
        ImpulseRecord impulse = trackingService.recordImpulse(
                player.getUniqueId(),
                ImpulseRecord.ImpulseSource.VELOCITY_EVENT,
                tick,
                velocity.getX(), velocity.getY(), velocity.getZ()
        );
        // Paper can expose one physical knockback through both knockback and player-velocity
        // events. Keep the telemetry, but do not count that same motion twice.
        if (!followsKnockback) dispatchImpulseReview(player, impulse);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityKnockback(EntityKnockbackEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Vector knockback = event.getKnockback();
        ImpulseRecord.ImpulseSource source = switch (event.getCause()) {
            case EXPLOSION -> ImpulseRecord.ImpulseSource.EXPLOSION;
            case UNKNOWN -> ImpulseRecord.ImpulseSource.UNKNOWN;
            default -> ImpulseRecord.ImpulseSource.KNOCKBACK;
        };
        ImpulseRecord impulse = trackingService.recordImpulse(
                player.getUniqueId(), source, Bukkit.getCurrentTick(),
                knockback.getX(), knockback.getY(), knockback.getZ()
        );
        dispatchImpulseReview(player, impulse);
    }

    private boolean hasRecentNonVelocityImpulse(java.util.UUID playerId, long tick) {
        PlayerMovementTracker tracker = trackingService.get(playerId);
        if (tracker == null) return false;
        ImpulseRecord[] history = tracker.snapshotImpulses();
        for (int i = history.length - 1; i >= 0; i--) {
            ImpulseRecord previous = history[i];
            if (previous == null) continue;
            long age = tick - previous.appliedTick();
            if (age < 0L) continue;
            if (age > 1L) break;
            if (previous.source() != ImpulseRecord.ImpulseSource.VELOCITY_EVENT) return true;
        }
        return false;
    }

    private void dispatchImpulseReview(Player player, ImpulseRecord impulse) {
        if (impulse == null) return;
        checkManager.onImpulse(player, impulse);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) checkManager.onImpulseWindowComplete(player, impulse);
        }, ImpulseResponseCheck.REVIEW_DELAY_TICKS);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        trackingService.remove(event.getPlayer().getUniqueId());
        checkManager.onQuit(event.getPlayer().getUniqueId());
    }
}
