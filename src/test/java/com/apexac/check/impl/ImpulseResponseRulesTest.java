package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImpulseResponseRulesTest {
    @Test
    void acceptsOnlyStrongImpulseWithNegligibleMovementInReviewWindow() {
        assertTrue(ImpulseResponseRules.shouldReport(0.60, 0.03, 4, true));
    }

    @Test
    void rejectsWeakImpulse() {
        assertFalse(ImpulseResponseRules.shouldReport(0.20, 0.01, 4, true));
    }

    @Test
    void rejectsMeaningfulMovementResponse() {
        assertFalse(ImpulseResponseRules.shouldReport(0.60, 0.30, 4, true));
    }

    @Test
    void rejectsBlockedOrUnloadedImpulseLane() {
        assertFalse(ImpulseResponseRules.shouldReport(0.60, 0.01, 4, false));
    }

    @Test
    void rejectsSamplesOutsideReviewWindow() {
        assertFalse(ImpulseResponseRules.shouldReport(0.60, 0.01, 2, true));
        assertFalse(ImpulseResponseRules.shouldReport(0.60, 0.01, 7, true));
    }

    @Test
    void rejectsNonFiniteMeasurements() {
        assertFalse(ImpulseResponseRules.shouldReport(Double.NaN, 0.01, 4, true));
        assertFalse(ImpulseResponseRules.shouldReport(0.60, Double.NaN, 4, true));
    }
}
