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
 * Review-only mid-air re-launch observation. A signal requires a descending airborne
 * phase followed by a fresh upward velocity/displacement sample without a tracked impulse.
 * It is deliberately not a standalone punishment signal.
 */
public final class AirJumpCheck extends AbstractDetectionCheck {
    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;
    private final Map<UUID, PlayerState> states = new HashMap<>();

    public AirJumpCheck(Consumer<CheckSignal> sink) {
        super("airjump", "Mid-air Re-launch", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (current.serverTick() <= previous.serverTick()) return;
        if (!eligible(player, previous, current)) {
            states.remove(id);
            return;
        }

        PlayerState state = states.computeIfAbsent(id, ignored -> new PlayerState());
        long tick = current.serverTick();
        if (tick <= state.lastTick) return; // duplicate callbacks in one server tick are not new samples
        boolean sequential = state.lastTick == Long.MIN_VALUE || tick - state.lastTick <= 2L;
        if (!sequential || tick - previous.serverTick() > 2L) state.descendingObserved = false;
        state.lastTick = tick;

        double verticalDelta = current.y() - previous.y();
        if (current.velocityY() <= -0.08 || verticalDelta <= -0.08) {
            state.descendingObserved = true;
            return;
        }

        boolean bothAir = MovementDetectorRules.isAirMaterial(previous.blockBelowMaterialName())
                && MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName());
        boolean impulse = previous.recentImpulse() || current.recentImpulse();
        if (MovementDetectorRules.isMidairLaunch(state.descendingObserved, current.velocityY(),
                verticalDelta, bothAir, impulse, sequential)) {
            long now = System.currentTimeMillis();
            if (now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
                signal(id, 0.60, 0.30,
                        String.format(java.util.Locale.ROOT,
                                "A fresh upward movement sample (vy=%.3f, dy=%.3f) followed a descending airborne phase without a tracked impulse. Untracked plugin velocity, client/server timing and unusual mechanics can affect this; review only.",
                                current.velocityY(), verticalDelta));
                state.lastSignalMillis = now;
            }
            state.descendingObserved = false;
        }
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!previous.worldId().equals(current.worldId())) return false;
        if (!"SURVIVAL".equals(current.gameModeName()) && !"ADVENTURE".equals(current.gameModeName())) return false;
        if (current.recentTeleport() || current.recentImpulse() || previous.recentImpulse()
                || current.inWater() || current.inLava() || current.inPowderedSnow()
                || current.gliding() || current.swimming() || current.climbing() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding()) return false;
        if (player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                || player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)) return false;
        return MovementDetectorRules.isAirMaterial(previous.blockBelowMaterialName())
                && MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName());
    }

    @Override public void onQuit(UUID playerId) { states.remove(playerId); }
    @Override public void clear() { states.clear(); }

    private static final class PlayerState {
        private long lastTick = Long.MIN_VALUE;
        private boolean descendingObserved;
        private long lastSignalMillis;
    }
}
