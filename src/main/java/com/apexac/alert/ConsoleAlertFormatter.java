package com.apexac.alert;

import com.apexac.violation.CheckSignal;

import java.util.Locale;

/** Formats detection observations as plain, searchable, single-line console messages. */
public final class ConsoleAlertFormatter {
    private ConsoleAlertFormatter() { }

    public static String formatDetection(String playerName, CheckSignal signal,
                                         double violationTotal, int ping, double tps,
                                         boolean includePing, boolean includeTps) {
        StringBuilder message = new StringBuilder(256)
                .append("[APEX AC] DETECTION player=").append(oneLine(playerName, 64))
                .append(" uuid=").append(signal.playerId())
                .append(" check=").append(oneLine(signal.checkId(), 64))
                .append(" name=\"").append(oneLine(signal.checkName(), 96)).append('\"')
                .append(" category=").append(oneLine(signal.category(), 32))
                .append(" confidence=").append(number(signal.confidence(), 2))
                .append(" +VL=").append(number(signal.violationAdded(), 2))
                .append(" VL=").append(number(violationTotal, 2));
        if (includePing) message.append(" ping=").append(ping < 0 ? "unknown" : ping + "ms");
        if (includeTps) message.append(" tps=").append(number(tps, 1));
        message.append(" tick=").append(signal.serverTick())
                .append(" detail=\"").append(oneLine(signal.detail(), 240)).append('\"');
        return message.toString();
    }

    public static String formatTest() {
        return "[APEX AC] ALERT_TEST console alert delivery is working.";
    }

    private static String number(double value, int decimals) {
        if (!Double.isFinite(value)) value = 0.0;
        return String.format(Locale.ROOT, decimals == 1 ? "%.1f" : "%.2f", value);
    }

    private static String oneLine(String value, int maxLength) {
        if (value == null) return "unknown";
        String safe = value.replace('\\', '/')
                .replace('\r', ' ').replace('\n', ' ').replace('\t', ' ')
                .replace('\u001b', ' ').trim();
        if (safe.isEmpty()) return "unknown";
        return safe.length() <= maxLength ? safe : safe.substring(0, maxLength);
    }
}
