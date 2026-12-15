package com.apexac.packet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PacketMovementValidatorTest {
    @Test
    void acceptsOrdinaryMovement() {
        PacketSample sample = new PacketSample(1, 100, "PLAYER_POSITION", false, -1,
                true, true, true, 10.0, 64.0, -12.0, 90.0f, 30.0f, false);
        assertNull(PacketMovementValidator.findIssue(sample));
    }

    @Test
    void rejectsNonFiniteCoordinates() {
        PacketSample sample = new PacketSample(1, 100, "PLAYER_POSITION", false, -1,
                true, true, false, Double.NaN, 64.0, 0.0, 0.0f, 0.0f, false);
        assertEquals("non-finite position", PacketMovementValidator.findIssue(sample));
    }

    @Test
    void rejectsPitchOutsideProtocolDomain() {
        PacketSample sample = new PacketSample(1, 100, "PLAYER_ROTATION", false, -1,
                true, false, true, 0.0, 0.0, 0.0, 0.0f, 91.0f, false);
        assertEquals("pitch outside protocol range", PacketMovementValidator.findIssue(sample));
    }

    @Test
    void ignoresPositionValuesWhenPositionWasNotSent() {
        PacketSample sample = new PacketSample(1, 100, "PLAYER_ROTATION", false, -1,
                true, false, true, Double.NaN, Double.NaN, Double.NaN, 0.0f, 0.0f, false);
        assertNull(PacketMovementValidator.findIssue(sample));
    }
}
