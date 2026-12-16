package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementDetectorRulesExtraTest {
    @Test
    void fallDistanceCollapseNeedsLongFallAndNearZeroValue() {
        assertTrue(MovementDetectorRules.isFallDistanceCollapse(8.0, 0.0));
        assertFalse(MovementDetectorRules.isFallDistanceCollapse(3.0, 0.0));
        assertFalse(MovementDetectorRules.isFallDistanceCollapse(8.0, 4.0));
        assertFalse(MovementDetectorRules.isFallDistanceCollapse(Double.NaN, 0.0));
    }

    @Test
    void noSlowNeedsSustainedNearNormalWalkingSpeed() {
        assertTrue(MovementDetectorRules.isNoSlowMovement(10, 2.0));
        assertFalse(MovementDetectorRules.isNoSlowMovement(9, 2.0));
        assertFalse(MovementDetectorRules.isNoSlowMovement(10, 0.6));
        assertFalse(MovementDetectorRules.isNoSlowMovement(10, Double.NaN));
    }
}
