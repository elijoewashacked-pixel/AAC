package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MultiTargetBurstWindowTest {
    @Test
    void countsDistinctTargetsOnlyWithinTwoTickWindow() {
        MultiTargetBurstWindow window = new MultiTargetBurstWindow();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        assertEquals(1, window.record(10L, a));
        assertEquals(1, window.record(10L, a));
        assertEquals(2, window.record(11L, b));
        assertEquals(3, window.record(11L, c));
        assertEquals(1, window.record(12L, UUID.randomUUID()));
    }

    @Test
    void outOfOrderTickResetsWindowInsteadOfCombiningOldTargets() {
        MultiTargetBurstWindow window = new MultiTargetBurstWindow();
        window.record(100L, UUID.randomUUID());
        assertEquals(1, window.record(99L, UUID.randomUUID()));
    }
}
