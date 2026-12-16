package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.packet.PacketSample;
import com.apexac.violation.CheckSignal;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only detector for repeated large, single-packet position discontinuities.
 * It intentionally requires repeated samples because network stalls can produce one-off jumps.
 */
public final class BlinkCheck extends AbstractDetectionCheck {
    private static final double MIN_PACKET_DISPLACEMENT = 2.75;
    private static final long MAX_PACKET_GAP_NANOS = 350_000_000L;
    private static final long MIN_PACKET_GAP_NANOS = 20_000_000L;
    private static final long WINDOW_NANOS = 8_000_000_000L;
    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;
    private final Map<UUID, PlayerWindow> windows = new HashMap<>();

    public BlinkCheck(Consumer<CheckSignal> sink) {
        super("blink", "Position Discontinuity", CheckCategory.PACKET, sink);
    }

    @Override public boolean handlesPacket() { return true; }

    @Override
    public void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null || !sample.movementPacket() || !sample.positionChanged()) return;
        if (!eligible(player)) {
            windows.remove(player.getUniqueId());
            return;
        }

        PlayerWindow state = windows.computeIfAbsent(player.getUniqueId(), ignored -> new PlayerWindow());
        if (state.hasPrevious) {
            long gap = sample.timestampNanos() - state.previousNanos;
            double dx = sample.x() - state.previousX;
            double dy = sample.y() - state.previousY;
            double dz = sample.z() - state.previousZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (BlinkRules.isOutlier(distance, gap)) {
                if (state.firstOutlierNanos == 0L || sample.timestampNanos() - state.firstOutlierNanos > WINDOW_NANOS
                        || sample.timestampNanos() < state.firstOutlierNanos) {
                    state.firstOutlierNanos = sample.timestampNanos();
                    state.outliers = 0;
                }
                state.outliers++;
                state.totalDistance += distance;
                if (state.outliers >= 2) {
                    long now = System.currentTimeMillis();
                    if (now >= state.lastAlertMillis && now - state.lastAlertMillis >= ALERT_COOLDOWN_MILLIS) {
                        signal(player.getUniqueId(), 0.42, 0.22,
                                String.format(java.util.Locale.ROOT,
                                        "Repeated large movement-packet discontinuities: count=%d totalDistance=%.2f blocks. Buffered packets, lag spikes and server/client corrections can resemble this; review only.",
                                        state.outliers, state.totalDistance));
                        state.lastAlertMillis = now;
                    }
                    state.firstOutlierNanos = 0L;
                    state.outliers = 0;
                    state.totalDistance = 0.0;
                }
            }
        }

        state.previousNanos = sample.timestampNanos();
        state.previousX = sample.x();
        state.previousY = sample.y();
        state.previousZ = sample.z();
        state.hasPrevious = true;
    }

    private static boolean eligible(Player player) {
        return (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                && !player.isInsideVehicle() && !player.isGliding() && !player.isSwimming()
                && !player.isClimbing() && !player.isFlying() && !player.getAllowFlight()
                && !player.isRiptiding() && !player.isInWater() && !player.isInLava()
                && player.getVelocity().lengthSquared() < 1.0;
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void onTeleport(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class PlayerWindow {
        private boolean hasPrevious;
        private long previousNanos;
        private double previousX, previousY, previousZ;
        private long firstOutlierNanos;
        private int outliers;
        private double totalDistance;
        private long lastAlertMillis;
    }
}
