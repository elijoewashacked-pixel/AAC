package com.apexac.check.impl;

/**
 * Pure tick-sequence tracker for FastAttack. Counts consecutive accepted hits that were made
 * while the server-reported attack-cooldown power was low and that arrived in rapid succession.
 */
final class FastAttackWindow {
    static final double LOW_POWER_THRESHOLD = 0.25;
    static final long MAX_GAP_TICKS = 5L;

    private long lastTick = Long.MIN_VALUE;
    private int count;

    /** Records one accepted hit and returns the current run length of rapid low-power hits. */
    int record(long tick, double attackPower) {
        if (tick == lastTick) return count; // same-tick duplicates are not new samples
        boolean lowPower = Double.isFinite(attackPower) && attackPower >= 0.0
                && attackPower < LOW_POWER_THRESHOLD;
        if (!lowPower || tick < lastTick || lastTick == Long.MIN_VALUE
                || tick - lastTick > MAX_GAP_TICKS) {
            count = lowPower ? 1 : 0;
        } else {
            count++;
        }
        lastTick = tick;
        return count;
    }

    void reset() { count = 0; lastTick = Long.MIN_VALUE; }
}
