package com.apexac.integration;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CultFlagBridgeSupportTest {
    @Test
    void stableKeyIsNamespacedAndNormalized() {
        assertEquals("cultac.combat.reach", CultFlagBridgeSupport.stableCheckId("Combat.Reach", "Reach"));
    }

    @Test
    void displayNameIsUsedWhenStableKeyIsMissing() {
        assertEquals("cultac.auto-clicker", CultFlagBridgeSupport.stableCheckId("", "Auto Clicker"));
    }

    @Test
    void repeatedFlagsAreThrottledPerPlayerAndCheck() {
        Map<String, Long> seen = new LinkedHashMap<>();
        String key = "player:cultac.combat.reach";
        assertTrue(CultFlagBridgeSupport.admit(seen, key, 10L));
        assertFalse(CultFlagBridgeSupport.admit(seen, key, 10L + 1_000_000_000L));
        assertTrue(CultFlagBridgeSupport.admit(seen, key, 10L + 2_000_000_000L));
    }

    @Test
    void staleEntriesCanBePrunedToKeepStateBounded() {
        Map<String, Long> seen = new LinkedHashMap<>();
        seen.put("old", 1L);
        seen.put("fresh", 30_000_000_000L);
        CultFlagBridgeSupport.pruneStale(seen, 70_000_000_001L);
        assertFalse(seen.containsKey("old"));
        assertTrue(seen.containsKey("fresh"));
    }
}
