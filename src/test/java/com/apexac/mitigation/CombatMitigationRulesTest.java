package com.apexac.mitigation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatMitigationRulesTest {
    private static boolean decide(double measured, double maximum) {
        return CombatMitigationRules.shouldCancelReach(
                true, true, true, false, true, true, true, measured, maximum);
    }

    @Test void cancelsOnlyDistancesBeyondTheHardMargin() {
        assertTrue(decide(4.26, 4.25));
        assertFalse(decide(4.25, 4.25));
        assertFalse(decide(3.70, 4.25));
    }

    @Test void uncertainConditionsFailOpen() {
        assertFalse(CombatMitigationRules.shouldCancelReach(
                false, true, true, false, true, true, true, 8.0, 4.25));
        assertFalse(CombatMitigationRules.shouldCancelReach(
                true, false, true, false, true, true, true, 8.0, 4.25));
        assertFalse(CombatMitigationRules.shouldCancelReach(
                true, true, true, true, true, true, true, 8.0, 4.25));
        assertFalse(CombatMitigationRules.shouldCancelReach(
                true, true, true, false, false, true, true, 8.0, 4.25));
        assertFalse(CombatMitigationRules.shouldCancelReach(
                true, true, true, false, true, false, true, 8.0, 4.25));
        assertFalse(CombatMitigationRules.shouldCancelReach(
                true, true, true, false, true, true, false, 8.0, 4.25));
    }

    @Test void rejectsInvalidMeasurements() {
        assertFalse(decide(Double.NaN, 4.25));
        assertFalse(decide(Double.POSITIVE_INFINITY, 4.25));
        assertFalse(decide(-1.0, 4.25));
        assertFalse(decide(5.0, Double.NaN));
        assertFalse(decide(5.0, 0.0));
    }
}
