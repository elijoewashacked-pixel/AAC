package com.apexac.mitigation;

import com.apexac.ApexAcPlugin;
import com.apexac.movement.PlayerMovementTracker;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Optional, deliberately narrow combat mitigation.
 *
 * <p>It does not try to cancel borderline reach or hitbox detections. Those observations
 * need historical target boxes and packet-ordered rotations that APEX does not currently
 * reconstruct. It only cancels an otherwise accepted direct player-vs-player hit when
 * the current server-observed eye-to-target-box distance is well outside the attacker's
 * interaction range, and only when network, server and movement context are healthy.</p>
 */
public final class CombatMitigationListener implements Listener {
    private static final double DEFAULT_EXTRA_RANGE = 1.25;
    private static final int DEFAULT_MAX_PING = 250;
    private static final double DEFAULT_MIN_TPS = 18.0;
    private static final long LOG_COOLDOWN_MILLIS = 5_000L;

    private final ApexAcPlugin plugin;
    private final Map<UUID, Long> lastCancellationNotice = new HashMap<>();

    public CombatMitigationListener(ApexAcPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDirectPlayerHit(EntityDamageByEntityEvent event) {
        if (!plugin.isCombatReachMitigationEnabled()) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player target)) return;
        if (attacker == target || attacker.getWorld() != target.getWorld()
                || !attacker.getWorld().getPVP()) return;
        if (!isEligible(attacker) || !isEligible(target)) return;
        if (attacker.hasPermission("apexac.exempt")) return;
        if (isSpear(attacker)) return;

        var cfg = plugin.configs().get("mitigation.yml");
        double extraRange = cfg == null ? DEFAULT_EXTRA_RANGE
                : clamp(cfg.getDouble("combat.extra-range-margin", DEFAULT_EXTRA_RANGE), 0.75, 2.50);
        int maxPing = cfg == null ? DEFAULT_MAX_PING
                : Math.max(100, Math.min(600, cfg.getInt("combat.max-ping-ms", DEFAULT_MAX_PING)));
        double minTps = cfg == null ? DEFAULT_MIN_TPS
                : clamp(cfg.getDouble("combat.minimum-tps", DEFAULT_MIN_TPS), 10.0, 20.0);

        // Player#getPing is only a coarse safeguard, never evidence that latency is being spoofed.
        if (attacker.getPing() < 0 || target.getPing() < 0
                || attacker.getPing() > maxPing || target.getPing() > maxPing) return;
        double[] tps = plugin.getServer().getTPS();
        if (tps == null || tps.length == 0 || !Double.isFinite(tps[0]) || tps[0] < minTps) return;

        long tick = Bukkit.getCurrentTick();
        if (!safeMovementContext(attacker, tick) || !safeMovementContext(target, tick)) return;

        AttributeInstance rangeAttribute = attacker.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double interactionRange = rangeAttribute == null ? 3.0 : rangeAttribute.getValue();
        if (!Double.isFinite(interactionRange) || interactionRange <= 0.0) return;

        double measured = distanceToTargetBox(attacker, target);
        double maximumAllowed = interactionRange + extraRange;
        if (!CombatMitigationRules.shouldCancelReach(
                true, true, true, false, true, true, true, measured, maximumAllowed)) return;

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        long previous = lastCancellationNotice.getOrDefault(attacker.getUniqueId(), 0L);
        if (now >= previous && now - previous >= LOG_COOLDOWN_MILLIS) {
            lastCancellationNotice.put(attacker.getUniqueId(), now);
            plugin.getLogger().warning(String.format(Locale.ROOT,
                    "[APEX AC] Cancelled an extreme out-of-range direct PvP hit: attacker=%s target=%s distance=%.3f maximum=%.3f. This is hard-limit mitigation, not a reach verdict.",
                    attacker.getName(), target.getName(), measured, maximumAllowed));
        }
    }

    private static boolean isEligible(Player player) {
        GameMode mode = player.getGameMode();
        return (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE)
                && !player.isDead()
                && !player.isInsideVehicle()
                && !player.isGliding()
                && !player.isSwimming()
                && !player.isClimbing()
                && !player.isRiptiding()
                && !player.isFlying()
                && !player.getAllowFlight()
                && !player.isInWater()
                && !player.isInLava()
                && !player.isInPowderedSnow();
    }

    private boolean safeMovementContext(Player player, long tick) {
        PlayerMovementTracker tracker = plugin.movementTracking().get(player.getUniqueId());
        if (tracker == null || tracker.getHistorySize() < 2) return false;
        return !tracker.wasRecentlyTeleported(tick, 8)
                && !tracker.hasActiveImpulse(tick, 6);
    }

    private static boolean isSpear(Player player) {
        String main = player.getInventory().getItemInMainHand().getType().name();
        String off = player.getInventory().getItemInOffHand().getType().name();
        return main.contains("SPEAR") || off.contains("SPEAR");
    }

    private static double distanceToTargetBox(Player attacker, Player target) {
        Vector eye = attacker.getEyeLocation().toVector();
        BoundingBox box = target.getBoundingBox();
        double x = clamp(eye.getX(), box.getMinX(), box.getMaxX());
        double y = clamp(eye.getY(), box.getMinY(), box.getMaxY());
        double z = clamp(eye.getZ(), box.getMinZ(), box.getMaxZ());
        return eye.distance(new Vector(x, y, z));
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        lastCancellationNotice.remove(event.getPlayer().getUniqueId());
    }
}
