package com.apexac.command;

import com.apexac.ApexAcPlugin;
import com.apexac.assistant.ApexAssistant;
import com.apexac.check.DetectionCheck;
import com.apexac.diagnostics.DiagnosticsService;
import com.apexac.integration.DiscordWebhookService;
import com.apexac.util.MessageFormatter;
import com.apexac.violation.CheckSignal;
import com.apexac.violation.ViolationSnapshot;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Administrative interface for diagnostics, checks and bounded recent evidence. */
public final class ApexAcCommand implements CommandExecutor, TabCompleter {
    private final ApexAcPlugin plugin;
    private final DiagnosticsService diagnostics;
    private final CustomizeMenu customizeMenu;
    private final ApexAssistant assistant;

    public ApexAcCommand(ApexAcPlugin plugin, DiagnosticsService diagnostics, CustomizeMenu customizeMenu) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.diagnostics = Objects.requireNonNull(diagnostics, "diagnostics");
        this.customizeMenu = Objects.requireNonNull(customizeMenu, "customizeMenu");
        this.assistant = new ApexAssistant(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "info", "status" -> {
                if (!sender.hasPermission("apexac.info")) yield noPermission(sender);
                sendInfo(sender);
                yield true;
            }
            case "reload" -> {
                if (!sender.hasPermission("apexac.reload")) yield noPermission(sender);
                reload(sender);
                yield true;
            }
            case "debug" -> {
                if (!sender.hasPermission("apexac.debug")) yield noPermission(sender);
                debug(sender, args);
                yield true;
            }
            case "checks" -> {
                if (!sender.hasPermission("apexac.checks")) yield noPermission(sender);
                sendChecks(sender);
                yield true;
            }
            case "evidence", "report" -> {
                String permission = args[0].equalsIgnoreCase("report") ? "apexac.report" : "apexac.evidence";
                if (!sender.hasPermission(permission)) yield noPermission(sender);
                sendEvidence(sender, args);
                yield true;
            }
            case "alerts" -> {
                if (!sender.hasPermission("apexac.alerts")) yield noPermission(sender);
                alerts(sender, args);
                yield true;
            }
            case "customize" -> {
                if (!sender.hasPermission("apexac.customize")) yield noPermission(sender);
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(prefix() + ChatColor.RED + "This command must be used in-game.");
                } else {
                    String query = args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)) : "";
                    customizeMenu.open(player, query);
                }
                yield true;
            }
            case "ai", "ask" -> {
                if (!sender.hasPermission("apexac.assistant")) yield noPermission(sender);
                assistant.answer(sender, args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)) : "help");
                yield true;
            }
            case "mitigation" -> {
                if (!sender.hasPermission("apexac.mitigation")) yield noPermission(sender);
                mitigation(sender, args);
                yield true;
            }
            default -> {
                sender.sendMessage(prefix() + ChatColor.RED + "Unknown subcommand. Use /apexac help.");
                yield true;
            }
        };
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(prefix() + ChatColor.AQUA + "APEX AC commands");
        if (sender.hasPermission("apexac.info")) sender.sendMessage(ChatColor.YELLOW + "/apexac info" + ChatColor.GRAY + " - diagnostics");
        if (sender.hasPermission("apexac.reload")) sender.sendMessage(ChatColor.YELLOW + "/apexac reload" + ChatColor.GRAY + " - reload YAML settings");
        if (sender.hasPermission("apexac.debug")) sender.sendMessage(ChatColor.YELLOW + "/apexac debug <on|off>" + ChatColor.GRAY + " - toggle debug mode");
        if (sender.hasPermission("apexac.checks")) sender.sendMessage(ChatColor.YELLOW + "/apexac checks" + ChatColor.GRAY + " - list registered check modules and status");
        if (sender.hasPermission("apexac.evidence")) sender.sendMessage(ChatColor.YELLOW + "/apexac evidence <online-player> [limit]" + ChatColor.GRAY + " - recent evidence");
        if (sender.hasPermission("apexac.report")) sender.sendMessage(ChatColor.YELLOW + "/apexac report <online-player> [limit]" + ChatColor.GRAY + " - evidence report");
        if (sender.hasPermission("apexac.alerts")) sender.sendMessage(ChatColor.YELLOW + "/apexac alerts <status|on|off|test|personal on|off|console on|off>" + ChatColor.GRAY + " - manage staff and console alerts");
        if (sender.hasPermission("apexac.customize")) sender.sendMessage(ChatColor.YELLOW + "/apexac customize [search]" + ChatColor.GRAY + " - browse, filter and sort checks");
        if (sender.hasPermission("apexac.assistant")) sender.sendMessage(ChatColor.YELLOW + "/apexac ai <question>" + ChatColor.GRAY + " - ask about real observations");
        if (sender.hasPermission("apexac.mitigation")) sender.sendMessage(ChatColor.YELLOW + "/apexac mitigation <status|packet-validation on|off|collision-correction on|off|combat-reach on|off>" + ChatColor.GRAY + " - configure narrow movement safeguards");
    }

    private void sendInfo(CommandSender sender) {
        sender.sendMessage(prefix() + ChatColor.AQUA + "APEX AC diagnostics");
        for (Map.Entry<String, String> entry : diagnostics.collectSummary().entrySet()) {
            sender.sendMessage(ChatColor.GRAY + entry.getKey() + ": " + ChatColor.WHITE + entry.getValue());
        }
        sender.sendMessage(ChatColor.GRAY + "SQLite: " + (plugin.database() != null && plugin.database().isReady()
                ? ChatColor.GREEN + "ready" : ChatColor.YELLOW + "not ready / disabled"));
        sender.sendMessage(ChatColor.GRAY + "PacketEvents: " + (plugin.packetBridge() != null && plugin.packetBridge().isStarted()
                ? ChatColor.GREEN + "connected" : ChatColor.YELLOW + "unavailable"));
        sender.sendMessage(ChatColor.GRAY + "Signals delivered to violation pipeline: " + plugin.violationPipeline().getAcceptedSignalCount());
        sender.sendMessage(ChatColor.YELLOW + "Review-first alpha. Detection and enforcement require independent validation before production use.");
    }

    private void reload(CommandSender sender) {
        if (!plugin.configs().reloadAll()) {
            sender.sendMessage(MessageFormatter.formatWithPrefix(plugin.configs(), "reload-failed"));
            return;
        }
        plugin.applyReloadedSettings();
        sender.sendMessage(MessageFormatter.formatWithPrefix(plugin.configs(), "reload-success"));
        sender.sendMessage(ChatColor.GRAY + "Database and PacketEvents initialization changes require a server restart.");
    }

    private void debug(CommandSender sender, String[] args) {
        if (args.length != 2 || !(args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
            sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac debug <on|off>");
            return;
        }
        boolean enabled = args[1].equalsIgnoreCase("on");
        plugin.configs().setDebugEnabled(enabled);
        sender.sendMessage(prefix() + (enabled ? ChatColor.YELLOW + "Debug mode enabled." : ChatColor.YELLOW + "Debug mode disabled."));
    }

    private void sendChecks(CommandSender sender) {
        List<DetectionCheck> checks = plugin.checks().all();
        sender.sendMessage(prefix() + ChatColor.AQUA + "Registered check modules (" + checks.size() + "):");
        Map<String, com.apexac.check.CheckManager.RuntimeSnapshot> runtime = new java.util.HashMap<>();
        for (var snapshot : plugin.checks().runtimeSnapshots()) runtime.put(snapshot.checkId(), snapshot);
        for (DetectionCheck check : checks) {
            ChatColor state = check.isEnabled() ? ChatColor.GREEN : ChatColor.RED;
            var metric = runtime.get(check.id());
            long callbacks = metric == null ? 0L : metric.swingEvents() + metric.hitEvents() + metric.packetEvents() + metric.movementEvents() + metric.impulseEvents();
            long failures = metric == null ? 0L : metric.failures();
            boolean faulted = metric != null && metric.faulted();
            String moduleStatus;
            if (!check.hasObservableInput()) moduleStatus = "DISABLED / NO OBSERVABLE INPUT";
            else if (faulted) moduleStatus = "FAULTED / safely disabled";
            else if (check.isReviewOnly()) moduleStatus = check.isEnabled()
                    ? "REVIEW-ONLY / enabled" : "REVIEW-ONLY / disabled";
            else moduleStatus = check.isEnabled() ? "enabled" : "disabled";
            sender.sendMessage(state + check.id() + ChatColor.DARK_GRAY + " [" + check.category().name() + "] "
                    + moduleStatus + ChatColor.GRAY
                    + " | event-dispatches=" + callbacks
                    + " | signals=" + plugin.violationPipeline().getAcceptedSignalCount(check.id())
                    + " | errors=" + failures);
            if (faulted && metric.faultReason() != null && !metric.faultReason().isBlank()) {
                sender.sendMessage(ChatColor.RED + "  Last error: " + ChatColor.GRAY + metric.faultReason());
                sender.sendMessage(ChatColor.YELLOW + "  Fix the cause, then toggle this check OFF and ON in /apexac customize to re-arm it.");
            }
        }
        sender.sendMessage(ChatColor.GRAY + "Signals reaching the alert/evidence pipeline: "
                + plugin.violationPipeline().getAcceptedSignalCount());
        var reviewStats = plugin.violationPipeline().getAutomaticReviewStats();
        sender.sendMessage(ChatColor.AQUA + "Automatic flag review: ACTIVE" + ChatColor.GRAY
                + " | reviews=" + reviewStats.totalReviews()
                + " | held=" + reviewStats.heldReviews()
                + " | genuine-candidates=" + reviewStats.approvedReviews()
                + " | global-limited=" + reviewStats.globallyThrottledReviews()
                + " | tracked=" + reviewStats.trackedPlayers());
        sender.sendMessage(ChatColor.GRAY + "Staff/Discord alerts require a LIKELY GENUINE review. Held signals remain in evidence and the console review log.");
        sender.sendMessage(ChatColor.GRAY + "Unlisted planned checks are not implemented and cannot flag players.");
    }

    private void sendEvidence(CommandSender sender, String[] args) {
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac evidence <online-player> [limit]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(prefix() + ChatColor.RED + "Player must be online for in-memory evidence lookup.");
            return;
        }
        int limit = 8;
        if (args.length == 3) {
            try { limit = Integer.parseInt(args[2]); }
            catch (NumberFormatException ignored) {
                sender.sendMessage(prefix() + ChatColor.RED + "Limit must be a number from 1 to 20.");
                return;
            }
        }
        if (limit < 1 || limit > 20) {
            sender.sendMessage(prefix() + ChatColor.RED + "Limit must be between 1 and 20.");
            return;
        }
        ViolationSnapshot snapshot = plugin.violations().snapshot(target.getUniqueId(), 60_000L);
        sender.sendMessage(prefix() + ChatColor.AQUA + "Evidence for " + target.getName()
                + ChatColor.GRAY + " | total VL: " + ChatColor.WHITE + String.format(Locale.ROOT, "%.2f", snapshot.totalViolationLevel())
                + ChatColor.GRAY + " | distinct checks: " + snapshot.distinctChecksInWindow());
        List<CheckSignal> signals = plugin.evidence().getRecent(target.getUniqueId(), limit);
        if (signals.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No recent in-memory evidence. Persistent database search is not exposed by this command yet.");
            return;
        }
        for (CheckSignal signal : signals) {
            sender.sendMessage(ChatColor.DARK_GRAY + "[" + signal.checkId() + "] " + ChatColor.GRAY
                    + "confidence=" + String.format(Locale.ROOT, "%.2f", signal.confidence())
                    + " +VL=" + String.format(Locale.ROOT, "%.2f", signal.violationAdded())
                    + " " + ChatColor.WHITE + signal.detail());
        }
    }

    private void alerts(CommandSender sender, String[] args) {
        if (args.length == 1 || (args.length == 2 && args[1].equalsIgnoreCase("status"))) {
            sendAlertStatus(sender);
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("personal")
                && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Personal alert preferences must be changed in-game.");
                return;
            }
            boolean enabled = args[2].equalsIgnoreCase("on");
            if (!plugin.alerts().setPersonalStaffAlertsEnabled(player, enabled)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Could not save your personal alert preference.");
                return;
            }
            sender.sendMessage(prefix() + ChatColor.GREEN + "Your staff alerts are now "
                    + (enabled ? "enabled." : "muted.") + ChatColor.GRAY + " This preference persists across reconnects.");
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("console")
                && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            boolean enabled = args[2].equalsIgnoreCase("on");
            if (!plugin.configs().setBooleanAndSave("alerts.yml", "console.enabled", enabled)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Could not save alerts.yml. Check the console.");
                return;
            }
            sender.sendMessage(prefix() + ChatColor.GREEN + "Console alerts "
                    + (enabled ? "enabled" : "disabled") + ChatColor.GRAY + " (saved to alerts.yml).");
            return;
        }
        if (args.length != 2) {
            sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac alerts <status|on|off|test|personal on|off|console on|off>");
            return;
        }
        if (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off")) {
            boolean enabled = args[1].equalsIgnoreCase("on");
            if (!plugin.configs().setBooleanAndSave("alerts.yml", "enabled", enabled)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Could not save alerts.yml. Check the console.");
                return;
            }
            sender.sendMessage(prefix() + ChatColor.GREEN + "Staff alerts "
                    + (enabled ? "enabled" : "disabled") + ChatColor.GRAY + " (saved to alerts.yml).");
            return;
        }
        if (args[1].equalsIgnoreCase("test")) {
            int recipients = plugin.alerts().sendTestAlert();
            boolean consoleSent = plugin.alerts().areConsoleAlertsEnabled();
            if (recipients == 0) {
                sender.sendMessage(prefix() + (consoleSent ? ChatColor.GREEN + "Console test logged. " : "")
                        + ChatColor.YELLOW + "No online staff recipients are both authorized and opted in.");
            } else {
                sender.sendMessage(prefix() + ChatColor.GREEN + "Test alert sent to " + recipients + " online staff member(s)."
                        + (consoleSent ? ChatColor.GRAY + " Console test logged too." : ""));
            }
            return;
        }
        sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac alerts <status|on|off|test|personal on|off|console on|off>");
    }

    private void mitigation(CommandSender sender, String[] args) {
        if (args.length == 1 || (args.length == 2 && args[1].equalsIgnoreCase("status"))) {
            sender.sendMessage(prefix() + ChatColor.AQUA + "Mitigation status");
            sender.sendMessage(ChatColor.GRAY + "Malformed movement packet blocking: "
                    + (plugin.isMalformedPacketMitigationEnabled() ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
            sender.sendMessage(ChatColor.GRAY + "PacketEvents: "
                    + (plugin.isPacketIntegrationAvailable() ? ChatColor.GREEN + "connected" : ChatColor.RED + "unavailable"));
            sender.sendMessage(ChatColor.GRAY + "Block collision correction: "
                    + (plugin.isCollisionCorrectionEnabled() ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF")
                    + ChatColor.DARK_GRAY + " (only newly intersected server block shapes)");
            sender.sendMessage(ChatColor.GRAY + "Extreme direct-reach guard: "
                    + (plugin.isCombatReachMitigationEnabled() ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF")
                    + ChatColor.DARK_GRAY + " (current target bounds; conservative margin; no rewind)");
            sender.sendMessage(ChatColor.GRAY + "General physics prediction/setbacks: " + ChatColor.YELLOW + "not implemented");
            sender.sendMessage(ChatColor.GRAY + "For an existing installation with correction OFF, enable it using "
                    + ChatColor.WHITE + "/apexac mitigation collision-correction on");
            sender.sendMessage(ChatColor.DARK_GRAY + "New installations default to conservative collision correction; existing saved settings are preserved.");
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("collision-correction")
                && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            boolean enabled = args[2].equalsIgnoreCase("on");
            if (!plugin.setCollisionCorrectionEnabled(enabled)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Could not save mitigation.yml.");
                return;
            }
            sender.sendMessage(prefix() + (enabled ? ChatColor.GREEN + "Block-collision correction enabled."
                    : ChatColor.YELLOW + "Block-collision correction disabled."));
            sender.sendMessage(ChatColor.GRAY + "Only short moves into newly intersected server block collision shapes are reverted. Teleports, flight, vehicles, liquids, climbing, impulses and exempt players are skipped.");
            sender.sendMessage(ChatColor.DARK_GRAY + "This is not a general movement setback or a complete physics simulator.");
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("combat-reach")
                && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            boolean enabled = args[2].equalsIgnoreCase("on");
            if (!plugin.setCombatReachMitigationEnabled(enabled)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Could not save mitigation.yml.");
                return;
            }
            sender.sendMessage(prefix() + (enabled ? ChatColor.GREEN + "Extreme direct-reach guard enabled."
                    : ChatColor.YELLOW + "Extreme direct-reach guard disabled."));
            sender.sendMessage(ChatColor.GRAY + "Only direct ENTITY_ATTACK PvP hits far beyond the interaction range can be cancelled.");
            sender.sendMessage(ChatColor.DARK_GRAY + "Current target bounds only; no historical rewind. Uncertain network, TPS, movement, teleport or impulse context fails open.");
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("packet-validation")
                && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            boolean enabled = args[2].equalsIgnoreCase("on");
            if (!plugin.setMalformedPacketMitigationEnabled(enabled)) {
                sender.sendMessage(prefix() + ChatColor.RED + "Could not save mitigation.yml.");
                return;
            }
            sender.sendMessage(prefix() + (enabled ? ChatColor.GREEN + "Malformed packet blocking enabled." : ChatColor.YELLOW + "Malformed packet blocking disabled."));
            if (enabled && !plugin.isPacketIntegrationAvailable()) {
                sender.sendMessage(ChatColor.RED + "PacketEvents is not connected. The setting is saved but will not act until PacketEvents starts successfully.");
            }
            sender.sendMessage(ChatColor.GRAY + "Only clearly malformed position/rotation values are blocked. Normal movement is not setback.");
            return;
        }
        sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac mitigation <status|packet-validation on|off|collision-correction on|off|combat-reach on|off>");
    }

    private void sendAlertStatus(CommandSender sender) {
        boolean enabled = plugin.alerts() != null && plugin.alerts().areStaffAlertsEnabled();
        var integrations = plugin.configs().get("integrations.yml");
        String webhookUrl = integrations == null ? "" : integrations.getString("discord.webhook-url", "");
        boolean discord = integrations != null && integrations.getBoolean("discord.enabled", false)
                && integrations.getBoolean("discord.send-alerts", false)
                && DiscordWebhookService.isAllowedWebhook(webhookUrl);
        int recipients = plugin.alerts() == null ? 0 : plugin.alerts().getOnlineStaffRecipientCount();
        sender.sendMessage(prefix() + ChatColor.AQUA + "Alert status");
        sender.sendMessage(ChatColor.GRAY + "Staff alerts: " + (enabled ? ChatColor.GREEN + "enabled" : ChatColor.RED + "disabled"));
        boolean consoleEnabled = plugin.alerts() != null && plugin.alerts().areConsoleAlertsEnabled();
        sender.sendMessage(ChatColor.GRAY + "Console alerts: " + (consoleEnabled ? ChatColor.GREEN + "enabled" : ChatColor.RED + "disabled"));
        sender.sendMessage(ChatColor.GRAY + "Online staff recipients opted in: " + ChatColor.WHITE + recipients);
        if (sender instanceof Player player) {
            sender.sendMessage(ChatColor.GRAY + "Your personal staff alerts: "
                    + (plugin.alerts().arePersonalStaffAlertsEnabled(player) ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
            sender.sendMessage(ChatColor.GRAY + "Use /apexac alerts personal <on|off> to change your preference.");
        }
        sender.sendMessage(ChatColor.GRAY + "Discord alerts: " + (discord ? ChatColor.GREEN + "configured" : ChatColor.RED + "disabled / incomplete"));
        sender.sendMessage(ChatColor.GRAY + "Use /apexac alerts test to verify console and staff delivery.");
        sender.sendMessage(ChatColor.GRAY + "Use /apexac alerts console <on|off> to control console output.");
    }

    private boolean noPermission(CommandSender sender) {
        sender.sendMessage(MessageFormatter.formatWithPrefix(plugin.configs(), "no-permission"));
        return true;
    }

    private String prefix() { return MessageFormatter.getPrefix(plugin.configs()); }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            if (sender.hasPermission("apexac.info")) { options.add("info"); options.add("status"); }
            if (sender.hasPermission("apexac.reload")) options.add("reload");
            if (sender.hasPermission("apexac.debug")) options.add("debug");
            if (sender.hasPermission("apexac.checks")) options.add("checks");
            if (sender.hasPermission("apexac.evidence")) options.add("evidence");
            if (sender.hasPermission("apexac.report")) options.add("report");
            if (sender.hasPermission("apexac.alerts")) options.add("alerts");
            if (sender.hasPermission("apexac.customize")) options.add("customize");
            if (sender.hasPermission("apexac.assistant")) options.add("ai");
            if (sender.hasPermission("apexac.mitigation")) options.add("mitigation");
            return options.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("evidence") || args[0].equalsIgnoreCase("report"))) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("ai") && sender.hasPermission("apexac.assistant")) {
            return List.of("review", "help").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("ai") && args[1].equalsIgnoreCase("review")
                && sender.hasPermission("apexac.assistant")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("debug")) {
            return List.of("on", "off").stream().filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mitigation")) return List.of("status", "packet-validation", "collision-correction", "combat-reach");
        if (args.length == 3 && args[0].equalsIgnoreCase("mitigation")
                && (args[1].equalsIgnoreCase("packet-validation") || args[1].equalsIgnoreCase("collision-correction")
                || args[1].equalsIgnoreCase("combat-reach"))) return List.of("on", "off");
        if (args.length == 2 && args[0].equalsIgnoreCase("alerts")) {
            return List.of("status", "on", "off", "test", "personal", "console").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("alerts")
                && (args[1].equalsIgnoreCase("console") || args[1].equalsIgnoreCase("personal"))) {
            return List.of("on", "off").stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
