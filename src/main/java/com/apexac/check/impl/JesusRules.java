package com.apexac.check.impl;

/** Pure gates for the water-surface bobbing variant. */
final class JesusRules {
    private JesusRules() { }

    static boolean isBobbingSurfaceSample(double horizontalDistance, double verticalDistance) {
        if (!Double.isFinite(horizontalDistance) || !Double.isFinite(verticalDistance)) return false;
        double vertical = Math.abs(verticalDistance);
        return horizontalDistance >= 0.05 && horizontalDistance <= 0.90
                && vertical > 0.02 && vertical <= 0.18;
    }
}
