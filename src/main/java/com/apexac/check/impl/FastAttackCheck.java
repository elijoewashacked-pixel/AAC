package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only signal for a run of accepted direct PvP hits made in rapid succession while the
 * server-reported attack-cooldown power was low. Vanilla accepts weakened early attacks, so a
 * single low-power hit is never evidence; only a sustained run is reported.
 */
public final class FastAttackCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_RUN = 6;
    private static final long ALERT_COOLDOWN_MILLIS = 8_000L;
    private final Map<UUID, PlayerState> states = new HashMap<>();

    public FastAttackCheck(Consumer<CheckSignal> sink) {
        super("fastattack", "FastAttack Cooldown", CheckCategory.COMBAT, sink);
    }

    @Override public boolean handlesConfirmedHit() { return true; }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || !(target instanceof Player) || action == null || action.projectile()) return;
        if (action.itemType().toUpperCase(java.util.Locale.ROOT).contains("SPEAR")) return;
        String mode = attacker.getGameMode().name();
        if (!"SURVIVAL".equals(mode) && !"ADVENTURE".equals(mode)) return;

        PlayerState state = states.computeIfAbsent(attacker.getUniqueId(), ignored -> new PlayerState());
        double power = attacker.getAttackCooldown();
        int run = state.window.record(action.serverTick(), power);
        long now = System.currentTimeMillis();
        if (run >= REQUIRED_RUN && now - state.lastAlertMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(attacker.getUniqueId(), 0.55, 0.30,
                    String.format(java.util.Locale.ROOT,
                            "%d consecutive accepted direct hits arrived within %d ticks of each other while the server-reported attack cooldown power was below %.2f (latest %.2f). Vanilla permits weakened early attacks, and weapon timing or server modifications can affect this; review only.",
                            run, FastAttackWindow.MAX_GAP_TICKS, FastAttackWindow.LOW_POWER_THRESHOLD, power));
            state.lastAlertMillis = now;
            state.window.reset();
        }
    }

    @Override public void onQuit(UUID playerId) { states.remove(playerId); }
    @Override public void clear() { states.clear(); }

    private static final class PlayerState {
        private final FastAttackWindow window = new FastAttackWindow();
        private long lastAlertMillis;
    }
}
