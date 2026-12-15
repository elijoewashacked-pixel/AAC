package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementPacketRateWindowTest {
    @Test
    void rejectsDuplicateOrOutOfOrderMonotonicTimestamps() {
        MovementPacketRateWindow window = new MovementPacketRateWindow(192);
        assertTrue(window.record(1_000_000_000L));
        assertFalse(window.record(1_000_000_000L));
        assertFalse(window.record(999_000_000L));
    }

    @Test
    void separatesOrdinaryTwentyPerSecondFromSustainedThirtyPerSecondFixture() {
        MovementPacketRateWindow ordinary = new MovementPacketRateWindow(192);
        MovementPacketRateWindow accelerated = new MovementPacketRateWindow(192);
        long base = 1_000_000_000L;
        for (int i = 0; i <= 100; i++) ordinary.record(base + i * 50_000_000L);
        for (int i = 0; i <= 150; i++) accelerated.record(base + i * (1_000_000_000L / 30));

        double ordinaryRate = ordinary.ratePerSecond(base + 5_000_000_000L, 5_000_000_000L, 100, 4_500_000_000L);
        double acceleratedRate = accelerated.ratePerSecond(base + 5_000_000_000L, 5_000_000_000L, 122, 4_500_000_000L);
        assertTrue(ordinaryRate > 19.0 && ordinaryRate < 21.0);
        assertTrue(ordinaryRate < 26.0, "ordinary 20/s control must remain below the review threshold");
        // The ring is deliberately sized to hold the 151-sample sustained fixture.
        assertTrue(acceleratedRate >= 26.0);
    }
}
