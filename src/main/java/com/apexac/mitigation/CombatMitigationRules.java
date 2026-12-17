package com.apexac.mitigation;

/**
 * Conservative hard-reach enforcement gate. This deliberately sits far beyond the
 * review threshold: only a direct PvP hit that is implausibly outside the configured
 * interaction range may be cancelled, and uncertain contexts always fail open.
 */
public final class CombatMitigationRules {
    private CombatMitigationRules() { }

    public static boolean shouldCancelReach(boolean enabled,
                                            boolean directPlayerAttack,
                                            boolean eligibleGameModes,
                                            boolean exempt,
                                            boolean stableServer,
                                            boolean stableNetwork,
                                            boolean safeMovementContext,
                                            double measuredDistance,
                                            double maximumAllowedDistance) {
        return enabled
                && directPlayerAttack
                && eligibleGameModes
                && !exempt
                && stableServer
                && stableNetwork
                && safeMovementContext
                && Double.isFinite(measuredDistance)
                && Double.isFinite(maximumAllowedDistance)
                && measuredDistance >= 0.0
                && maximumAllowedDistance > 0.0
                && measuredDistance > maximumAllowedDistance;
    }
}
