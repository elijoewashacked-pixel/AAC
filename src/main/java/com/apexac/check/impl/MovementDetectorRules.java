package com.apexac.check.impl;

/**
 * Deterministic predicates shared by additional movement review checks.
 * These rules intentionally emit review evidence only; they are not physics proofs.
 */
final class MovementDetectorRules {
    private MovementDetectorRules() { }

    static boolean isMidairLaunch(boolean descendingWasObserved,
                                  double currentVelocityY,
                                  double verticalDelta,
                                  boolean bothSamplesOverAir,
                                  boolean externalImpulse,
                                  boolean validTickSequence) {
        return descendingWasObserved
                && Double.isFinite(currentVelocityY) && currentVelocityY >= 0.25
                && Double.isFinite(verticalDelta) && verticalDelta >= 0.025
                && bothSamplesOverAir
                && !externalImpulse
                && validTickSequence;
    }

    static boolean isWallClimbSample(double verticalDelta,
                                     double horizontalDelta,
                                     boolean wallAtBodyHeight,
                                     boolean airborne,
                                     boolean excludedContext) {
        return Double.isFinite(verticalDelta) && verticalDelta >= 0.025 && verticalDelta <= 0.65
                && Double.isFinite(horizontalDelta) && horizontalDelta >= 0.005 && horizontalDelta <= 0.65
                && wallAtBodyHeight && airborne && !excludedContext;
    }

    static boolean isSustainedWallClimb(int consecutiveTicks, double verticalRise,
                                        double horizontalTravel) {
        return consecutiveTicks >= 8
                && Double.isFinite(verticalRise) && verticalRise >= 0.95
                && Double.isFinite(horizontalTravel) && horizontalTravel >= 0.15
                && horizontalTravel <= 3.0;
    }

    static boolean isContainerInventory(String inventoryType) {
        if (inventoryType == null || inventoryType.isBlank()) return false;
        return switch (inventoryType.toUpperCase(java.util.Locale.ROOT)) {
            case "CRAFTING", "PLAYER", "CREATIVE", "UNKNOWN" -> false;
            default -> true;
        };
    }

    static boolean isSustainedInventoryMovement(int movingTicks, double netDistance,
                                                double pathDistance) {
        if (movingTicks < 8 || !Double.isFinite(netDistance) || !Double.isFinite(pathDistance)
                || netDistance < 0.0 || pathDistance < netDistance || pathDistance <= 0.0) return false;
        return netDistance >= 1.05 && netDistance / pathDistance >= 0.82;
    }

    static boolean isAirMaterial(String materialName) {
        return "AIR".equals(materialName) || "CAVE_AIR".equals(materialName)
                || "VOID_AIR".equals(materialName);
    }

    static boolean isFallDistanceCollapse(double maxFallDistance, double currentFallDistance) {
        return Double.isFinite(maxFallDistance) && maxFallDistance >= 5.0
                && Double.isFinite(currentFallDistance) && currentFallDistance >= 0.0
                && currentFallDistance <= 0.5;
    }

    static boolean isNoSlowMovement(int ticks, double horizontalTravel) {
        return ticks >= 10 && Double.isFinite(horizontalTravel)
                && horizontalTravel / ticks >= 0.15;
    }
}
