package com.apexac.check;

import com.apexac.movement.ImpulseRecord;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CheckManagerImpulseRoutingTest {
    @Test
    void dispatchesImpulseAndCompletionToImpulseCapableChecks() {
        CheckRegistry registry = new CheckRegistry();
        CheckManager manager = new CheckManager(registry);
        AtomicInteger impulseCalls = new AtomicInteger();
        AtomicInteger completionCalls = new AtomicInteger();

        manager.register(new ImpulseCaptureCheck(impulseCalls, completionCalls), true);
        ImpulseRecord impulse = new ImpulseRecord(ImpulseRecord.ImpulseSource.KNOCKBACK,
                20L, 1_000_000L, 0.6, 0.0, 0.0, 30L);

        manager.onImpulse(null, impulse);
        manager.onImpulseWindowComplete(null, impulse);

        assertEquals(1, impulseCalls.get());
        assertEquals(1, completionCalls.get());
        assertEquals(1L, manager.runtimeSnapshots().getFirst().impulseEvents());
    }

    private static final class ImpulseCaptureCheck implements DetectionCheck {
        private final AtomicInteger impulseCalls;
        private final AtomicInteger completionCalls;
        private boolean enabled;

        private ImpulseCaptureCheck(AtomicInteger impulseCalls, AtomicInteger completionCalls) {
            this.impulseCalls = impulseCalls;
            this.completionCalls = completionCalls;
        }

        @Override public String id() { return "impulse-test"; }
        @Override public String name() { return "Impulse test"; }
        @Override public CheckCategory category() { return CheckCategory.COMBAT; }
        @Override public boolean isEnabled() { return enabled; }
        @Override public void setEnabled(boolean value) { enabled = value; }
        @Override public boolean handlesImpulse() { return true; }
        @Override public void onImpulse(Player player, ImpulseRecord impulse) { impulseCalls.incrementAndGet(); }
        @Override public void onImpulseWindowComplete(Player player, ImpulseRecord impulse) {
            completionCalls.incrementAndGet();
        }
    }
}
