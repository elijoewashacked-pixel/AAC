package com.apexac.packet;

/** Immutable, primitive-only packet observation copied off the network callback thread. */
public record PacketSample(
        long sequence,
        long timestampNanos,
        String packetName,
        boolean attack,
        int targetEntityId,
        boolean movementPacket,
        boolean positionChanged,
        boolean rotationChanged,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        boolean clientReportedOnGround,
        boolean inputChanged,
        boolean inputForward,
        boolean inputBackward,
        boolean inputLeft,
        boolean inputRight,
        boolean inputJump,
        boolean inputSneak,
        boolean inputSprint
) {
    /** Backwards-compatible constructor for packet types that do not carry player input. */
    public PacketSample(long sequence, long timestampNanos, String packetName,
                        boolean attack, int targetEntityId, boolean movementPacket,
                        boolean positionChanged, boolean rotationChanged,
                        double x, double y, double z, float yaw, float pitch,
                        boolean clientReportedOnGround) {
        this(sequence, timestampNanos, packetName, attack, targetEntityId, movementPacket,
                positionChanged, rotationChanged, x, y, z, yaw, pitch, clientReportedOnGround,
                false, false, false, false, false, false, false, false);
    }

    public PacketSample {
        packetName = packetName == null ? "UNKNOWN" : packetName;
    }

    public PacketSample withSequence(long nextSequence) {
        return new PacketSample(nextSequence, timestampNanos, packetName, attack, targetEntityId,
                movementPacket, positionChanged, rotationChanged, x, y, z, yaw, pitch,
                clientReportedOnGround, inputChanged, inputForward, inputBackward, inputLeft,
                inputRight, inputJump, inputSneak, inputSprint);
    }

    public MovementInputState toMovementInputState() {
        if (!inputChanged) return MovementInputState.UNKNOWN;
        return new MovementInputState(sequence, timestampNanos, inputForward, inputBackward,
                inputLeft, inputRight, inputJump, inputSneak, inputSprint);
    }
}
