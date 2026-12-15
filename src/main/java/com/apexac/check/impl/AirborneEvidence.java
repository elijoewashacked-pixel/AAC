package com.apexac.check.impl;

/** Pure, deterministic predicates used by FlyCheck; kept separate for fixture testing. */
final class AirborneEvidence {
    private AirborneEvidence() { }

    static boolean sustainedRise(int ticks, double riseBlocks) {
        return ticks >= 9 && Double.isFinite(riseBlocks) && riseBlocks >= 1.75;
    }

    static boolean sustainedHover(int ticks, double verticalRange, double horizontalTravel, double verticalVelocity) {
        return ticks >= 18 && Double.isFinite(verticalRange) && verticalRange >= 0.0
                && verticalRange <= 0.22 && Double.isFinite(horizontalTravel)
                && horizontalTravel >= 0.65 && Double.isFinite(verticalVelocity)
                && Math.abs(verticalVelocity) <= 0.025;
    }
}
