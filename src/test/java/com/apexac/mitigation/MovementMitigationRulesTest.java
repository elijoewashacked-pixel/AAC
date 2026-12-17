package com.apexac.mitigation;

import org.junit.jupiter.api.Test;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementMitigationRulesTest {
    @Test void bundledDefaultsEnableOnlyConservativeCollisionCorrection() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream("mitigation.yml")) {
            assertTrue(stream != null, "mitigation.yml must be packaged");
            YamlConfiguration config = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            assertTrue(config.getBoolean("enabled"));
            assertTrue(config.getBoolean("movement.enabled"));
            assertTrue(config.getBoolean("movement.collision-correction"));
            assertFalse(config.getBoolean("movement.setback"));
            assertFalse(config.getBoolean("packets.cancel-malformed"));
            assertFalse(config.getBoolean("combat.cancel-invalid-interactions"));
        }
    }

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
