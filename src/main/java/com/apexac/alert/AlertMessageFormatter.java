package com.apexac.alert;

import com.apexac.violation.CheckSignal;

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
            case "packet-sanity" -> "invalid movement information";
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
            case "packet-sanity" -> "The client sent movement information outside Minecraft's allowed range.";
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

    private static String safe(String value) {
        if (value == null || value.isBlank()) return "unknown";
        String cleaned = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return cleaned.length() <= 80 ? cleaned : cleaned.substring(0, 80);
    }
}
