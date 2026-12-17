package com.apexac.alert;

import com.apexac.assistant.FlagReviewEngine;
import com.apexac.violation.CheckSignal;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StaffAlertComponentsTest {
    @Test
    void buildsReadableReviewedAlertWithSafeEvidenceAction() {
        UUID playerId = UUID.randomUUID();
        CheckSignal signal = new CheckSignal(playerId, "reach", "Reach", "COMBAT",
                120L, System.currentTimeMillis(), 0.82, 1.25, "distance=4.2");
        FlagReviewEngine.ReviewResult review = new FlagReviewEngine.ReviewResult(
                FlagReviewEngine.Verdict.LIKELY_GENUINE, 76, 6, 3, 2, 6, 0,
                List.of("reach", "wallhit", "invalidinteract"),
                List.of("Repeated observations across separate behavior groups."));

        BaseComponent[] message = StaffAlertComponents.build("TestPlayer", signal, review,
                4.5, 42, 19.8, true, true);
        String plain = TextComponent.toLegacyText(message);

        assertTrue(plain.contains("STAFF REVIEW"));
        assertTrue(plain.contains("CORROBORATED SIGNALS"));
        assertTrue(plain.contains("Possible behavior:"));
        assertTrue(plain.contains("Evidence support:"));
        assertTrue(plain.contains("TestPlayer"));
        assertTrue(plain.contains("OPEN PLAYER EVIDENCE"));
        assertTrue(plain.contains("76/100"));
        // Detailed observation text is attached to the hover payload, not the visible line.
        assertTrue(findClick(message, ClickEvent.Action.RUN_COMMAND)
                .getValue().equals("/apexac evidence TestPlayer"));
        assertNotNull(findHover(message));
    }

    @Test
    void omitsInteractiveActionWhenDisabledOrPlayerNameIsNotAValidMinecraftName() {
        CheckSignal signal = new CheckSignal(UUID.randomUUID(), "fly", "Fly", "MOVEMENT",
                12L, System.currentTimeMillis(), 0.7, 1.0, "airborne");
        FlagReviewEngine.ReviewResult review = new FlagReviewEngine.ReviewResult(
                FlagReviewEngine.Verdict.INCONCLUSIVE, 28, 1, 1, 1, 1, 0,
                List.of("fly"), List.of("More evidence is needed."));

        BaseComponent[] disabled = StaffAlertComponents.build("Player", signal, review,
                1.0, -1, -1.0, false, false);
        BaseComponent[] invalidName = StaffAlertComponents.build("Player name", signal, review,
                1.0, -1, -1.0, true, true);

        assertFalse(TextComponent.toLegacyText(disabled).contains("VIEW EVIDENCE"));
        assertNull(findClick(disabled, ClickEvent.Action.RUN_COMMAND));
        assertNull(findClick(invalidName, ClickEvent.Action.RUN_COMMAND));
        assertNull(findHover(disabled));
        assertTrue(TextComponent.toLegacyText(invalidName).contains("INCONCLUSIVE"));
        assertTrue(TextComponent.toLegacyText(invalidName).contains("STAFF REVIEW"));
    }

    private static ClickEvent findClick(BaseComponent[] components, ClickEvent.Action action) {
        if (components == null) return null;
        for (BaseComponent component : components) {
            if (component.getClickEvent() != null && component.getClickEvent().getAction() == action) {
                return component.getClickEvent();
            }
            ClickEvent nested = findClick(component.getExtra() == null ? null
                    : component.getExtra().toArray(BaseComponent[]::new), action);
            if (nested != null) return nested;
        }
        return null;
    }

    private static HoverEvent findHover(BaseComponent[] components) {
        if (components == null) return null;
        for (BaseComponent component : components) {
            if (component.getHoverEvent() != null) return component.getHoverEvent();
            HoverEvent nested = findHover(component.getExtra() == null ? null
                    : component.getExtra().toArray(BaseComponent[]::new));
            if (nested != null) return nested;
        }
        return null;
    }
}
