package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementBurstRulesTest {
    @Test
    void stepRequiresLargeRiseShortHorizontalMoveAndSupportAtBothEnds() {
        assertTrue(MovementBurstRules.isStepOutlier(1.2, 0.5, 1, true, true));
        assertFalse(MovementBurstRules.isStepOutlier(0.6, 0.5, 1, true, true));
        assertFalse(MovementBurstRules.isStepOutlier(1.2, 0.5, 2, true, true));
        assertFalse(MovementBurstRules.isStepOutlier(1.2, 0.5, 1, true, false));
    }

    @Test
    void highJumpRequiresLargeRiseInBoundedWindow() {
        assertTrue(MovementBurstRules.isHighJumpOutlier(1.7, 8, false));
        assertFalse(MovementBurstRules.isHighJumpOutlier(1.3, 8, false));
        assertFalse(MovementBurstRules.isHighJumpOutlier(1.7, 13, false));
        assertFalse(MovementBurstRules.isHighJumpOutlier(1.7, 8, true));
    }

    @Test
    void longJumpRequiresLargePathAndNetTravel() {
        assertTrue(MovementBurstRules.isLongJumpOutlier(7.4, 6.5, 9, false));
        assertFalse(MovementBurstRules.isLongJumpOutlier(5.0, 4.8, 9, false));
        assertFalse(MovementBurstRules.isLongJumpOutlier(7.4, 6.5, 13, false));
        assertFalse(MovementBurstRules.isLongJumpOutlier(7.4, 6.5, 9, true));
        assertFalse(MovementBurstRules.isLongJumpOutlier(7.4, 8.0, 9, false));
    }
}
