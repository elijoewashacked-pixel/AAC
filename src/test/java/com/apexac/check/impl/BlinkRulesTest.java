package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlinkRulesTest {
    @Test
    void largeSinglePacketMovementsAreDistinctFromNormalMovement() {
        assertTrue(BlinkRules.isOutlier(3.1, 100_000_000L));
        assertFalse(BlinkRules.isOutlier(0.7, 100_000_000L));
        assertFalse(BlinkRules.isOutlier(3.1, 900_000_000L));
        assertFalse(BlinkRules.isOutlier(3.1, 5_000_000L));
    }
}
