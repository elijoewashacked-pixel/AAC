package com.apexac.assistant;

import com.apexac.ApexAcPlugin;
import com.apexac.check.CheckManager;
import com.apexac.check.DetectionCheck;
import com.apexac.violation.CheckSignal;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Local evidence assistant. It answers from APEX runtime counters and recorded signals only.
 * It does not invent detections, make guilt decisions, or upload player data to an AI service.
 */
public final class ApexAssistant {
    private final ApexAcPlugin plugin;

    public ApexAssistant(ApexAcPlugin plugin) { this.plugin = Objects.requireNonNull(plugin, "plugin"); }

    public void answer(CommandSender sender, String question) {
        if (sender == null) return;
        String raw = question == null ? "" : question.trim();
        String q = raw.toLowerCase(Locale.ROOT);
        if (raw.isBlank() || q.equals("help")) { help(sender); return; }
        if (q.startsWith("review ")) {
            String requestedName = raw.substring("review ".length()).trim();
            if (requestedName.isBlank()) {
                sender.sendMessage(prefix() + "Usage: /apexac ai review <player>");
            } else {
                reviewPlayer(sender, requestedName);
            }
            return;
        }

        if (containsAny(q, "enabled", "running", "active checks", "check status", "which checks",
                "what can you detect", "what do you detect", "what cheats")) {
            explainChecks(sender); return;
        }
        if (containsAny(q, "mitigation", "setback", "cancel", "correction")) {
            explainMitigation(sender); return;
        }
        if (containsAny(q, "false positive", "false flag", "proof", "confidence", "is he cheating", "are they cheating")) {
            sender.sendMessage(prefix() + "I cannot confirm that someone is cheating. A flag is only a warning. Lag, server load, unusual items and game mechanics can affect observations.");
            sender.sendMessage(ChatColor.GRAY + "Review the recorded evidence and look for repeated, independent signals before taking action.");
            return;
        }

        // Prefer a named player's evidence when a question mixes their name with
        // a general observation phrase (for example, "what did you observe about Alex?").
        PlayerReference mentioned = findMentionedPlayer(q);
        if (mentioned != null) { explainPlayer(sender, mentioned.id, mentioned.name); return; }

        if (containsAny(q, "what did you observe", "what have you observed", "recent", "latest alert",
                "what happened", "observations", "what did you see", "who got flagged", "who was flagged")) {
            explainLatest(sender); return;
        }

        String checkId = findCheckId(q);
        if (checkId != null) { explainCheck(sender, checkId); return; }

        sender.sendMessage(prefix() + "I can explain what APEX recorded and which checks are running.");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai what did you observe?");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai review PlayerName");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai why was PlayerName flagged?");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai which checks are active?");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai explain reach");
    }

    private void reviewPlayer(CommandSender sender, String requestedName) {
        PlayerReference reference = findPlayerByName(requestedName);
        if (reference == null) {
            sender.sendMessage(prefix() + "I could not resolve '" + requestedName
                    + "' to an online player or a name in APEX's recent evidence.");
            sender.sendMessage(ChatColor.GRAY + "The player must be online or have recent observations in the bounded evidence feed.");
            return;
        }

        List<CheckSignal> signals = plugin.violations().getRecentSignals(reference.id, 128);
        if (signals.isEmpty()) {
            signals = plugin.violations().getRecentSignalsGlobal(256).stream()
                    .filter(signal -> reference.id.equals(signal.playerId()))
                    .limit(128)
                    .toList();
        }
        FlagReviewEngine.ReviewResult review = new FlagReviewEngine()
                .review(reference.id, signals, System.currentTimeMillis());

        sender.sendMessage(prefix() + "Evidence review for " + ChatColor.WHITE + reference.name
                + ChatColor.GRAY + ": " + verdictColor(review.verdict()) + review.verdict().display());
        sender.sendMessage(ChatColor.GRAY + "Evidence support: " + ChatColor.WHITE + review.evidenceSupport()
                + "/100" + ChatColor.DARK_GRAY + " (a review score, not a cheating probability)");
        sender.sendMessage(ChatColor.GRAY + "Recent evidence: " + review.signalCount() + " signals, "
                + review.distinctChecks() + " checks, " + review.distinctCategories() + " behavior groups.");
        FlagReviewEngine.Prediction prediction = review.prediction();
        sender.sendMessage(ChatColor.AQUA + "Pattern prediction: " + ChatColor.WHITE + prediction.trend()
                + ChatColor.GRAY + " | forecast about " + prediction.predictedNextWindowSignals()
                + " signals in the next 30s if the recent rate continues.");
        sender.sendMessage(ChatColor.DARK_GRAY + prediction.explanation()
                + " The forecast predicts signal activity, not cheating.");
        if (!review.contributingChecks().isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "Main evidence: " + ChatColor.WHITE
                    + String.join(", ", review.contributingChecks()));
        }
        for (String reason : review.reasons()) {
            sender.sendMessage(ChatColor.GRAY + "• " + reason);
        }
        sender.sendMessage(ChatColor.DARK_GRAY + "This review does not establish intent or guilt and never triggers a punishment or setback. Staff must inspect the raw evidence.");
    }

    private PlayerReference findPlayerByName(String requestedName) {
        Player online = Bukkit.getPlayerExact(requestedName);
        if (online != null) return new PlayerReference(online.getUniqueId(), online.getName());
        for (CheckSignal signal : plugin.violations().getRecentSignalsGlobal(256)) {
            String knownName = resolveName(signal.playerId());
            if (knownName.equalsIgnoreCase(requestedName)) {
                return new PlayerReference(signal.playerId(), knownName);
            }
        }
        return null;
    }

    private static ChatColor verdictColor(FlagReviewEngine.Verdict verdict) {
        return switch (verdict) {
            case LIKELY_GENUINE -> ChatColor.YELLOW;
            case LIKELY_FALSE_POSITIVE -> ChatColor.GREEN;
            case INCONCLUSIVE -> ChatColor.GRAY;
        };
    }

    private void explainLatest(CommandSender sender) {
        List<CheckSignal> recent = plugin.violations().getRecentSignalsGlobal(5);
        if (recent.isEmpty()) {
            sender.sendMessage(prefix() + "I have not recorded a detection signal yet.");
            sender.sendMessage(ChatColor.GRAY + "That does not prove everyone is clean. It means no enabled check has sent evidence to APEX.");
            sender.sendMessage(ChatColor.GRAY + "Run /apexac checks and make sure the relevant check is ON. Packet checks also need PacketEvents connected.");
            return;
        }
        sender.sendMessage(prefix() + "Here are the latest observations APEX actually recorded:");
        for (CheckSignal signal : recent) {
            String name = resolveName(signal.playerId());
            sender.sendMessage(ChatColor.WHITE + name + ChatColor.GRAY + " — " + friendlyCheck(signal.checkId())
                    + ChatColor.DARK_GRAY + " (" + age(signal.timestampMillis()) + " ago)");
            sender.sendMessage(ChatColor.GRAY + "  What I saw: " + shortReason(signal.checkId()));
            sender.sendMessage(ChatColor.DARK_GRAY + "  Signal strength " + percent(signal.confidence())
                    + "; score added " + format(signal.violationAdded()) + ". Strength is not a cheating probability.");
            if (!signal.detail().isBlank()) {
                sender.sendMessage(ChatColor.DARK_GRAY + "  Recorded data: " + safeDetail(signal.detail()));
            }
        }
        sender.sendMessage(ChatColor.DARK_GRAY + "These are warnings for staff review. A flag is not proof of cheating.");
    }

    private void explainPlayer(CommandSender sender, UUID playerId, String playerName) {
        List<CheckSignal> recent = plugin.violations().getRecentSignals(playerId, 5);
        // Per-player score/evidence state is deliberately capped. If that table is full,
        // the bounded global feed can still contain the player's newest observations.
        if (recent.isEmpty()) {
            recent = plugin.violations().getRecentSignalsGlobal(256).stream()
                    .filter(signal -> playerId.equals(signal.playerId()))
                    .limit(5)
                    .toList();
        }
        if (recent.isEmpty()) {
            sender.sendMessage(prefix() + "I have no recent detection signals recorded for " + playerName + ".");
            sender.sendMessage(ChatColor.GRAY + "No signal does not prove the player is clean; it only means APEX has no evidence stored for them right now.");
            return;
        }
        sender.sendMessage(prefix() + "What I observed for " + ChatColor.WHITE + playerName + ChatColor.GRAY + ":");
        for (CheckSignal signal : recent) {
            sender.sendMessage(ChatColor.GRAY + "• " + friendlyCheck(signal.checkId()) + " — " + age(signal.timestampMillis()) + " ago");
            sender.sendMessage(ChatColor.GRAY + "  " + shortReason(signal.checkId()));
            sender.sendMessage(ChatColor.DARK_GRAY + "  Signal strength " + percent(signal.confidence())
                    + "; score added " + format(signal.violationAdded()) + ".");
            if (!signal.detail().isBlank()) sender.sendMessage(ChatColor.DARK_GRAY + "  Recorded detail: " + safeDetail(signal.detail()));
        }
        sender.sendMessage(ChatColor.DARK_GRAY + "A flag is not proof. Use /apexac evidence " + playerName + " for the technical report.");
    }

    private void explainChecks(CommandSender sender) {
        List<DetectionCheck> checks = plugin.checks().all();
        long active = checks.stream().filter(DetectionCheck::isEnabled).count();
        sender.sendMessage(prefix() + active + " of " + checks.size() + " implemented checks are running:");
        var snapshots = plugin.checks().runtimeSnapshots().stream()
                .collect(java.util.stream.Collectors.toMap(CheckManager.RuntimeSnapshot::checkId, snapshot -> snapshot));
        for (DetectionCheck check : checks) {
            var stats = snapshots.get(check.id());
            long callbacks = stats == null ? 0L : stats.swingEvents() + stats.hitEvents() + stats.packetEvents() + stats.movementEvents();
            long errors = stats == null ? 0L : stats.failures();
            sender.sendMessage((check.isEnabled() ? ChatColor.GREEN + "ON " : ChatColor.RED + "OFF ")
                    + ChatColor.WHITE + friendlyCheck(check.id()) + ChatColor.DARK_GRAY
                    + " — events seen: " + callbacks
                    + ", alerts recorded: " + plugin.violationPipeline().getAcceptedSignalCount(check.id())
                    + ", errors: " + errors);
        }
        sender.sendMessage(ChatColor.GRAY + "Unimplemented checks cannot detect anything, even if their names appear in the configuration.");
        sender.sendMessage(ChatColor.GRAY + "If events stay at 0, check the module, check toggle and required PacketEvents connection.");
    }

    private void explainMitigation(CommandSender sender) {
        boolean packetBlocking = plugin.isMalformedPacketMitigationEnabled() && plugin.isPacketIntegrationAvailable();
        sender.sendMessage(prefix() + "Mitigation status:");
        sender.sendMessage(ChatColor.GRAY + "Blocking clearly invalid movement data: "
                + (packetBlocking ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
        sender.sendMessage(ChatColor.GRAY + "PacketEvents: "
                + (plugin.isPacketIntegrationAvailable() ? ChatColor.GREEN + "connected" : ChatColor.RED + "not connected"));
        sender.sendMessage(ChatColor.GRAY + "Block collision correction: "
                + (plugin.isCollisionCorrectionEnabled() ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF")
                + ChatColor.DARK_GRAY + " (newly intersected loaded block shapes only)");
        sender.sendMessage(ChatColor.GRAY + "General movement setbacks and broad combat cancellation are not implemented.");
        sender.sendMessage(ChatColor.DARK_GRAY + "I will not claim a player was corrected or blocked unless the server actually did it.");
    }

    private void explainCheck(CommandSender sender, String id) {
        DetectionCheck check = plugin.checks().all().stream()
                .filter(candidate -> candidate.id().equalsIgnoreCase(id)).findFirst().orElse(null);
        if (check == null) {
            sender.sendMessage(prefix() + "The " + id + " check is not implemented in this build, so it cannot detect that behavior yet.");
            return;
        }
        sender.sendMessage(prefix() + friendlyCheck(id) + " is " + (check.isEnabled() ? ChatColor.GREEN + "running" : ChatColor.RED + "disabled") + ChatColor.GRAY
                + ". Alerts recorded: " + plugin.violationPipeline().getAcceptedSignalCount(id) + ".");
        sender.sendMessage(ChatColor.GRAY + shortReason(id));
        sender.sendMessage(ChatColor.DARK_GRAY + "A signal is evidence for review, not proof by itself.");
    }

    private PlayerReference findMentionedPlayer(String question) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (question.contains(player.getName().toLowerCase(Locale.ROOT))) {
                return new PlayerReference(player.getUniqueId(), player.getName());
            }
        }
        // Resolve names only from players present in the recent evidence window; do not create
        // a guessed profile for arbitrary text or claim an unknown player was observed.
        for (CheckSignal signal : plugin.violations().getRecentSignalsGlobal(256)) {
            String name = resolveName(signal.playerId());
            if (!name.equalsIgnoreCase("unknown") && question.contains(name.toLowerCase(Locale.ROOT))) {
                return new PlayerReference(signal.playerId(), name);
            }
        }
        return null;
    }

    private String findCheckId(String question) {
        for (DetectionCheck check : plugin.checks().all()) {
            if (question.contains(check.id().toLowerCase(Locale.ROOT))
                    || question.contains(check.name().toLowerCase(Locale.ROOT))) return check.id();
        }
        return null;
    }

    private static String resolveName(UUID id) {
        Player online = Bukkit.getPlayer(id);
        if (online != null) return online.getName();
        OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
        String name = offline == null ? null : offline.getName();
        return name == null || name.isBlank() ? id.toString().substring(0, 8) : name;
    }

    private static String friendlyCheck(String id) {
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "reach" -> "hits from too far away";
            case "autoclicker" -> "very fast repeated attacks";
            case "noswing" -> "hits without a swing animation";
            case "multiaura" -> "rapid hits on several players";
            case "wallhit" -> "hits with a block in the way";
            case "timer" -> "movement updates arriving too quickly";
            case "packet-sanity" -> "invalid movement data";
            default -> id;
        };
    }

    private static String shortReason(String id) {
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "reach" -> "Several confirmed hits were farther away than expected.";
            case "autoclicker" -> "Attack attempts were unusually fast and regular; input methods and network timing can affect this.";
            case "noswing" -> "Several accepted hits had no nearby swing animation.";
            case "multiaura" -> "Several different players received hits within a very short time.";
            case "wallhit" -> "A block appeared to be between the attacker and target during repeated hits.";
            case "timer" -> "Movement updates arrived faster than expected for several seconds; network timing can affect this.";
            case "packet-sanity" -> "A movement packet contained values outside the allowed protocol range.";
            default -> "APEX recorded an unusual pattern that needs staff review.";
        };
    }

    private static String safeDetail(String detail) {
        if (detail == null || detail.isBlank()) return "not recorded";
        String cleaned = detail.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        return cleaned.length() <= 180 ? cleaned : cleaned.substring(0, 180) + "...";
    }

    private static String age(long timestampMillis) {
        long elapsed = Math.max(0L, System.currentTimeMillis() - timestampMillis) / 1000L;
        if (elapsed < 60L) return elapsed + "s";
        if (elapsed < 3600L) return (elapsed / 60L) + "m";
        return (elapsed / 3600L) + "h";
    }

    private static String percent(double value) { return Math.round(Math.max(0.0, Math.min(1.0, value)) * 100.0) + "/100"; }
    private static String format(double value) { return String.format(Locale.ROOT, "%.2f", Double.isFinite(value) ? value : 0.0); }
    private static boolean containsAny(String text, String... parts) {
        for (String part : parts) if (text.contains(part)) return true;
        return false;
    }
    private static String prefix() { return ChatColor.DARK_PURPLE + "[APEX AI] " + ChatColor.GRAY; }

    private static void help(CommandSender sender) {
        sender.sendMessage(prefix() + "Ask me about APEX's real observations:");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai what did you observe?");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai review PlayerName");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai why was PlayerName flagged?");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai which checks are active?");
        sender.sendMessage(ChatColor.YELLOW + "/apexac ai explain reach");
        sender.sendMessage(ChatColor.DARK_GRAY + "This is a local evidence assistant, not a cloud AI. It only explains data APEX actually recorded; player data is not uploaded.");
    }

    private record PlayerReference(UUID id, String name) { }
}
