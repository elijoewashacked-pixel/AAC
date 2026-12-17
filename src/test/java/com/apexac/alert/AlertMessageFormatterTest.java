package com.apexac.alert;

import com.apexac.violation.CheckSignal;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;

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

    @Test
    void staffAlertUsesConfigurableVyxacStyleLineAndHoverEvidence() {
        BaseComponent[] components = AlertMessageFormatter.staffComponent(
                "Tester", signal("reach", "Reach"), null, 4.5, 72, 19.8,
                "&8[&bAPEX&8] &f%player% &7failed &b%check% &8(%info%) &7[&c%vl% VL&7]",
                true, true, false);
        TextComponent root = (TextComponent) components[0];
        String plain = root.toPlainText();
        assertTrue(plain.contains("Tester"));
        assertTrue(plain.contains("Reach"));
        assertTrue(plain.contains("4.5 VL"));
        assertNotNull(root.getHoverEvent());
        assertTrue(root.getExtra().stream().anyMatch(extra -> extra.toPlainText().contains("Evidence")));
        assertFalse(plain.contains("Teleport"));
        assertFalse(plain.contains("Punish"));
    }

    @Test
    void staffAlertTeleportButtonIsOnlyAddedWhenPermissionAllowsIt() {
        TextComponent root = (TextComponent) AlertMessageFormatter.staffComponent(
                "Tester", signal("reach", "Reach"), null, 2.0, 40, 20.0,
                null, false, true, true)[0];
        assertTrue(root.toPlainText().contains("Evidence"));
        assertTrue(root.toPlainText().contains("Teleport"));
        assertTrue(root.getExtra().stream().anyMatch(extra ->
                extra.getClickEvent() != null && extra.getClickEvent().getValue().equals("/minecraft:tp Tester")));
    }

    @Test
    void staffAlertIncludesPingTpsAndReviewStatusPlaceholders() {
        TextComponent root = (TextComponent) AlertMessageFormatter.staffComponent(
                "Tester", signal("reach", "Reach"), null, 3.5, 72, 19.8,
                "&8[&bAPEX&8] %player% %check% %vl% %ping% ping %tps% TPS %status%",
                false, false, false)[0];
        String plain = root.toPlainText();
        assertTrue(plain.contains("Tester"));
        assertTrue(plain.contains("Reach"));
        assertTrue(plain.contains("3.5"));
        assertTrue(plain.contains("72 ping"));
        assertTrue(plain.contains("19.8 TPS"));
        assertTrue(plain.contains("UNREVIEWED"));
    }

    private static CheckSignal signal(String id, String name) {
        return new CheckSignal(UUID.randomUUID(), id, name, "COMBAT", 10,
                System.currentTimeMillis(), 0.7, 0.5, "technical detail");
    }
}
