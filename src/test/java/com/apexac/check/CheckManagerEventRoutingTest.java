package com.apexac.check;

import com.apexac.combat.CombatAction;
import com.apexac.packet.PacketSample;
import com.apexac.movement.MovementStateSnapshot;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CheckManagerEventRoutingTest {
    @Test
    void onlyDispatchesEventsAHandlerActuallyConsumes() {
        CheckRegistry registry = new CheckRegistry();
        CheckManager manager = new CheckManager(registry);
        AtomicInteger swingCalls = new AtomicInteger();
        AtomicInteger hitCalls = new AtomicInteger();
        AtomicInteger packetCalls = new AtomicInteger();
        AtomicInteger movementCalls = new AtomicInteger();

        manager.register(new TestCheck("swing", true, false, false, false,
                swingCalls, hitCalls, packetCalls, movementCalls), true);
        manager.register(new TestCheck("disabled", true, true, true, true,
                new AtomicInteger(), new AtomicInteger(), new AtomicInteger(), new AtomicInteger()), false);
        manager.register(new TestCheck("movement", false, false, false, true,
                new AtomicInteger(), new AtomicInteger(), new AtomicInteger(), movementCalls), true);

        manager.onSwing(null, null);
        manager.onConfirmedHit(null, null, null);
        manager.onPacket(null, null);
        manager.onMovement(null, null, null);

        assertEquals(1, swingCalls.get());
        assertEquals(0, hitCalls.get());
        assertEquals(0, packetCalls.get());
        assertEquals(1, movementCalls.get());
        CheckManager.RuntimeSnapshot snapshot = manager.runtimeSnapshots().getFirst();
        assertEquals(1L, snapshot.swingEvents());
        assertEquals(0L, snapshot.hitEvents());
        assertEquals(0L, snapshot.packetEvents());
        assertEquals(0L, snapshot.movementEvents());
        assertEquals(1L, snapshot.successfulCalls());
        CheckManager.RuntimeSnapshot movementSnapshot = manager.runtimeSnapshots().get(2);
        assertEquals(1L, movementSnapshot.movementEvents());
    }

    private static final class TestCheck implements DetectionCheck {
        private final String id;
        private final boolean swing, hit, packet, movement;
        private final AtomicInteger swingCalls, hitCalls, packetCalls, movementCalls;
        private boolean enabled;

        private TestCheck(String id, boolean swing, boolean hit, boolean packet, boolean movement,
                          AtomicInteger swingCalls, AtomicInteger hitCalls, AtomicInteger packetCalls, AtomicInteger movementCalls) {
            this.id = id; this.swing = swing; this.hit = hit; this.packet = packet; this.movement = movement;
            this.swingCalls = swingCalls; this.hitCalls = hitCalls; this.packetCalls = packetCalls; this.movementCalls = movementCalls;
        }
        public String id() { return id; }
        public String name() { return id; }
        public CheckCategory category() { return CheckCategory.COMBAT; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean value) { enabled = value; }
        public boolean handlesSwing() { return swing; }
        public boolean handlesConfirmedHit() { return hit; }
        public boolean handlesPacket() { return packet; }
        public boolean handlesMovement() { return movement; }
        public void onSwing(Player player, CombatAction action) { swingCalls.incrementAndGet(); }
        public void onConfirmedHit(Player player, Entity target, CombatAction action) { hitCalls.incrementAndGet(); }
        public void onPacket(Player player, PacketSample sample) { packetCalls.incrementAndGet(); }
        public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) { movementCalls.incrementAndGet(); }
    }
}
