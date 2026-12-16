package com.apexac.check.impl;

/** Pure gate for weak impulse-response review evidence. */
final class ImpulseResponseRules {
    private ImpulseResponseRules() { }

    static boolean shouldReport(double horizontalImpulse, double horizontalDisplacement,
                                long elapsedTicks, boolean clearLane) {
        return clearLane
                && Double.isFinite(horizontalImpulse) && horizontalImpulse >= 0.42
                && Double.isFinite(horizontalDisplacement) && horizontalDisplacement >= 0.0
                && horizontalDisplacement <= 0.12
                && elapsedTicks >= 3L && elapsedTicks <= 6L;
    }
}
