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


    /** Staff notice emitted only after the automatic evidence reviewer classifies the episode as not likely false-positive. */
    public static String staffReviewed(String playerName, CheckSignal signal,
                                       com.apexac.assistant.FlagReviewEngine.ReviewResult review) {
        String reason = firstReason(review);
        boolean approved = review.verdict()
                == com.apexac.assistant.FlagReviewEngine.Verdict.LIKELY_GENUINE;
        String state = approved ? "§aCORROBORATED REVIEW" : "§eNEEDS REVIEW";
        return "§5[APEX] " + state + " §ffor " + safe(playerName) + "§7: possible §e"
                + title(signal) + "§7. Evidence support " + review.evidenceSupport() + "/100 from "
                + review.signalCount() + " observations across " + review.distinctChecks()
                + " checks. " + reason + " §8Not proof; inspect evidence before action.";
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

    private static String safe(String value) {
        if (value == null || value.isBlank()) return "unknown";
        String cleaned = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return cleaned.length() <= 80 ? cleaned : cleaned.substring(0, 80);
    }
}
