package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SwingCorrelationWindowTest {
    @Test
    void swingBeforeHitCorrelatesWithinTwoTicks() {
        SwingCorrelationWindow window = new SwingCorrelationWindow();
        window.recordSwing(100L);
        assertEquals(0, window.recordHit(101L));
        assertEquals(0, window.consecutiveUnswungHits());
    }

    @Test
    void swingAfterHitAlsoCorrelatesWithinTwoTicks() {
        SwingCorrelationWindow window = new SwingCorrelationWindow();
        window.recordHit(100L);
        window.recordSwing(102L);
        assertEquals(0, window.consecutiveUnswungHits());
        assertEquals(0, window.pendingHits());
    }

    @Test
    void repeatedUncorrelatedHitsAccumulateOnlyAfterCorrelationWindowExpires() {
        SwingCorrelationWindow window = new SwingCorrelationWindow();
        for (long tick = 0L; tick <= 15L; tick += 3L) {
            window.recordHit(tick);
        }
        assertEquals(5, window.consecutiveUnswungHits());
    }
}
