package com.apexac.alert;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AlertRateLimiterTest {
    @Test
    void appliesCooldownEvenWhenMonotonicClockStartsAtZero() {
        AlertRateLimiter limiter = new AlertRateLimiter();
        UUID player = UUID.randomUUID();
        assertTrue(limiter.allow(player, 0L, 750L, 6));
        assertFalse(limiter.allow(player, 500_000_000L, 750L, 6));
        assertTrue(limiter.allow(player, 750_000_000L, 750L, 6));
    }

    @Test
    void capsAlertsPerPlayerWithinOneMinute() {
        AlertRateLimiter limiter = new AlertRateLimiter();
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 6; i++) {
            assertTrue(limiter.allow(player, i * 1_000_000_000L, 0L, 6));
        }
        assertFalse(limiter.allow(player, 7_000_000_000L, 0L, 6));
        assertTrue(limiter.allow(player, 66_000_000_000L, 0L, 6));
    }

    @Test
    void keepsPlayersIndependentAndSupportsCleanup() {
        AlertRateLimiter limiter = new AlertRateLimiter();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertTrue(limiter.allow(first, 1L, 10_000L, 1));
        assertTrue(limiter.allow(second, 1L, 10_000L, 1));
        assertFalse(limiter.allow(first, 2L, 10_000L, 1));
        limiter.remove(first);
        assertTrue(limiter.allow(first, 3L, 10_000L, 1));
    }

    @Test
    void appliesGlobalCapAcrossDifferentPlayers() {
        AlertRateLimiter limiter = new AlertRateLimiter();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertTrue(limiter.allow(first, 1_000_000_000L, 0L, 60, 0L, 1));
        assertFalse(limiter.allow(second, 2_000_000_000L, 0L, 60, 0L, 1));
        assertTrue(limiter.allow(second, 61_000_000_000L, 0L, 60, 0L, 1));
    }

    @Test
    void globalDenialDoesNotConsumeAnotherPlayersCooldown() {
        AlertRateLimiter limiter = new AlertRateLimiter();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertTrue(limiter.allow(first, 1_000_000_000L, 5_000L, 60, 10_000L, 60));
        assertFalse(limiter.allow(second, 2_000_000_000L, 5_000L, 60, 10_000L, 60));
        assertTrue(limiter.allow(second, 11_000_000_000L, 5_000L, 60, 10_000L, 60));
    }

    @Test
    void boundsTrackedPlayerWindows() {
        AlertRateLimiter limiter = new AlertRateLimiter();
        for (int i = 0; i < 2_100; i++) {
            assertTrue(limiter.allow(new UUID(0L, i + 1L), i + 1L, 0L, 6));
        }
        assertEquals(2_048, limiter.trackedPlayerCount());
    }
}
