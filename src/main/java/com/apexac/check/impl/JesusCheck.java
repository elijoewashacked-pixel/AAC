package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reviews repeated horizontal travel on a water surface while the player's feet bob vertically.
 * This complements WaterWalkCheck, which deliberately covers near-level surface travel only.
 * It performs no cancellation, correction or punishment.
 */
public final class JesusCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_TICKS = 10;
    private static final long ALERT_COOLDOWN_MILLIS = 15_000L;
    private final Map<UUID, SurfaceWindow> windows = new HashMap<>();

    public JesusCheck(Consumer<CheckSignal> sink) {
        super("jesus", "Water Surface Bobbing", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        long tick = current.serverTick();
        if (tick <= previous.serverTick()) return;

        SurfaceWindow state = windows.get(id);
        if (!WaterWalkCheck.eligible(player, previous, current)) {
            if (state != null) state.reset();
            return;
        }

        double horizontal = Math.hypot(current.x() - previous.x(), current.z() - previous.z());
        double vertical = current.y() - previous.y();
        if (!JesusRules.isBobbingSurfaceSample(horizontal, vertical)
                || !WaterWalkCheck.isOnWaterSurface(player.getWorld(), current)) {
            if (state != null) state.reset();
            return;
        }

        if (state == null) {
            state = new SurfaceWindow();
            windows.put(id, state);
        }
        if (state.lastTick != Long.MIN_VALUE && tick - state.lastTick > 2L) state.reset();
        if (tick <= state.lastTick) return;
        state.lastTick = tick;
        state.ticks++;

        if (state.ticks >= REQUIRED_TICKS) {
            long now = System.currentTimeMillis();
            if (now >= state.lastSignalMillis && now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
                signal(id, 0.55, 0.28,
                        "Repeated horizontal travel over water with vertical bobbing was observed for "
                                + state.ticks + " distinct movement ticks while ordinary swimming/flight states were absent. "
                                + "Waterlogged blocks, custom movement plugins and event timing can still explain this; review only.");
                state.lastSignalMillis = now;
            }
            state.reset();
        }
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void onTeleport(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class SurfaceWindow {
        private long lastTick = Long.MIN_VALUE;
        private int ticks;
        private long lastSignalMillis;
        private void reset() { lastTick = Long.MIN_VALUE; ticks = 0; }
    }
}
