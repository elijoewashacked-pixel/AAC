package com.apexac.movement;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import com.apexac.packet.MovementInputState;

/**
 * Immutable pair of observed movement states plus explicit prediction-quality metadata.
 *
 * <p>This is an input contract for the future simulator, not a prediction result.
 * A frame with any uncertainty reason is ineligible for movement enforcement.</p>
 */
public record MovementFrame(
        UUID playerId,
        long serverTick,
        MovementStateSnapshot previous,
        MovementStateSnapshot current,
        double deltaX,
        double deltaY,
        double deltaZ,
        double deltaYaw,
        double deltaPitch,
        long firstPacketSequence,
        long lastPacketSequence,
        MovementInputState input,
        Set<Uncertainty> uncertainties
) {
    public enum Uncertainty {
        FIRST_SAMPLE,
        WORLD_CHANGED,
        TELEPORT_RECENT,
        EXTERNAL_IMPULSE_RECENT,
        SPECIAL_MOVEMENT_MODE,
        CLIENT_INPUT_NOT_CAPTURED,
        COLLISION_WORLD_NOT_CAPTURED,
        PACKET_HISTORY_GAP,
        CLIENT_GROUND_FLAG_UNTRUSTED,
        NON_MONOTONIC_TICK,
        INVALID_COORDINATES
    }

    public MovementFrame {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(current, "current");
        input = input == null ? MovementInputState.UNKNOWN : input;
        EnumSet<Uncertainty> copy = uncertainties == null || uncertainties.isEmpty()
                ? EnumSet.noneOf(Uncertainty.class)
                : EnumSet.copyOf(uncertainties);
        uncertainties = Collections.unmodifiableSet(copy);
        if (firstPacketSequence < 0 || lastPacketSequence < 0) {
            throw new IllegalArgumentException("Packet sequences cannot be negative");
        }
    }

    /** True only when the frame is complete enough for a future predictor to consider. */
    public boolean isPredictionEligible() {
        return previous != null
                && uncertainties.isEmpty()
                && Double.isFinite(deltaX)
                && Double.isFinite(deltaY)
                && Double.isFinite(deltaZ);
    }

    /** Enforced separately from prediction eligibility so review-only frames remain useful. */
    public boolean isEnforcementEligible() {
        return false;
    }

    public static MovementFrame observe(UUID playerId,
                                        MovementStateSnapshot previous,
                                        MovementStateSnapshot current,
                                        long firstPacketSequence,
                                        long lastPacketSequence,
                                        boolean packetHistoryGap) {
        return observe(playerId, previous, current, firstPacketSequence, lastPacketSequence,
                MovementInputState.UNKNOWN, packetHistoryGap);
    }

    public static MovementFrame observe(UUID playerId,
                                        MovementStateSnapshot previous,
                                        MovementStateSnapshot current,
                                        long firstPacketSequence,
                                        long lastPacketSequence,
                                        MovementInputState input,
                                        boolean packetHistoryGap) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(current, "current");
        EnumSet<Uncertainty> reasons = EnumSet.noneOf(Uncertainty.class);
        MovementInputState safeInput = input == null ? MovementInputState.UNKNOWN : input;

        if (previous == null) {
            reasons.add(Uncertainty.FIRST_SAMPLE);
        } else {
            if (!previous.worldId().equals(current.worldId())) reasons.add(Uncertainty.WORLD_CHANGED);
            if (current.serverTick() <= previous.serverTick()) reasons.add(Uncertainty.NON_MONOTONIC_TICK);
        }

        if (current.recentTeleport()) reasons.add(Uncertainty.TELEPORT_RECENT);
        if (current.recentImpulse()) reasons.add(Uncertainty.EXTERNAL_IMPULSE_RECENT);
        if (current.riding() || current.gliding() || current.swimming() || current.inWater()
                || current.inLava() || current.inPowderedSnow() || current.climbing()
                || current.riptiding() || current.flying()) {
            reasons.add(Uncertainty.SPECIAL_MOVEMENT_MODE);
        }

        // Input packets carry button states and remain effective until the next update.
        // Frames before the first decoded input packet remain prediction-ineligible.
        if (!safeInput.isKnown()) reasons.add(Uncertainty.CLIENT_INPUT_NOT_CAPTURED);
        // No per-player, packet-ordered block-state replica exists yet.
        reasons.add(Uncertainty.COLLISION_WORLD_NOT_CAPTURED);
        // Player.isOnGround is client-controlled and cannot establish collision support.
        reasons.add(Uncertainty.CLIENT_GROUND_FLAG_UNTRUSTED);
        if (packetHistoryGap) reasons.add(Uncertainty.PACKET_HISTORY_GAP);

        double dx = previous == null ? 0.0 : current.x() - previous.x();
        double dy = previous == null ? 0.0 : current.y() - previous.y();
        double dz = previous == null ? 0.0 : current.z() - previous.z();
        double dyaw = previous == null ? 0.0 : wrapDegrees(current.yaw() - previous.yaw());
        double dpitch = previous == null ? 0.0 : current.pitch() - previous.pitch();

        if (!Double.isFinite(current.x()) || !Double.isFinite(current.y()) || !Double.isFinite(current.z())
                || !Double.isFinite(dx) || !Double.isFinite(dy) || !Double.isFinite(dz)) {
            reasons.add(Uncertainty.INVALID_COORDINATES);
        }

        return new MovementFrame(playerId, current.serverTick(), previous, current,
                dx, dy, dz, dyaw, dpitch, firstPacketSequence, lastPacketSequence, safeInput, reasons);
    }

    private static double wrapDegrees(double degrees) {
        double wrapped = degrees % 360.0;
        if (wrapped >= 180.0) wrapped -= 360.0;
        if (wrapped < -180.0) wrapped += 360.0;
        return wrapped;
    }
}
