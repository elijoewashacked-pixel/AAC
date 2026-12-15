package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only flight anomaly heuristic. It requires sustained airborne observations and
 * either excessive upward displacement or near-stationary altitude while horizontally moving.
 * It excludes known movement modes, effects, external impulses, and recent teleports.
 */
public final class FlyCheck extends AbstractDetectionCheck {
    private static final long ALERT_COOLDOWN_MILLIS = 10_000L;
    private final Map<UUID, AirWindow> windows = new HashMap<>();

    public FlyCheck(Consumer<CheckSignal> sink) {
        super("fly", "Sustained Airborne Motion", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || current == null) return;
        UUID id = player.getUniqueId();
        if (!eligible(player, current) || previous == null || !previous.worldId().equals(current.worldId())
                || current.serverTick() < previous.serverTick()) {
            windows.remove(id);
            return;
        }
        double dx = current.x() - previous.x();
        double dz = current.z() - previous.z();
        double horizontal = Math.hypot(dx, dz);
        if (!Double.isFinite(horizontal) || horizontal > 8.0) { windows.remove(id); return; }

        AirWindow state = windows.get(id);
        if (state == null || current.serverTick() - state.lastTick > 3L) {
            state = new AirWindow(current.serverTick(), current.y());
            windows.put(id, state);
        }
        if (current.serverTick() > state.lastTick) state.airTicks += (int) Math.min(3L, current.serverTick() - state.lastTick);
        state.lastTick = current.serverTick();
        state.minY = Math.min(state.minY, current.y());
        state.maxY = Math.max(state.maxY, current.y());
        state.horizontalTravel += horizontal;

        double rise = current.y() - state.startY;
        boolean sustainedRise = AirborneEvidence.sustainedRise(state.airTicks, rise);
        boolean sustainedHover = AirborneEvidence.sustainedHover(state.airTicks,
                state.maxY - state.minY, state.horizontalTravel, current.velocityY());

        long now = System.currentTimeMillis();
        if ((sustainedRise || sustainedHover) && now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
            String reason = sustainedRise
                    ? String.format(java.util.Locale.ROOT, "Airborne position rose %.2f blocks over %d observed ticks without a recent impulse.", rise, state.airTicks)
                    : String.format(java.util.Locale.ROOT, "Airborne altitude stayed within %.2f blocks over %d observed ticks while moving horizontally.", state.maxY - state.minY, state.airTicks);
            signal(id, 0.58, 0.4, reason + " This heuristic excludes common flight, effect, fluid, climb, mount, teleport and knockback contexts; review only, not proof.");
            state.lastSignalMillis = now;
            state.restart(current.serverTick(), current.y());
        }
    }

    private static boolean eligible(Player player, MovementStateSnapshot s) {
        if (!"SURVIVAL".equals(s.gameModeName()) && !"ADVENTURE".equals(s.gameModeName())) return false;
        // clientReportedOnGround is intentionally NOT trusted as ground truth; the check
        // instead excludes known support-block, environment, impulse and movement contexts.
        if (s.recentTeleport() || s.recentImpulse() || s.inWater() || s.inLava()
                || s.inPowderedSnow() || s.gliding() || s.swimming() || s.climbing() || s.riding()
                || s.flying() || s.allowFlight() || s.riptiding()) return false;
        if (player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.JUMP_BOOST)) return false;
        String below = s.blockBelowMaterialName().toUpperCase(java.util.Locale.ROOT);
        // Ignore observations close to common support/special blocks. This is intentionally
        // conservative: it may miss some flight cases rather than flag legitimate edge cases.
        return below.equals("AIR") || below.equals("CAVE_AIR") || below.equals("VOID_AIR");
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class AirWindow {
        private long lastTick;
        private double startY;
        private double minY;
        private double maxY;
        private double horizontalTravel;
        private int airTicks = 1;
        private long lastSignalMillis;
        private AirWindow(long tick, double y) { restart(tick, y); }
        private void restart(long tick, double y) {
            lastTick = tick;
            startY = y;
            minY = y;
            maxY = y;
            horizontalTravel = 0.0;
            airTicks = 1;
        }
    }
}
