package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryModelRulesTest {
    @Test void packetArrivalGapsNeverBecomePingSpoofEvidence() {
        assertTrue(TelemetryModelRules.isLargePacketGap(400_000_000L, 350_000_000L));
        assertFalse(TelemetryModelRules.isLargePacketGap(100_000_000L, 350_000_000L));
        assertFalse(TelemetryModelRules.isPingGapMismatch(70, 600_000_000L));
        assertFalse(TelemetryModelRules.isPingGapMismatch(250, 600_000_000L));
        assertFalse(TelemetryModelRules.isPingGapMismatch(0, 10_000_000_000L));
    }

    @Test void boundsRotationToAttackAndRotationDiscontinuityRules() {
        assertTrue(TelemetryModelRules.isVeryFastRotationToAttack(20_000_000L));
        assertFalse(TelemetryModelRules.isVeryFastRotationToAttack(50_000_000L));
        assertTrue(TelemetryModelRules.isRapidRotationDiscontinuity(180, 5, 20_000_000L));
        assertFalse(TelemetryModelRules.isRapidRotationDiscontinuity(60, 5, 20_000_000L));
    }

    @Test void requiresSupportAndUpwardMotionForBunnyHopCandidates() {
        assertTrue(TelemetryModelRules.isBunnyHopTakeoff(true, 0.42, 0.24));
        assertFalse(TelemetryModelRules.isBunnyHopTakeoff(false, 0.42, 0.24));
        assertFalse(TelemetryModelRules.isBunnyHopTakeoff(true, 0.05, 0.24));
    }

    @Test void excludesImpulseAndNonGlidingStatesFromElytraRise() {
        assertTrue(TelemetryModelRules.isElytraRise(true, false, 0.3, 0.1));
        assertFalse(TelemetryModelRules.isElytraRise(false, false, 0.3, 0.1));
        assertFalse(TelemetryModelRules.isElytraRise(true, true, 0.3, 0.1));
    }

    @Test void vehicleRiseRequiresMountedPlayerOutsideFluidAndGround() {
        assertTrue(TelemetryModelRules.isVehicleRise(true, false, false, 0.3, 0.25, 0.4));
        assertFalse(TelemetryModelRules.isVehicleRise(false, false, false, 0.3, 0.25, 0.4));
        assertFalse(TelemetryModelRules.isVehicleRise(true, true, false, 0.3, 0.25, 0.4));
    }

    @Test void reportsOnlyBoundedHighAccuracySampleRuns() {
        assertTrue(TelemetryModelRules.isHighAccuracyRun(8, 8, 0.65));
        assertFalse(TelemetryModelRules.isHighAccuracyRun(7, 8, 0.65));
        assertFalse(TelemetryModelRules.isHighAccuracyRun(8, 8, 8.0));
    }
}
