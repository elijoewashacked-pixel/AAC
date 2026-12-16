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
 * Review-only fall-distance reset detector. After a long observed descent over air, a
 * server-side fall-distance value that collapses to near zero while the player is still
 * descending is reported. A normal landing (support block below) disarms the episode.
 */
public final class NoFallCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_COLLAPSED_SAMPLES = 2;
    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;
    private final Map<UUID, FallState> states = new HashMap<>();

    public NoFallCheck(Consumer<CheckSignal> sink) {
        super("nofall", "Fall Distance Reset", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (current.serverTick() <= previous.serverTick()) return;
        FallState state = states.get(id);
        if (!eligible(player, previous, current)) {
            disarm(id, state);
            return;
        }

        double verticalDelta = current.y() - previous.y();
        boolean overAir = MovementDetectorRules.isAirMaterial(previous.blockBelowMaterialName())
                && MovementDetectorRules.isAirMaterial(current.blockBelowMaterialName());
        boolean descending = overAir && verticalDelta <= -0.2 && current.velocityY() <= -0.2;
        if (!descending) {
            // Landing, ascent or a support block under the player ends the fall episode.
            disarm(id, state);
            return;
        }

        if (state == null) {
            state = new FallState();
            states.put(id, state);
        }
        if (state.lastTick != Long.MIN_VALUE && current.serverTick() - state.lastTick > 3L) state.rearm();
        state.lastTick = current.serverTick();

        double fallDistance = player.getFallDistance();
        if (!Double.isFinite(fallDistance)) return;
        state.maxFall = Math.max(state.maxFall, fallDistance);
        if (MovementDetectorRules.isFallDistanceCollapse(state.maxFall, fallDistance)) {
            state.collapsedSamples++;
        } else {
            state.collapsedSamples = 0;
        }

        long now = System.currentTimeMillis();
        if (state.collapsedSamples >= REQUIRED_COLLAPSED_SAMPLES
                && now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(id, 0.66, 0.40,
                    String.format(java.util.Locale.ROOT,
                            "Server-observed fall distance dropped from %.1f to %.2f blocks while the player was still descending over air (vy=%.3f). Event timing, plugins that reset fall distance and unusual mechanics can affect this; review only.",
                            state.maxFall, fallDistance, current.velocityY()));
            state.lastSignalMillis = now;
            state.rearm();
        }
    }

    private void disarm(UUID id, FallState state) {
        if (state == null) return;
        // Keep the object (and its alert cooldown) but forget the previous fall episode.
        state.rearm();
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!previous.worldId().equals(current.worldId())) return false;
        if (!"SURVIVAL".equals(current.gameModeName()) && !"ADVENTURE".equals(current.gameModeName())) return false;
        if (current.recentTeleport() || current.recentImpulse() || previous.recentImpulse()
                || current.inWater() || current.inLava() || current.inPowderedSnow()
                || current.gliding() || current.swimming() || current.climbing() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding()) return false;
        return !(player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.JUMP_BOOST));
    }

    @Override public void onQuit(UUID playerId) { states.remove(playerId); }
    @Override public void clear() { states.clear(); }

    private static final class FallState {
        private long lastTick = Long.MIN_VALUE;
        private double maxFall;
        private int collapsedSamples;
        private long lastSignalMillis;

        private void rearm() {
            lastTick = Long.MIN_VALUE;
            maxFall = 0.0;
            collapsedSamples = 0;
        }
    }
}
