package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.violation.CheckSignal;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.function.Consumer;

/**
 * Conservative reach evidence based on actual server-confirmed melee damage and the target AABB.
 * Spear attacks, projectile damage, vehicles, and non-survival/adventure game modes are excluded.
 * The check is disabled by default and only emits review evidence; it never cancels damage.
 */
public final class ReachCheck extends AbstractDetectionCheck {
    private static final double DEFAULT_TOLERANCE = 0.45;

    public ReachCheck(Consumer<CheckSignal> sink) {
        super("reach", "Reach", CheckCategory.COMBAT, sink);
    }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || target == null || action == null || action.projectile()) return;
        if (attacker.getGameMode() != GameMode.SURVIVAL && attacker.getGameMode() != GameMode.ADVENTURE) return;
        if (attacker.isInsideVehicle() || target.isInsideVehicle()) return;
        if (target.getWorld() != attacker.getWorld()) return;
        if (isSpear(attacker.getInventory().getItemInMainHand().getType().name())
                || isSpear(attacker.getInventory().getItemInOffHand().getType().name())) return;

        AttributeInstance rangeAttribute = attacker.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double baseRange = rangeAttribute == null ? 3.0 : rangeAttribute.getValue();
        int ping = Math.max(0, attacker.getPing());
        double latencyAllowance = Math.min(0.65, (ping / 1000.0) * 1.5);
        double allowed = baseRange + DEFAULT_TOLERANCE + latencyAllowance;
        double actual = distanceToBox(attacker.getEyeLocation().toVector(), target.getBoundingBox());
        if (!Double.isFinite(actual) || actual <= allowed) return;

        double excess = actual - allowed;
        double confidence = Math.min(0.90, 0.62 + Math.min(0.25, excess * 0.12));
        signal(attacker.getUniqueId(), confidence, 1.0,
                String.format(java.util.Locale.ROOT,
                        "Server-confirmed hit exceeded conservative entity range: distance=%.3f allowed=%.3f ping=%dms; spear/projectile/vehicle cases excluded.",
                        actual, allowed, ping));
    }

    private static boolean isSpear(String materialName) {
        return materialName != null && materialName.toUpperCase(java.util.Locale.ROOT).contains("SPEAR");
    }

    private static double distanceToBox(Vector point, BoundingBox box) {
        double x = clamp(point.getX(), box.getMinX(), box.getMaxX());
        double y = clamp(point.getY(), box.getMinY(), box.getMaxY());
        double z = clamp(point.getZ(), box.getMinZ(), box.getMaxZ());
        return point.distance(new Vector(x, y, z));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
