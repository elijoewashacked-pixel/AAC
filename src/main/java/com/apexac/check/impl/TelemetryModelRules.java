package com.apexac.check.impl;

/** Pure, deterministic threshold rules used by the deferred telemetry models. */
final class TelemetryModelRules {
    private TelemetryModelRules() { }

    static boolean isLargePacketGap(long gapNanos, long thresholdNanos) {
        return gapNanos >= thresholdNanos && gapNanos <= 10_000_000_000L;
    }

    /**
     * Packet-arrival gaps are not a valid substitute for a round-trip latency measurement.
     * Paper's reported ping is only a coarse application estimate, so this model must not
     * create PingSpoof evidence from ping/gap comparisons.
     */
    static boolean isPingGapMismatch(int reportedPingMillis, long gapNanos) {
        return false;
    }

    static boolean isVeryFastRotationToAttack(long afterRotationNanos) {
        return afterRotationNanos >= 0L && afterRotationNanos <= 35_000_000L;
    }

    static boolean isRapidRotationDiscontinuity(double yawDelta, double pitchDelta, long intervalNanos) {
        return Double.isFinite(yawDelta) && Double.isFinite(pitchDelta)
                && yawDelta >= 150.0 && intervalNanos > 0L && intervalNanos <= 25_000_000L;
    }

    static boolean isUncommandedLateralMotion(double lateralRatio) {
        return Double.isFinite(lateralRatio) && lateralRatio >= 0.72 && lateralRatio <= 1.0;
    }

    static boolean isBunnyHopTakeoff(boolean supportedBefore, double upwardVelocity, double horizontalDistance) {
        return supportedBefore && Double.isFinite(upwardVelocity) && Double.isFinite(horizontalDistance)
                && upwardVelocity > 0.12 && horizontalDistance > 0.08;
    }

    static boolean isElytraRise(boolean gliding, boolean recentImpulse, double verticalVelocity, double verticalDelta) {
        return gliding && !recentImpulse && Double.isFinite(verticalVelocity) && Double.isFinite(verticalDelta)
                && verticalVelocity > 0.12 && verticalDelta > 0.02;
    }

    static boolean isVehicleRise(boolean riding, boolean inFluid, boolean onGround,
                                 double verticalDelta, double verticalVelocity, double horizontalDistance) {
        return riding && !inFluid && !onGround && Double.isFinite(verticalDelta)
                && Double.isFinite(verticalVelocity) && Double.isFinite(horizontalDistance)
                && verticalDelta > 0.16 && verticalVelocity > 0.18 && horizontalDistance > 0.08;
    }

    static double angularErrorDegrees(double originX, double originY, double originZ,
                                      double directionX, double directionY, double directionZ,
                                      double targetX, double targetY, double targetZ) {
        double dx = targetX - originX, dy = targetY - originY, dz = targetZ - originZ;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double directionLength = Math.sqrt(directionX * directionX + directionY * directionY + directionZ * directionZ);
        if (!Double.isFinite(length) || !Double.isFinite(directionLength) || length <= 0.0 || directionLength <= 0.0) return Double.NaN;
        double cosine = (dx * directionX + dy * directionY + dz * directionZ) / (length * directionLength);
        cosine = Math.max(-1.0, Math.min(1.0, cosine));
        return Math.toDegrees(Math.acos(cosine));
    }

    static boolean isHighAccuracyRun(int alignedHits, int minimumHits, double thresholdDegrees) {
        return alignedHits >= minimumHits && Double.isFinite(thresholdDegrees)
                && thresholdDegrees > 0.0 && thresholdDegrees <= 3.0;
    }
}
