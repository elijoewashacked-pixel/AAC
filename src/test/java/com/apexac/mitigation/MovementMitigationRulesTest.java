package com.apexac.mitigation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementMitigationRulesTest {
    @Test void correctsOnlyNewShortMoveIntoCollision() {
        assertTrue(MovementMitigationRules.shouldCorrect(
                true, true, false, false, false, false, true, 0.25));
    }

    @Test void disabledAndExemptPlayersAreNeverCorrected() {
        assertFalse(MovementMitigationRules.shouldCorrect(
                false, true, false, false, false, false, true, 0.25));
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, true, false, false, false, true, 0.25));
    }

    @Test void skipsExistingOverlapTeleportAndImpulse() {
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, false, false, false, true, true, 0.25));
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, false, true, false, false, true, 0.25));
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, false, false, true, false, true, 0.25));
    }

    @Test void skipsIneligibleMovementAndUnreasonableDisplacement() {
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, false, false, false, false, false, true, 0.25));
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, false, false, false, false, true, 4.0));
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, false, false, false, false, true, Double.NaN));
    }

    @Test void clearDestinationDoesNotTriggerCorrection() {
        assertFalse(MovementMitigationRules.shouldCorrect(
                true, true, false, false, false, false, false, 0.25));
    }
}
