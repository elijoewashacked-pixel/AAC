package com.apexac.alert;

import com.apexac.violation.CheckSignal;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Content;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.ChatColor;

import java.util.Locale;

/**
 * Plain-language alert text for staff who do not work with anti-cheat terminology.
 * Every message deliberately describes an observation rather than declaring guilt.
 */
public final class AlertMessageFormatter {
    private AlertMessageFormatter() { }

    public static String title(CheckSignal signal) {
        if (signal == null) return "unusual player activity";
        return switch (signal.checkId().toLowerCase(java.util.Locale.ROOT)) {
            case "reach" -> "hits from too far away";
            case "autoclicker" -> "very fast repeated attacks";
            case "noswing" -> "hits without a visible swing";
            case "multiaura" -> "hits on several players almost at once";
            case "wallhit" -> "hits while a solid block is in the way";
            case "timer" -> "movement updates sent too quickly";
            case "speed" -> "movement faster than the server expected";
            case "fly" -> "unusual airborne movement";
            case "packet-sanity" -> "invalid movement information";
            case "fastattack" -> "repeated attacks before the normal cooldown was ready";
            case "nofall" -> "fall-distance data reset while still falling";
            case "noslow" -> "moving quickly while using an item";
            case "waterwalk" -> "moving across the surface of water";
            case "phase" -> "repeated movement into blocked space";
            case "airjump" -> "a fresh upward jump while still airborne";
            case "spider" -> "repeated upward movement beside a wall";
            case "inventorymove" -> "movement while a container was open";
            default -> safe(signal.checkName());
        };
    }

    public static String reason(CheckSignal signal) {
        if (signal == null) return "APEX noticed an unusual pattern.";
        return switch (signal.checkId().toLowerCase(java.util.Locale.ROOT)) {
            case "reach" -> "APEX saw several hits connect from farther away than expected. Server lag and game mechanics can affect this.";
            case "autoclicker" -> "APEX saw attacks happening very quickly in an unusually steady rhythm. Input settings and network timing can affect this.";
            case "noswing" -> "APEX recorded several hits without seeing a nearby swing animation. Animation timing can vary.";
            case "multiaura" -> "APEX recorded hits against several different players within two server ticks.";
            case "wallhit" -> "APEX recorded hits while a solid block appeared to be between the two players. Partial blocks and timing can affect this.";
            case "timer" -> "APEX recorded movement updates arriving faster than expected for several seconds. Network timing can affect this.";
            case "speed" -> "APEX observed horizontal movement above its current review threshold after checking common movement effects and external impulses. This is not a full physics simulation; terrain and server conditions can affect it.";
            case "fly" -> "APEX observed an unusual sustained airborne movement pattern after checking common flight, vehicle, fluid and impulse states. This is not a full physics simulation.";
            case "packet-sanity" -> "The client sent movement information outside Minecraft's allowed range.";
            case "fastattack" -> "APEX observed repeated accepted hits while the server-reported attack cooldown was low. Weapon timing and server modifications can affect this.";
            case "nofall" -> "APEX observed fall-distance tracking reset near zero while the player appeared to still be descending over air. Event timing and plugins can affect this.";
            case "noslow" -> "APEX observed higher-than-expected movement while the player was using an item that normally slows movement. Custom items, attributes and terrain can affect this.";
            case "waterwalk" -> "APEX observed repeated level movement over a water block while the player was not swimming. Water mechanics and plugins can affect this.";
            case "phase" -> "APEX observed several consecutive destinations overlapping collision space. Corrections and unusual block collisions can affect this.";
            case "airjump" -> "APEX observed upward movement after a descending airborne phase without a tracked impulse. Untracked plugin velocity or special mechanics can affect this.";
            case "spider" -> "APEX observed repeated upward movement beside a solid wall without a ladder or climbing state. Ordinary jumps and custom movement plugins can affect this.";
            case "inventorymove" -> "APEX observed sustained directional movement while a container inventory was open. Plugin menus and external pushes can affect this.";
            default -> "APEX noticed an unusual " + safe(signal.checkName()) + " pattern.";
        };
    }

