package com.apexac.check.impl;

/** Pure thresholds for the packet discontinuity review detector. */
final class BlinkRules {
    private BlinkRules() { }
    static boolean isOutlier(double distance, long packetGapNanos) {
        return Double.isFinite(distance) && distance >= 2.75
                && packetGapNanos >= 20_000_000L && packetGapNanos <= 350_000_000L;
    }
}
