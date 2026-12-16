package com.apexac.check.impl;

/** Pure bounds for a candidate movement segment that crossed a full solid block. */
final class NoclipRules {
    private NoclipRules() { }

    static boolean isCandidate(double segmentLength, double distancePastBlock) {
        return Double.isFinite(segmentLength) && Double.isFinite(distancePastBlock)
                && segmentLength >= 0.65 && segmentLength <= 2.50
                && distancePastBlock >= 0.45 && distancePastBlock <= segmentLength;
    }
}
