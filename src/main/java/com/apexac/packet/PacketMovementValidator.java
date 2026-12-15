package com.apexac.packet;

/** Stateless validation for fields whose protocol domains are unambiguous. */
public final class PacketMovementValidator {
    private static final double MAX_COORDINATE = 33_554_432.0;
    private PacketMovementValidator() { }

    public static String findIssue(PacketSample sample) {
        if (sample == null || !sample.movementPacket()) return null;
        if (sample.positionChanged()) {
            if (!Double.isFinite(sample.x()) || !Double.isFinite(sample.y()) || !Double.isFinite(sample.z())) return "non-finite position";
            if (Math.abs(sample.x()) > MAX_COORDINATE || Math.abs(sample.y()) > MAX_COORDINATE || Math.abs(sample.z()) > MAX_COORDINATE) return "position outside protocol coordinate range";
        }
        if (sample.rotationChanged()) {
            if (!Float.isFinite(sample.yaw()) || !Float.isFinite(sample.pitch())) return "non-finite rotation";
            if (sample.pitch() < -90.0f || sample.pitch() > 90.0f) return "pitch outside protocol range";
        }
        return null;
    }
}
