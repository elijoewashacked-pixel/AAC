package com.apexac.mitigation;

/** Pure gates for the deliberately narrow block-collision correction. */
public final class MovementMitigationRules {
    private MovementMitigationRules() { }

    public static boolean shouldCorrect(boolean enabled,
                                        boolean eligibleMovementMode,
                                        boolean exempt,
                                        boolean recentlyTeleported,
                                        boolean recentExternalImpulse,
                                        boolean previousPositionCollides,
                                        boolean destinationCollides,
                                        double displacementSquared) {
        return enabled
                && eligibleMovementMode
                && !exempt
                && !recentlyTeleported
                && !recentExternalImpulse
                && !previousPositionCollides
                && destinationCollides
                && Double.isFinite(displacementSquared)
                && displacementSquared >= 0.0004
                && displacementSquared <= 2.25;
    }
}
