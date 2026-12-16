package com.apexac.check.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JesusRulesTest {
    @Test
    void acceptsOnlyBoundedHorizontalBobbing() {
        assertTrue(JesusRules.isBobbingSurfaceSample(0.20, 0.08));
        assertTrue(JesusRules.isBobbingSurfaceSample(0.05, -0.06));
        assertFalse(JesusRules.isBobbingSurfaceSample(0.04, 0.08));
        assertFalse(JesusRules.isBobbingSurfaceSample(0.30, 0.02));
        assertFalse(JesusRules.isBobbingSurfaceSample(0.30, 0.19));
        assertFalse(JesusRules.isBobbingSurfaceSample(Double.NaN, 0.08));
    }
}
