package com.apexac.check.impl;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AirborneEvidenceTest {
    @Test void riseRequiresSustainedAirborneTicksAndMeaningfulGain() {
        assertFalse(AirborneEvidence.sustainedRise(8, 2.0));
        assertFalse(AirborneEvidence.sustainedRise(12, 1.2));
        assertTrue(AirborneEvidence.sustainedRise(12, 1.9));
        assertFalse(AirborneEvidence.sustainedRise(12, Double.NaN));
    }

    @Test void hoverRequiresStableAltitudeAndHorizontalTravel() {
        assertFalse(AirborneEvidence.sustainedHover(17, 0.1, 1.0, 0.0));
        assertFalse(AirborneEvidence.sustainedHover(20, 0.1, 0.2, 0.0));
        assertFalse(AirborneEvidence.sustainedHover(20, 0.4, 1.0, 0.0));
        assertTrue(AirborneEvidence.sustainedHover(20, 0.1, 1.0, 0.0));
    }
}
