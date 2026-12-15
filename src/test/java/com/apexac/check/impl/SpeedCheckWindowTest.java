package com.apexac.check.impl;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpeedCheckWindowTest {
    @Test void requiresTwentyCompletedTicksBeforeEvaluating() {
        TickDistanceWindow window = new TickDistanceWindow(20);
        assertFalse(window.record(100, 0.30));
        for (long tick = 101; tick < 120; tick++) assertFalse(window.record(tick, 0.30));
        assertTrue(window.record(120, 0.30));
        assertEquals(20, window.size());
        assertEquals(0.30, window.averagePerTick(), 1.0e-9);
    }

    @Test void insertsZeroDistanceTicksAcrossShortGaps() {
        TickDistanceWindow window = new TickDistanceWindow(20);
        window.record(100, 0.40);
        window.record(102, 0.40);
        assertEquals(2, window.size());
        assertEquals(0.20, window.averagePerTick(), 1.0e-9);
    }

    @Test void longIdleGapClearsOldSpeedEvidence() {
        TickDistanceWindow window = new TickDistanceWindow(20);
        window.record(100, 1.00);
        window.record(140, 0.10);
        assertFalse(window.record(141, 0.10));
        assertTrue(window.averagePerTick() < 0.2);
    }

    @Test void rejectsNegativeOrNonFiniteDistance() {
        TickDistanceWindow window = new TickDistanceWindow(20);
        assertFalse(window.record(1, Double.NaN));
        assertFalse(window.record(2, -1.0));
        assertEquals(0, window.size());
    }
}
