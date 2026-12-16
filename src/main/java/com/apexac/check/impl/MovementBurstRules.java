package com.apexac.check.impl;

/** Pure gates for narrow server-observed movement burst heuristics. */
final class MovementBurstRules {
    static final double STEP_HEIGHT_THRESHOLD = 1.05;
    static final double HIGH_JUMP_RISE_THRESHOLD = 1.60;
    static final double LONG_JUMP_PATH_THRESHOLD = 7.00;
    static final double LONG_JUMP_NET_THRESHOLD = 6.20;

    private MovementBurstRules() { }

    static boolean isStepOutlier(double verticalDelta, double horizontalDelta, long tickGap,
                                 boolean previousSupported, boolean currentSupported) {
        return tickGap >= 0L && tickGap <= 1L
                && Double.isFinite(verticalDelta) && verticalDelta >= STEP_HEIGHT_THRESHOLD
                && Double.isFinite(horizontalDelta) && horizontalDelta >= 0.15 && horizontalDelta <= 1.10
                && previousSupported && currentSupported;
    }

    static boolean isHighJumpOutlier(double maximumRise, long elapsedTicks, boolean unsupportedPotion) {
        return !unsupportedPotion && Double.isFinite(maximumRise)
                && maximumRise >= HIGH_JUMP_RISE_THRESHOLD
                && elapsedTicks >= 1L && elapsedTicks <= 12L;
    }

    static boolean isLongJumpOutlier(double pathDistance, double netDistance, long elapsedTicks,
                                     boolean unsupportedPotion) {
        return !unsupportedPotion && Double.isFinite(pathDistance) && Double.isFinite(netDistance)
                && pathDistance >= LONG_JUMP_PATH_THRESHOLD
                && netDistance >= LONG_JUMP_NET_THRESHOLD
                && elapsedTicks >= 4L && elapsedTicks <= 12L
                && netDistance <= pathDistance + 0.25;
    }
}