    public static String console(String playerName, CheckSignal signal) {
        return "[APEX AC] Warning for " + safe(playerName) + ": possible " + title(signal)
                + ". " + reason(signal) + " This is not proof. Check the evidence before taking action.";
    }

    public static String staff(String playerName, CheckSignal signal) {
        return "§5[APEX] §eWarning for §f" + safe(playerName) + "§7: possible §e" + title(signal)
                + "§7. " + reason(signal) + " §8This is not proof. Check the evidence before taking action.";
    }

    public static String discord(String playerName, CheckSignal signal) {
        return "[APEX AC] Warning for " + safe(playerName) + ": possible " + title(signal)
                + ". " + reason(signal) + " This is not proof. Check the evidence before taking action.";
    }


    /**
     * Builds the interactive staff alert inspired by VyxAC's compact format, hover evidence
     * panel and action buttons. APEX deliberately exposes evidence/teleport actions only;
     * it does not add one-click punishment to an unverified review signal.
     */
    public static BaseComponent[] staffComponent(String playerName, CheckSignal signal,
                                                  com.apexac.assistant.FlagReviewEngine.ReviewResult review,
                                                  double violationTotal, int ping, double tps,
                                                  String format, boolean hoverEnabled,
                                                  boolean buttonsEnabled, boolean teleportEnabled) {
        String safePlayer = safe(playerName);
        String check = safe(signal == null ? "Unknown" : signal.checkName());
        String info = title(signal);
        String line = format == null || format.isBlank()
                ? "&8[&bAPEX&8] &f%player% &7| &b%check% &8(%info%) &7[&c%vl% VL&7] &8[&7%ping% ping &8| &7%tps% TPS] &8[%status%]"
                : format;
        line = line.replace("%player%", safePlayer)
                .replace("%check%", check)
                .replace("%info%", safe(info))
                .replace("%vl%", formatNumber(violationTotal, 1))
                .replace("%ping%", ping < 0 ? "unknown" : Integer.toString(ping))
                .replace("%tps%", formatNumber(tps, 1))
                .replace("%support%", Integer.toString(review == null ? 0 : review.evidenceSupport()))
                .replace("%observations%", Integer.toString(review == null ? 0 : review.signalCount()))
                .replace("%checks%", Integer.toString(review == null ? 0 : review.distinctChecks()))
                .replace("%status%", reviewStatus(review));
        String colored = ChatColor.translateAlternateColorCodes('&', line);
        TextComponent root = new TextComponent(TextComponent.fromLegacyText(colored));

        if (hoverEnabled) {
            int support = review == null ? 0 : review.evidenceSupport();
            int observations = review == null ? 0 : review.signalCount();
            int checks = review == null ? 0 : review.distinctChecks();
            String hover = "§bAPEX AC §8| §f" + safePlayer
                    + "\n§7Check: §f" + check
                    + "\n§7Observation: §f" + safe(info)
                    + "\n§7Reason: §f" + safe(reason(signal))
                    + "\n§7Evidence support: §f" + support + "/100"
                    + " §8(" + observations + " observations, " + checks + " checks)"
                    + "\n§7Review: §f" + reviewStatus(review)
                    + "\n§7Violation level: §f" + formatNumber(violationTotal, 1)
                    + " §8| §7Ping: §f" + (ping < 0 ? "unknown" : ping + "ms")
                    + " §8| §7TPS: §f" + formatNumber(tps, 1)
                    + "\n§8This is not proof. Inspect the evidence before taking action.";
            root.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    new Content[]{new Text(hover)}));
        }

        if (buttonsEnabled) {
            root.addExtra(new TextComponent(" §8["));
            root.addExtra(button("&bEvidence", "View recent APEX evidence",
                    "/apexac evidence " + safeCommandArgument(playerName)));
            root.addExtra(new TextComponent("§8]"));
            if (teleportEnabled) {
                root.addExtra(new TextComponent(" §8["));
                root.addExtra(button("&eTeleport", "Teleport to " + safePlayer,
                        "/minecraft:tp " + safeCommandArgument(playerName)));
                root.addExtra(new TextComponent("§8]"));
            }
        }
        return new BaseComponent[]{root};
    }

    /** Same styled delivery path for /apexac alerts test, without pretending a player was flagged. */
    public static BaseComponent[] staffTestComponent(boolean hoverEnabled, boolean buttonsEnabled) {
        TextComponent root = new TextComponent(TextComponent.fromLegacyText(
                "§8[§bAPEX§8] §aAlert test successful. §7Staff notifications are reaching this account."));
        if (hoverEnabled) {
            root.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    new Content[]{new Text("§bAPEX AC §8| §7This is a delivery test. No player was flagged.")}));
        }
        if (buttonsEnabled) {
            root.addExtra(new TextComponent(" §8["));
            root.addExtra(button("&bStatus", "View APEX alert status", "/apexac alerts status"));
            root.addExtra(new TextComponent("§8]"));
        }
        return new BaseComponent[]{root};
    }

    private static TextComponent button(String label, String hover, String command) {
        TextComponent component = new TextComponent(TextComponent.fromLegacyText(
                ChatColor.translateAlternateColorCodes('&', label)));
        component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new Content[]{new Text(ChatColor.translateAlternateColorCodes('&', hover))}));
        component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return component;
    }

    private static String safeCommandArgument(String value) {
        String safe = safe(value).replaceAll("[^A-Za-z0-9_.-]", "");
        return safe.isBlank() ? "unknown" : safe;
    }

    private static String formatNumber(double value, int decimals) {
        if (!Double.isFinite(value)) value = 0.0;
        return String.format(Locale.ROOT, decimals == 1 ? "%.1f" : "%.2f", value);
    }

    /** Staff alert emitted only after the automatic evidence reviewer approves the episode. */
    public static String staffReviewed(String playerName, CheckSignal signal,
                                       com.apexac.assistant.FlagReviewEngine.ReviewResult review) {
        String reason = firstReason(review);
        return "§5[APEX] §aReviewed flag for §f" + safe(playerName) + "§7: possible §e"
                + title(signal) + "§7. Evidence support " + review.evidenceSupport() + "/100 from "
                + review.signalCount() + " observations across " + review.distinctChecks()
                + " checks. " + reason + " §8This is not proof; staff should inspect the evidence.";
    }

    public static String discordReviewed(String playerName, CheckSignal signal,
                                         com.apexac.assistant.FlagReviewEngine.ReviewResult review) {
        return "[APEX AC] Reviewed flag for " + safe(playerName) + ": possible " + title(signal)
                + ". Evidence support " + review.evidenceSupport() + "/100 from "
                + review.signalCount() + " observations across " + review.distinctChecks()
                + " checks. " + firstReason(review)
                + " This is not proof; staff should inspect the evidence.";
    }

    public static String firstReason(com.apexac.assistant.FlagReviewEngine.ReviewResult review) {
        if (review == null || review.reasons().isEmpty()) return "The evidence reviewer approved this pattern.";
        String reason = review.reasons().get(0);
        reason = reason.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return reason.length() <= 160 ? reason : reason.substring(0, 160);
    }

    private static String reviewStatus(com.apexac.assistant.FlagReviewEngine.ReviewResult review) {
        if (review == null || review.verdict() == null) return "UNREVIEWED";
        return review.verdict().name().replace('_', ' ');
    }

    private static String safe(String value) {
        if (value == null || value.isBlank()) return "unknown";
        String cleaned = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return cleaned.length() <= 80 ? cleaned : cleaned.substring(0, 80);
    }
}
