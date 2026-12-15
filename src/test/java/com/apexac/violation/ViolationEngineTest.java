package com.apexac.violation;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViolationEngineTest {
    @Test
    void accumulatesDistinctSignalsAndReturnsRecentEvidence() {
        ViolationEngine engine = new ViolationEngine(30.0);
        UUID player = UUID.randomUUID();
        long now = System.currentTimeMillis();
        engine.record(new CheckSignal(player, "reach", "Reach", "COMBAT", 10, now, 0.8, 2.0, "extended range"));
        engine.record(new CheckSignal(player, "packet-sanity", "Packet Sanity", "PACKET", 11, now + 1, 0.99, 3.0, "bad packet"));
        ViolationSnapshot snapshot = engine.snapshot(player, 60_000L);
        assertEquals(2, snapshot.distinctChecksInWindow());
        assertEquals(2, engine.getRecentSignals(player, 10).size());
        assertTrue(snapshot.totalViolationLevel() >= 4.9);
    }

    @Test
    void futureTimestampsAndOversizedSignalsAreClamped() {
        long future = System.currentTimeMillis() + 60_000L;
        CheckSignal signal = new CheckSignal(UUID.randomUUID(), "reach", "Reach", "COMBAT",
                -5L, future, 2.0, Double.MAX_VALUE, "test");
        assertTrue(signal.serverTick() >= 0L);
        assertTrue(signal.timestampMillis() <= System.currentTimeMillis());
        assertEquals(1.0, signal.confidence());
        assertEquals(100.0, signal.violationAdded());
    }

    @Test
    void boundsAndSanitizesSignalText() {
        String longText = "x".repeat(400);
        CheckSignal signal = new CheckSignal(UUID.randomUUID(), "reach", longText, "COMBAT\nBAD", 1,
                System.currentTimeMillis(), 4.0, -1.0, "a\nb".repeat(200));
        assertEquals(96, signal.checkName().length());
        assertEquals("COMBAT BAD", signal.category());
        assertTrue(signal.confidence() <= 1.0);
        assertEquals(0.0, signal.violationAdded());
        assertTrue(signal.detail().length() <= 240);
    }

    @Test
    void globalFeedStillRecordsWhenPerPlayerStateCapacityIsFull() {
        ViolationEngine engine = new ViolationEngine(30.0);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 1000; i++) {
            engine.record(new CheckSignal(UUID.randomUUID(), "reach", "Reach", "COMBAT",
                    i, now, 0.5, 0.1, "tracked-" + i));
        }
        UUID overflowPlayer = UUID.randomUUID();
        engine.record(new CheckSignal(overflowPlayer, "timer", "Timer", "MOVEMENT",
                1001, now, 0.7, 0.2, "global-only-observation"));

        assertEquals(1000, engine.trackedPlayerCount());
        assertEquals("global-only-observation", engine.getRecentSignalsGlobal(1).get(0).detail());
        assertTrue(engine.getRecentSignals(overflowPlayer, 5).isEmpty());
    }

    @Test
    void globalRecentSignalsAreNewestFirstAndBounded() {
        ViolationEngine engine = new ViolationEngine(30.0);
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 300; i++) {
            engine.record(new CheckSignal(player, "reach", "Reach", "COMBAT", i,
                    System.currentTimeMillis(), 0.5, 0.1, "sample-" + i));
        }
        var recent = engine.getRecentSignalsGlobal(5);
        assertEquals(5, recent.size());
        assertEquals("sample-299", recent.get(0).detail());
        assertEquals("sample-295", recent.get(4).detail());
        assertEquals(256, engine.getRecentSignalsGlobal(999).size());
    }
}
