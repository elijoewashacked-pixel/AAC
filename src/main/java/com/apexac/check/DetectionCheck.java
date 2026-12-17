package com.apexac.check;

import com.apexac.combat.CombatAction;
import com.apexac.packet.PacketSample;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.movement.ImpulseRecord;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Event-driven detection contract. Implementations must be conservative and side-effect free. */
public interface DetectionCheck extends Check {
    /** Review-only models may publish observations but must never independently enforce. */
    default boolean isReviewOnly() { return false; }

    /** True only when this check consumes at least one real server-observable event source. */
    default boolean hasObservableInput() {
        return handlesSwing() || handlesCombatAction() || handlesConfirmedHit()
                || handlesPacket() || handlesMovement() || handlesImpulse();
    }

    /** Event capabilities keep dispatch counters meaningful and avoid calling no-op handlers. */
    default boolean handlesSwing() { return false; }
    default boolean handlesCombatAction() { return false; }
    default boolean handlesConfirmedHit() { return false; }
    default boolean handlesPacket() { return false; }
    default boolean handlesMovement() { return false; }
    default boolean handlesImpulse() { return false; }
    default void onSwing(Player player, CombatAction action) { }
    default void onCombatAction(Player player, CombatAction action) { }
    default void onConfirmedHit(Player attacker, Entity target, CombatAction action) { }
    default void onPacket(Player player, PacketSample sample) { }
    default void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) { }
    default void onImpulse(Player player, ImpulseRecord impulse) { }
    default void onImpulseWindowComplete(Player player, ImpulseRecord impulse) { }
    default void onTeleport(UUID playerId) { }
    default void onQuit(UUID playerId) { }
    default void clear() { }
}
