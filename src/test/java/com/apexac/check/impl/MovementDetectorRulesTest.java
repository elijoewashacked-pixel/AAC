package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementDetectorRulesTest {
    @Test
    void airJumpRequiresObservedDescentThenNewUpwardLaunch() {
        assertTrue(MovementDetectorRules.isMidairLaunch(true, 0.30, 0.08, true, false, true));
        assertFalse(MovementDetectorRules.isMidairLaunch(false, 0.30, 0.08, true, false, true));
        assertFalse(MovementDetectorRules.isMidairLaunch(true, 0.10, 0.08, true, false, true));
        assertFalse(MovementDetectorRules.isMidairLaunch(true, 0.30, 0.01, true, false, true));
    }

    @Test
    void airJumpRejectsUnknownOrExternalMovementContext() {
        assertFalse(MovementDetectorRules.isMidairLaunch(true, 0.30, 0.08, false, false, true));
        assertFalse(MovementDetectorRules.isMidairLaunch(true, 0.30, 0.08, true, true, true));
        assertFalse(MovementDetectorRules.isMidairLaunch(true, 0.30, 0.08, true, false, false));
        assertFalse(MovementDetectorRules.isMidairLaunch(true, Double.NaN, 0.08, true, false, true));
    }

    @Test
    void spiderRequiresSustainedUpwardMovementBesideWall() {
        assertTrue(MovementDetectorRules.isWallClimbSample(0.10, 0.08, true, true, false));
        assertFalse(MovementDetectorRules.isWallClimbSample(0.10, 0.08, false, true, false));
        assertFalse(MovementDetectorRules.isWallClimbSample(0.10, 0.08, true, false, false));
        assertFalse(MovementDetectorRules.isWallClimbSample(0.10, 0.08, true, true, true));
        assertTrue(MovementDetectorRules.isSustainedWallClimb(8, 1.00, 0.70));
        assertFalse(MovementDetectorRules.isSustainedWallClimb(7, 1.00, 0.70));
        assertFalse(MovementDetectorRules.isSustainedWallClimb(8, 0.70, 0.50));
        assertFalse(MovementDetectorRules.isSustainedWallClimb(8, 1.00, 3.50));
    }

    @Test
    void inventoryMoveRequiresRealContainerAndCoherentTravel() {
        assertTrue(MovementDetectorRules.isContainerInventory("CHEST"));
        assertTrue(MovementDetectorRules.isContainerInventory("ANVIL"));
        assertFalse(MovementDetectorRules.isContainerInventory("CRAFTING"));
        assertFalse(MovementDetectorRules.isContainerInventory("PLAYER"));
        assertFalse(MovementDetectorRules.isContainerInventory("CREATIVE"));
        assertFalse(MovementDetectorRules.isContainerInventory(null));
        assertTrue(MovementDetectorRules.isSustainedInventoryMovement(8, 1.10, 1.20));
        assertFalse(MovementDetectorRules.isSustainedInventoryMovement(7, 1.10, 1.20));
        assertFalse(MovementDetectorRules.isSustainedInventoryMovement(8, 0.80, 0.90));
        assertFalse(MovementDetectorRules.isSustainedInventoryMovement(8, 1.10, 2.00));
    }

    @Test
    void airMaterialRecognitionIsExact() {
        assertTrue(MovementDetectorRules.isAirMaterial("AIR"));
        assertTrue(MovementDetectorRules.isAirMaterial("CAVE_AIR"));
        assertTrue(MovementDetectorRules.isAirMaterial("VOID_AIR"));
        assertFalse(MovementDetectorRules.isAirMaterial("WATER"));
        assertFalse(MovementDetectorRules.isAirMaterial("STONE"));
        assertFalse(MovementDetectorRules.isAirMaterial(null));
    }
}
