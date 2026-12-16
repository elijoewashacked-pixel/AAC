package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.packet.PacketSample;
import com.apexac.violation.CheckSignal;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reviews repeated packet-level attacks against nearby entities beyond the attacker's
 * server-configured interaction range. It deliberately does not cancel the interaction.
 */
public final class InvalidInteractCheck extends AbstractDetectionCheck {
    private static final double RANGE_TOLERANCE = 0.70;
    private static final long WINDOW_MILLIS = 8_000L;
    private static final long ALERT_COOLDOWN_MILLIS = 10_000L;
    private final Map<UUID, Window> windows = new HashMap<>();

    public InvalidInteractCheck(Consumer<CheckSignal> sink) {
        super("invalidinteract", "Out-of-Range Entity Interaction", CheckCategory.COMBAT, sink);
    }

    @Override public boolean handlesPacket() { return true; }

    @Override
    public void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null || !sample.attack()) return;
        if (player.isInsideVehicle() || (player.getGameMode() != org.bukkit.GameMode.SURVIVAL
                && player.getGameMode() != org.bukkit.GameMode.ADVENTURE)) return;

        Entity target = null;
        for (Entity nearby : player.getNearbyEntities(8.0, 8.0, 8.0)) {
            if (nearby.getEntityId() == sample.targetEntityId()) {
                target = nearby;
                break;
            }
        }
        if (!(target instanceof Player) || target.getWorld() != player.getWorld()
                || target.isInsideVehicle()) return;

        double range = 3.0;
        AttributeInstance attribute = player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        if (attribute != null && Double.isFinite(attribute.getValue()) && attribute.getValue() > 0.0) {
            range = attribute.getValue();
        }
        double actual = distanceToBox(player, target);
        if (!Double.isFinite(actual) || actual <= range + RANGE_TOLERANCE) return;

        long now = System.currentTimeMillis();
        Window state = windows.computeIfAbsent(player.getUniqueId(), ignored -> new Window());
        if (now < state.firstMillis || now - state.firstMillis > WINDOW_MILLIS) {
            state.firstMillis = now;
            state.count = 0;
            state.totalExcess = 0.0;
        }
        state.count++;
        state.totalExcess += actual - range - RANGE_TOLERANCE;
        if (state.count < 2 || now - state.lastAlertMillis < ALERT_COOLDOWN_MILLIS) return;

        signal(player.getUniqueId(), 0.55, 0.30,
                String.format(java.util.Locale.ROOT,
                        "Repeated attack packets targeted a nearby player beyond entity interaction range: samples=%d distance=%.2f allowed=%.2f averageExcess=%.2f. Rejected stale targets and timing differences can occur during lag; review only.",
                        state.count, actual, range + RANGE_TOLERANCE, state.totalExcess / state.count));
        state.lastAlertMillis = now;
        state.firstMillis = now;
        state.count = 0;
        state.totalExcess = 0.0;
    }

    private static double distanceToBox(Player player, Entity target) {
        var eye = player.getEyeLocation().toVector();
        var box = target.getBoundingBox();
        double x = Math.max(box.getMinX(), Math.min(eye.getX(), box.getMaxX()));
        double y = Math.max(box.getMinY(), Math.min(eye.getY(), box.getMaxY()));
        double z = Math.max(box.getMinZ(), Math.min(eye.getZ(), box.getMaxZ()));
        return eye.distance(new org.bukkit.util.Vector(x, y, z));
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class Window {
        private long firstMillis;
        private long lastAlertMillis;
        private int count;
        private double totalExcess;
    }
}
