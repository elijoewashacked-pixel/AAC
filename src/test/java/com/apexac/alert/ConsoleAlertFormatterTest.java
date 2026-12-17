package com.apexac.alert;

import com.apexac.violation.CheckSignal;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleAlertFormatterTest {
    @Test
    void formatsSearchablePlainTextWithDetectionFields() {
        UUID player = UUID.randomUUID();
        CheckSignal signal = new CheckSignal(player, "reach", "Reach", "COMBAT",
                120L, System.currentTimeMillis(), 0.95, 1.25, "distance=3.4");
        String line = ConsoleAlertFormatter.formatDetection("TestPlayer", signal, 2.5,
                42, 19.8, true, true);
        assertTrue(line.startsWith("[APEX AC] DETECTION player=TestPlayer"));
        assertTrue(line.contains("uuid=" + player));
        assertTrue(line.contains("check=reach"));
        assertTrue(line.contains("confidence=0.95"));
        assertTrue(line.contains("+VL=1.25"));
        assertTrue(line.contains("VL=2.50"));
        assertTrue(line.contains("ping=42ms"));
        assertTrue(line.contains("tps=19.8"));
        assertTrue(line.contains("tick=120"));
    }

    @Test
    void producesExactlyOneLineForDetails() {
        CheckSignal signal = new CheckSignal(UUID.randomUUID(), "timer", "Timer", "MOVEMENT",
                1L, System.currentTimeMillis(), 0.8, 1.0, "first\nsecond\tthird");
        String line = ConsoleAlertFormatter.formatDetection("Player", signal, 1.0,
                -1, 20.0, true, true);
        assertFalse(line.contains("\n"));
        assertFalse(line.contains("\r"));
        assertTrue(line.contains("detail=\"first second third\""));
        assertTrue(line.contains("ping=unknown"));
    }

    @Test
    void reviewLineReportsActualStaffDeliveryOutcomeAndReason() {
        CheckSignal signal = new CheckSignal(UUID.randomUUID(), "reach", "Reach", "COMBAT",
                42L, System.currentTimeMillis(), 0.8, 1.0, "distance=5.2");

        String notSent = ConsoleAlertFormatter.formatReview("Player", signal, null,
                false, "NO_AUTHORIZED_STAFF_ONLINE", 0);
        assertTrue(notSent.contains("staff_broadcast=NOT_SENT"));
        assertTrue(notSent.contains("staff_reason=NO_AUTHORIZED_STAFF_ONLINE"));
        assertTrue(notSent.contains("staff_recipients=0"));

        String delivered = ConsoleAlertFormatter.formatReview("Player", signal, null,
                true, "SENT_TO_ONLINE_RECIPIENTS", 2);
        assertTrue(delivered.contains("staff_broadcast=SENT"));
        assertTrue(delivered.contains("staff_reason=SENT_TO_ONLINE_RECIPIENTS"));
        assertTrue(delivered.contains("staff_recipients=2"));
    }

    @Test
    void testLineIsEasyToRecognize() {
        assertTrue(ConsoleAlertFormatter.formatTest().contains("ALERT_TEST"));
    }
}
