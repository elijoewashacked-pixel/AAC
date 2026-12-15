package com.apexac.check.impl;

/** Fixed-size server-tick displacement window. Missing ticks are represented as zero travel. */
final class TickDistanceWindow {
    private final double[] distances;
    private int writeIndex;
    private int size;
    private long activeTick = Long.MIN_VALUE;
    private double activeDistance;

    TickDistanceWindow(int capacity) {
        distances = new double[Math.max(4, Math.min(80, capacity))];
    }

    boolean record(long tick, double distance) {
        if (tick < 0L || !Double.isFinite(distance) || distance < 0.0) return false;
        if (activeTick == Long.MIN_VALUE) {
            activeTick = tick;
            activeDistance = distance;
            return false;
        }
        if (tick < activeTick) {
            clear();
            activeTick = tick;
            activeDistance = distance;
            return false;
        }
        if (tick == activeTick) {
            activeDistance += distance;
            return false;
        }

        long gap = tick - activeTick;
        if (gap > distances.length + 1L) {
            clear();
        } else {
            append(activeDistance);
            for (long skipped = 1L; skipped < gap; skipped++) append(0.0);
        }
        activeTick = tick;
        activeDistance = distance;
        return size == distances.length;
    }

    double averagePerTick() {
        if (size == 0) return 0.0;
        double total = 0.0;
        for (double distance : distances) total += distance;
        return total / size;
    }

    int size() { return size; }

    void clear() {
        java.util.Arrays.fill(distances, 0.0);
        writeIndex = size = 0;
        activeTick = Long.MIN_VALUE;
        activeDistance = 0.0;
    }

    private void append(double distance) {
        distances[writeIndex] = distance;
        writeIndex = (writeIndex + 1) % distances.length;
        if (size < distances.length) size++;
    }
}
