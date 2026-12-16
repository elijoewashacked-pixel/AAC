package com.apexac.packet;

/** Latest decoded client movement buttons. Values persist until the next input packet. */
public record MovementInputState(
        long sequence,
        long timestampNanos,
        boolean forward,
        boolean backward,
        boolean left,
        boolean right,
        boolean jump,
        boolean sneak,
        boolean sprint
) {
    public static final MovementInputState UNKNOWN =
            new MovementInputState(0L, 0L, false, false, false, false, false, false, false);

    public boolean isKnown() {
        return sequence > 0L;
    }

    public double forwardAxis() {
        return (forward ? 1.0 : 0.0) - (backward ? 1.0 : 0.0);
    }

    public double strafeAxis() {
        return (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
    }
}
