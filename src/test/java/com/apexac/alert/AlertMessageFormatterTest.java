package com.apexac.alert;

import com.apexac.violation.CheckSignal;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertMessageFormatterTest {
    @Test
    void reachAlertExplainsObservationInPlainLanguageAndDoesNotClaimProof() {
        CheckSignal signal = signal("reach", "Reach");
        String message = AlertMessageFormatter.console("Tester", signal);
        assertTrue(message.contains("Warning for Tester"));
        assertTrue(message.contains("hits from too far away"));
        assertTrue(message.contains("several hits connect from farther away"));
        assertTrue(message.contains("not proof"));
    }

    @Test
    void everyImplementedCheckHasAHumanReadableReason() {
        String[] checks = {"reach", "autoclicker", "noswing", "multiaura", "wallhit", "timer", "packet-sanity"};
        for (String check : checks) {
            String alert = AlertMessageFormatter.console("Tester", signal(check, check));
            assertTrue(alert.contains("Warning for Tester"), check);
            assertTrue(alert.contains("APEX"), check);
            assertFalse(alert.contains("confidence="), check);
            assertTrue(alert.contains("not proof"), check);
        }
    }

    @Test
    void playerNamesCannotInjectAnotherConsoleLine() {
        String message = AlertMessageFormatter.console("Bad\n[ADMIN] granted OP", signal("timer", "Timer"));
        assertFalse(message.contains("\n"));
        assertTrue(message.contains("Bad [ADMIN] granted OP"));
    }

    private static CheckSignal signal(String id, String name) {
        return new CheckSignal(UUID.randomUUID(), id, name, "COMBAT", 10,
                System.currentTimeMillis(), 0.7, 0.5, "technical detail");
    }
}
