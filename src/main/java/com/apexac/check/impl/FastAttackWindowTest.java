package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FastAttackWindowTest {
    @Test
    void rapidLowPowerHitsBuildARun() {
        FastAttackWindow w = new FastAttackWindow();
        int run = 0;
        for (int i = 0; i < 6; i++) run = w.record(100 + i * 3L, 0.1);
        assertEquals(6, run);
    }

    @Test
    void fullPowerHitResetsTheRun() {
        FastAttackWindow w = new FastAttackWindow();
        w.record(100, 0.1);
        w.record(103, 0.1);
        assertEquals(0, w.record(106, 1.0));
        assertEquals(1, w.record(109, 0.1));
    }

    @Test
    void largeGapRestartsTheRunAndSameTickIsIgnored() {
        FastAttackWindow w = new FastAttackWindow();
        w.record(100, 0.1);
        w.record(103, 0.1);
        assertEquals(2, w.record(103, 0.1));
        assertEquals(1, w.record(200, 0.1));
    }

    @Test
    void invalidPowerIsNotLowPower() {
        FastAttackWindow w = new FastAttackWindow();
        assertEquals(0, w.record(10, Double.NaN));
        assertEquals(0, w.record(12, -1.0));
    }
}
