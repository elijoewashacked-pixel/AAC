package com.apexac.check;

import com.apexac.check.impl.AutoClickerCheck;
import com.apexac.check.impl.MultiAuraCheck;
import com.apexac.check.impl.NoSwingCheck;
import com.apexac.check.impl.PacketSanityCheck;
import com.apexac.check.impl.ReachCheck;
import com.apexac.check.impl.TimerCheck;
import com.apexac.check.impl.WallHitCheck;
import com.apexac.check.impl.DeferredTelemetryCheck;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckCapabilityTest {
    @Test
    void concreteChecksDeclareOnlyTheEventsTheyConsume() {
        var sink = (java.util.function.Consumer<com.apexac.violation.CheckSignal>) signal -> { };
        var reach = new ReachCheck(sink);
        assertTrue(reach.handlesConfirmedHit());
        assertFalse(reach.handlesSwing());
        assertFalse(reach.handlesPacket());

        var autoclicker = new AutoClickerCheck(sink);
        assertTrue(autoclicker.handlesPacket());
        assertFalse(autoclicker.handlesSwing());
        assertFalse(autoclicker.handlesConfirmedHit());

        var noSwing = new NoSwingCheck(sink);
        assertTrue(noSwing.handlesSwing());
        assertTrue(noSwing.handlesConfirmedHit());
        assertFalse(noSwing.handlesPacket());

        var multiAura = new MultiAuraCheck(sink);
        assertTrue(multiAura.handlesConfirmedHit());
        assertFalse(multiAura.handlesPacket());

        var wallHit = new WallHitCheck(sink);
        assertTrue(wallHit.handlesConfirmedHit());
        assertFalse(wallHit.handlesPacket());

        var packetSanity = new PacketSanityCheck(sink);
        assertTrue(packetSanity.handlesPacket());
        assertFalse(packetSanity.handlesSwing());

        var timer = new TimerCheck(sink);
        assertTrue(timer.handlesPacket());
        assertFalse(timer.handlesConfirmedHit());
    }
    @Test
    void deferredModelsDeclareReviewOnlyAndPingSpoofHasNoActiveInput() {
        var sink = (java.util.function.Consumer<com.apexac.violation.CheckSignal>) signal -> { };
        var aimAssist = new DeferredTelemetryCheck("aimassist", CheckCategory.COMBAT, sink);
        assertTrue(aimAssist.isReviewOnly());
        assertTrue(aimAssist.hasObservableInput());
        assertTrue(aimAssist.handlesConfirmedHit());

        var elytra = new DeferredTelemetryCheck("elytrafly", CheckCategory.MOVEMENT, sink);
        assertTrue(elytra.isReviewOnly());
        assertTrue(elytra.hasObservableInput());
        assertTrue(elytra.handlesMovement());

        var fakeLag = new DeferredTelemetryCheck("fakelag", CheckCategory.COMBAT, sink);
        assertTrue(fakeLag.isReviewOnly());
        assertFalse(fakeLag.hasObservableInput());
        assertFalse(fakeLag.handlesPacket());

        var positionSpoof = new DeferredTelemetryCheck("positionspoof", CheckCategory.MOVEMENT, sink);
        assertTrue(positionSpoof.isReviewOnly());
        assertFalse(positionSpoof.hasObservableInput());
        assertFalse(positionSpoof.handlesPacket());

        var rotationSpoof = new DeferredTelemetryCheck("rotationspoof", CheckCategory.MOVEMENT, sink);
        assertTrue(rotationSpoof.isReviewOnly());
        assertFalse(rotationSpoof.hasObservableInput());
        assertFalse(rotationSpoof.handlesPacket());

        var pingSpoof = new DeferredTelemetryCheck("pingspoof", CheckCategory.COMBAT, sink);
        assertTrue(pingSpoof.isReviewOnly());
        assertFalse(pingSpoof.hasObservableInput());
        assertFalse(pingSpoof.handlesPacket());
        assertFalse(pingSpoof.handlesMovement());
        assertFalse(pingSpoof.handlesConfirmedHit());
        assertFalse(pingSpoof.handlesCombatAction());
    }

    @Test
    void dispatcherCannotActivateARegisteredModuleWithoutInputs() {
        var sink = (java.util.function.Consumer<com.apexac.violation.CheckSignal>) signal -> { };
        var pingSpoof = new DeferredTelemetryCheck("pingspoof", CheckCategory.COMBAT, sink);
        var manager = new CheckManager(new CheckRegistry());

        manager.register(pingSpoof, true);
        assertFalse(pingSpoof.isEnabled());
        assertFalse(manager.setConfiguredEnabled("pingspoof", true));
        assertFalse(manager.rearm("pingspoof", true));
    }

}
