package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NoclipRulesTest {
    @Test
    void requiresARealisticSegmentAndClearDistancePastTheBlockFace() {
        assertTrue(NoclipRules.isCandidate(1.2, 0.6));
        assertFalse(NoclipRules.isCandidate(0.4, 0.6));
        assertFalse(NoclipRules.isCandidate(2.8, 0.6));
        assertFalse(NoclipRules.isCandidate(1.2, 0.2));
        assertFalse(NoclipRules.isCandidate(1.2, Double.NaN));
        assertFalse(NoclipRules.isCandidate(1.2, 1.3));
    }
}
