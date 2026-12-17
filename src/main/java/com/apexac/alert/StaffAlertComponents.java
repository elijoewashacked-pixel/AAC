package com.apexac.alert;

import com.apexac.assistant.FlagReviewEngine;
import com.apexac.violation.CheckSignal;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Content;
import net.md_5.bungee.api.chat.hover.content.Text;

import java.util.Locale;

/**
 * Rich, compact staff alerts inspired by VyxAC's hover-and-action presentation.
 * APEX exposes only the existing evidence-inspection command; it does not advertise
 * punish/kick/teleport actions that are not implemented in this project.
 */
public final class StaffAlertComponents {
    private StaffAlertComponents() { }

    public static BaseComponent[] build(String playerName, CheckSignal signal,
                                        FlagReviewEngine.ReviewResult review,
                                        double violationTotal, int ping, double tps,
                                        boolean hoverEnabled, boolean inspectActionEnabled) {
        String safePlayer = safe(playerName, 32);
        boolean corroborated = review != null
                && review.verdict() == FlagReviewEngine.Verdict.LIKELY_GENUINE;
        String status = corroborated ? "§aCORROBORATED SIGNALS" : "§eINCONCLUSIVE — CHECK MANUALLY";
        int support = review == null ? 0 : review.evidenceSupport();
        int observations = review == null ? 0 : review.signalCount();
        int checks = review == null ? 0 : review.distinctChecks();
        String reason = AlertMessageFormatter.firstReason(review);
        String checkTitle = AlertMessageFormatter.title(signal);

        TextComponent root = new TextComponent("");
        TextComponent header = legacy("§8[§dAPEX AC§8] §eSTAFF REVIEW §8» §f" + safePlayer + " §8• " + status);
        if (hoverEnabled) {
            header.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Content[]{
                    new Text("§fAPEX staff evidence review\n§7Player: §f" + safePlayer
                            + "\n§7Observed behavior: §f" + safe(checkTitle, 72)
                            + "\n§7Check: §f" + safe(signal == null ? "unknown" : signal.checkId(), 48)
                            + "\n§7Category: §f" + safe(signal == null ? "unknown" : signal.category(), 24)
                            + "\n§7Observation: §f" + safe(signal == null ? "" : signal.detail(), 180)
                            + "\n§7Review support: §f" + support + "/100"
                            + "\n§7Signals / checks: §f" + observations + " / " + checks
                            + "\n§8Support is not a probability or proof of cheating.")
            }));
        }
        root.addExtra(header);
        append(root, "\n§8  ├ §7Possible behavior: §f" + safe(checkTitle, 72)
                + " §8(§7" + safe(signal == null ? "unknown" : signal.category(), 24) + "§8)");
        append(root, "\n§8  ├ §7Evidence support: §f" + support + "/100"
                + " §8• §7Signals: §f" + observations + " §8• §7Checks: §f" + checks);
        append(root, "\n§8  ├ §7Ping: §f" + (ping < 0 ? "unknown" : ping + "ms")
                + " §8• §7TPS: §f" + format(tps, 1)
                + " §8• §7VL: §f" + format(violationTotal, 2));
        append(root, "\n§8  └ §7Reason: " + safe(reason, 150));
        append(root, "\n§8     §7Not proof. Review the evidence before taking action.");

        if (inspectActionEnabled && safePlayer.matches("[A-Za-z0-9_]{1,16}")) {
            TextComponent inspect = legacy("\n§8  [§bOPEN PLAYER EVIDENCE§8]");
            inspect.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                    "/apexac evidence " + safePlayer));
            inspect.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Content[]{
                    new Text("§fOpen recent recorded evidence for §b" + safePlayer)
            }));
            root.addExtra(inspect);
        }
        return new BaseComponent[]{root};
    }

    private static TextComponent legacy(String text) {
        return new TextComponent(TextComponent.fromLegacyText(text));
    }

    private static void append(TextComponent target, String text) {
        for (BaseComponent component : TextComponent.fromLegacyText(text)) {
            target.addExtra(component);
        }
    }

    private static String safe(String value, int maxLength) {
        if (value == null || value.isBlank()) return "unknown";
        String cleaned = value.replace('§', ' ')
                .replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return cleaned.length() <= maxLength ? cleaned : cleaned.substring(0, maxLength);
    }

    private static String format(double value, int decimals) {
        if (!Double.isFinite(value) || value < 0.0) return "unknown";
        return String.format(Locale.ROOT, decimals == 1 ? "%.1f" : "%.2f", value);
    }
}
