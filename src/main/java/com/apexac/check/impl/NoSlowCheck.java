package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.violation.CheckSignal;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only heuristic: sustained near-normal walking displacement while the player is actively
 * using an item that vanilla slows movement for (eating, drinking, drawing a bow, blocking).
 * Sprinting, effects, impulses, airborne momentum and high-slipperiness supports are excluded.
 */
public final class NoSlowCheck extends AbstractDetectionCheck {
    private static final int MAX_WINDOW_TICKS = 40;
    private static final long ALERT_COOLDOWN_MILLIS = 15_000L;
    private final Map<UUID, UseWindow> windows = new HashMap<>();

    public NoSlowCheck(Consumer<CheckSignal> sink) {
        super("noslow", "Item Use Slowdown", CheckCategory.MOVEMENT, sink);
    }

    @Override public boolean handlesMovement() { return true; }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        UUID id = player.getUniqueId();
        if (current.serverTick() <= previous.serverTick()) return;
        UseWindow state = windows.get(id);

        if (!eligible(player, previous, current) || !isSlowingItemInUse(player)) {
            if (state != null) state.reset();
            return;
        }
        // Sprint transitions and momentum carry-over invalidate the sample.
        if (previous.sprinting() || current.sprinting()
                || !previous.worldId().equals(current.worldId())) {
            if (state != null) state.reset();
            return;
        }

        double horizontal = Math.hypot(current.x() - previous.x(), current.z() - previous.z());
        if (!Double.isFinite(horizontal) || horizontal > 2.0) {
            if (state != null) state.reset();
            return;
        }
        if (state == null) {
            state = new UseWindow();
            windows.put(id, state);
        }
        long tick = current.serverTick();
        if (tick <= state.lastTick) return;
        if (state.lastTick != Long.MIN_VALUE && tick - state.lastTick > 2L) state.reset();
        state.lastTick = tick;
        state.ticks++;
        state.travel += horizontal;

        if (MovementDetectorRules.isNoSlowMovement(state.ticks, state.travel)) {
            long now = System.currentTimeMillis();
            if (now - state.lastSignalMillis >= ALERT_COOLDOWN_MILLIS) {
                signal(id, 0.55, 0.30,
                        String.format(java.util.Locale.ROOT,
                                "Averaged %.3f blocks/tick horizontally over %d consecutive observed ticks while actively using an item that normally slows movement. Custom items, attributes, terrain and client/server timing can affect this; review only.",
                                state.travel / state.ticks, state.ticks));
                state.lastSignalMillis = now;
            }
            state.reset();
        } else if (state.ticks >= MAX_WINDOW_TICKS) {
            state.reset();
        }
    }

    private static boolean eligible(Player player, MovementStateSnapshot previous,
                                    MovementStateSnapshot current) {
        if (!"SURVIVAL".equals(current.gameModeName()) && !"ADVENTURE".equals(current.gameModeName())) return false;
        if (current.recentTeleport() || current.recentImpulse() || previous.recentImpulse()
                || current.inWater() || current.inLava() || current.inPowderedSnow()
                || current.gliding() || current.swimming() || current.climbing() || current.riding()
                || current.flying() || current.allowFlight() || current.riptiding()) return false;
        if (player.hasPotionEffect(PotionEffectType.SPEED)
                || player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                || player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)) return false;
        // Require stable, non-slippery support under both samples (no airborne momentum).
        return isNormalSupport(previous.blockBelowMaterialName())
                && isNormalSupport(current.blockBelowMaterialName());
    }

    private static boolean isNormalSupport(String materialName) {
        if (materialName == null || MovementDetectorRules.isAirMaterial(materialName)) return false;
        String name = materialName.toUpperCase(java.util.Locale.ROOT);
        return !(name.contains("ICE") || name.contains("SLIME") || name.contains("HONEY")
                || name.contains("SOUL_SAND") || name.contains("WATER") || name.contains("LAVA")
                || name.contains("SCAFFOLDING") || name.contains("LADDER") || name.contains("VINE")
                || name.contains("COBWEB") || name.contains("SNOW"));
    }

    private static boolean isSlowingItemInUse(Player player) {
        if (!player.isHandRaised()) return false;
        ItemStack item = player.getActiveItem();
        if (item == null) return false;
        Material type = item.getType();
        if (type == null || type.isAir()) return false;
        if (type.isEdible()) return true;
        String name = type.name();
        return name.equals("POTION") || name.equals("MILK_BUCKET") || name.equals("BOW")
                || name.equals("CROSSBOW") || name.equals("SHIELD");
    }

    @Override public void onQuit(UUID playerId) { windows.remove(playerId); }
    @Override public void clear() { windows.clear(); }

    private static final class UseWindow {
        private long lastTick = Long.MIN_VALUE;
        private int ticks;
        private double travel;
        private long lastSignalMillis;

        private void reset() {
            lastTick = Long.MIN_VALUE;
            ticks = 0;
            travel = 0.0;
        }
    }
}
