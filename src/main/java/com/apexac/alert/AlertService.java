package com.apexac.alert;

import com.apexac.config.ConfigManager;
import com.apexac.assistant.FlagReviewEngine;
import com.apexac.integration.DiscordWebhookService;
import com.apexac.violation.CheckSignal;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.UUID;

/** Staff and console alert delivery with independent bounded rate limits. */
public final class AlertService {
    private static final int MAX_STAFF_PREFERENCES = 512;

    private final Plugin plugin;
    private final ConfigManager configs;
    private final DiscordWebhookService discord;
    private final AlertRateLimiter staffRateLimiter = new AlertRateLimiter();
    private final AlertRateLimiter consoleRateLimiter = new AlertRateLimiter();
    private final AlertRateLimiter discordRateLimiter = new AlertRateLimiter();
    private final AlertRateLimiter staffFailureLogLimiter = new AlertRateLimiter();

    public AlertService(Plugin plugin, ConfigManager configs, DiscordWebhookService discord) {
        this.plugin = plugin;
        this.configs = configs;
        this.discord = discord;
    }

    /**
     * Compatibility entry point. Raw/unreviewed signals are retained in console diagnostics,
     * but they are never broadcast to staff or Discord through this method.
     */
    public void publish(CheckSignal signal, double violationTotal, int ping, double tps) {
        publishReviewed(signal, violationTotal, ping, tps, null, false);
    }

    /**
     * Publishes an automatically reviewed signal. Staff and Discord receive only a
     * LIKELY_GENUINE episode approved by the reviewer; inconclusive and likely-false-positive
     * signals remain in evidence and can be inspected manually. Console shows the hold reason.
     *
     * @return true only when at least one staff player actually received the reviewed alert
     */
    public boolean publishReviewed(CheckSignal signal, double violationTotal, int ping, double tps,
                                   FlagReviewEngine.ReviewResult review, boolean shouldAttemptBroadcast) {
        if (signal == null || !plugin.isEnabled()) return false;
        if (!Bukkit.isPrimaryThread()) {
            try {
                Bukkit.getScheduler().runTask(plugin,
                        () -> publishReviewed(signal, violationTotal, ping, tps, review, shouldAttemptBroadcast));
            } catch (RuntimeException ignored) {
                // Server shutdown can race an externally submitted signal; dropping it is safer.
            }
            return false;
        }

        var alerts = configs.get("alerts.yml");
        var integrations = configs.get("integrations.yml");
        boolean consoleEnabled = alerts == null || alerts.getBoolean("console.enabled", true);
        boolean staffEnabled = alerts != null && alerts.getBoolean("enabled", true);
        boolean discordEnabled = discord != null && integrations != null
                && integrations.getBoolean("discord.enabled", false)
                && integrations.getBoolean("discord.send-alerts", false);
        if (!consoleEnabled && !staffEnabled && !discordEnabled) return false;

        boolean reviewerApproved = review != null
                && review.verdict() == FlagReviewEngine.Verdict.LIKELY_GENUINE;
        boolean broadcastEligible = reviewerApproved && shouldAttemptBroadcast;
        Player target = Bukkit.getPlayer(signal.playerId());
        String playerName = target == null ? signal.playerId().toString() : target.getName();
        boolean detailed = alerts != null && alerts.getBoolean("detailed-messages", false);

        boolean staffDelivered = false;
        int deliveredRecipients = 0;
        String staffReason;
        if (alerts == null) {
            staffReason = "CONFIG_MISSING";
        } else if (!staffEnabled) {
            staffReason = "STAFF_ALERTS_DISABLED";
        } else if (review == null) {
            staffReason = "NO_REVIEW_RESULT";
        } else if (review.verdict() == FlagReviewEngine.Verdict.LIKELY_FALSE_POSITIVE) {
            staffReason = "REVIEW_FALSE_POSITIVE";
        } else if (!shouldAttemptBroadcast) {
            staffReason = "REVIEW_COOLDOWN";
        } else {
            String permission = alerts.getString("staff-permission", "apexac.alerts");
            if (permission == null || permission.isBlank()) permission = "apexac.alerts";
            java.util.List<Player> authorizedRecipients = new java.util.ArrayList<>();
            java.util.List<Player> recipients = new java.util.ArrayList<>();
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (!staff.hasPermission(permission)) continue;
                authorizedRecipients.add(staff);
                if (arePersonalStaffAlertsEnabled(staff)) recipients.add(staff);
            }

            if (authorizedRecipients.isEmpty()) {
                staffReason = "NO_AUTHORIZED_STAFF_ONLINE";
            } else if (recipients.isEmpty()) {
                staffReason = "ALL_STAFF_MUTED";
            } else {
                boolean rateAllowed = true;
                if (alerts.getBoolean("rate-limit.enabled", true)) {
                    long cooldown = Math.max(0L, alerts.getLong("rate-limit.cooldown-ms", 750L));
                    int maximum = Math.max(1, Math.min(60,
                            alerts.getInt("rate-limit.max-per-player-per-minute", 6)));
                    long nowNanos = System.nanoTime();
                    if (alerts.getBoolean("rate-limit.global-enabled", true)) {
                        long globalCooldown = Math.max(0L,
                                alerts.getLong("rate-limit.global-cooldown-ms", 250L));
                        int globalMaximum = Math.max(1, Math.min(60,
                                alerts.getInt("rate-limit.global-max-per-minute", 60)));
                        rateAllowed = staffRateLimiter.allow(signal.playerId(), nowNanos,
                                cooldown, maximum, globalCooldown, globalMaximum);
                    } else {
                        rateAllowed = staffRateLimiter.allow(signal.playerId(), nowNanos, cooldown, maximum);
                    }
                }

                if (!rateAllowed) {
                    staffReason = "RATE_LIMITED";
                } else {
                    String message = AlertMessageFormatter.staffReviewed(playerName, signal, review);
                    if (detailed) {
                        message += ChatColor.DARK_GRAY + " [confidence=" + format(signal.confidence(), 2)
                                + ", VL=" + format(violationTotal, 2)
                                + ", ping=" + (ping < 0 ? "unknown" : ping + "ms")
                                + ", TPS=" + format(tps, 1) + "]";
                    }
                    int failedRecipients = 0;
                    RuntimeException firstDeliveryFailure = null;
                    for (Player staff : recipients) {
                        try {
                            staff.sendMessage(message);
                            deliveredRecipients++;
                        } catch (RuntimeException ex) {
                            failedRecipients++;
                            if (firstDeliveryFailure == null) firstDeliveryFailure = ex;
                        }
                    }
                    staffDelivered = deliveredRecipients > 0;
                    staffReason = staffDelivered ? "SENT_TO_ONLINE_RECIPIENTS" : "SEND_FAILED";
                    if (failedRecipients > 0
                            && staffFailureLogLimiter.allow(signal.playerId(), System.nanoTime(), 5_000L, 6)) {
                        plugin.getLogger().log(java.util.logging.Level.WARNING,
                                "[APEX AC] Staff alert send failed for " + failedRecipients + "/"
                                        + recipients.size() + " authorized opted-in recipient(s); player="
                                        + signal.playerId(), firstDeliveryFailure);
                    }
                }
            }
        }

        // Delivery diagnostics are emitted only after the actual recipient path has run.
        // This makes staff_broadcast reflect successful in-game sends, not reviewer eligibility.
        if (consoleEnabled) {
            boolean limitConsole = alerts == null || alerts.getBoolean("console.rate-limit.enabled", true);
            int consoleMaximum = alerts == null ? 60 : Math.max(1, Math.min(60,
                    alerts.getInt("console.rate-limit.max-per-player-per-minute", 60)));
            long consoleCooldown = alerts == null ? 0L : Math.max(0L,
                    alerts.getLong("console.rate-limit.cooldown-ms", 0L));
            if (!limitConsole || consoleRateLimiter.allow(signal.playerId(), System.nanoTime(),
                    consoleCooldown, consoleMaximum)) {
                String line = ConsoleAlertFormatter.formatReview(playerName, signal, review,
                        staffDelivered, staffReason, deliveredRecipients);
                if (detailed) {
                    line += " vl=" + format(violationTotal, 2)
                            + " ping=" + (ping < 0 ? "unknown" : ping + "ms")
                            + " tps=" + format(tps, 1)
                            + " detail=\"" + signal.detail().replace('\n', ' ').replace('\r', ' ') + "\"";
                }
                plugin.getLogger().info(line);
            }
        }

        if (!staffDelivered && shouldAttemptBroadcast
                && "NO_AUTHORIZED_STAFF_ONLINE".equals(staffReason)
                && staffFailureLogLimiter.allow(signal.playerId(), System.nanoTime(), 5_000L, 6)) {
            plugin.getLogger().warning("[APEX AC] Staff alert not delivered: reason=" + staffReason
                    + " player=" + signal.playerId()
                    + ("NO_AUTHORIZED_STAFF_ONLINE".equals(staffReason)
                    ? " required-permission=" + (alerts == null ? "apexac.alerts" : alerts.getString("staff-permission", "apexac.alerts"))
                    : ""));
        }

        // Discord follows the stricter likely-genuine review gate and its own rate limiter.
        if (discordEnabled && broadcastEligible) {
            boolean allowDiscord = true;
            if (alerts == null || alerts.getBoolean("discord.rate-limit.enabled", true)) {
                long cooldown = alerts == null ? 750L : Math.max(0L,
                        alerts.getLong("discord.rate-limit.cooldown-ms", 750L));
                int maximum = alerts == null ? 6 : Math.max(1, Math.min(60,
                        alerts.getInt("discord.rate-limit.max-per-player-per-minute", 6)));
                allowDiscord = discordRateLimiter.allow(signal.playerId(), System.nanoTime(), cooldown, maximum);
            }
            if (allowDiscord) {
                String webhook = integrations.getString("discord.webhook-url", "");
                String username = integrations.getString("discord.username", "APEX AC");
                discord.send(webhook, username, AlertMessageFormatter.discordReviewed(playerName, signal, review));
            }
        }
        return staffDelivered;
    }

    /** Emits a console test line and sends a separate in-game test to online staff. */
    public int sendTestAlert() {
        if (!Bukkit.isPrimaryThread()) return 0;
        var alerts = configs.get("alerts.yml");
        boolean consoleEnabled = alerts == null || alerts.getBoolean("console.enabled", true);
        if (consoleEnabled) plugin.getLogger().info(ConsoleAlertFormatter.formatTest());

        String permission = alerts == null ? "apexac.alerts"
                : alerts.getString("staff-permission", "apexac.alerts");
        if (permission == null || permission.isBlank()) permission = "apexac.alerts";
        String message = ChatColor.DARK_PURPLE + "[APEX] " + ChatColor.GREEN
                + "Alert test successful. Staff notifications are reaching this account.";
        int recipients = 0;
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission(permission) && arePersonalStaffAlertsEnabled(staff)) {
                try {
                    staff.sendMessage(message);
                    recipients++;
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.WARNING,
                            "[APEX AC] Alert test send failed for " + staff.getUniqueId(), ex);
                }
            }
        }
        return recipients;
    }

    public boolean areStaffAlertsEnabled() {
        var alerts = configs.get("alerts.yml");
        return alerts != null && alerts.getBoolean("enabled", true);
    }

    /** Personal preference is opt-out and persists across reconnects and plugin reloads. */
    public boolean arePersonalStaffAlertsEnabled(Player staff) {
        if (staff == null) return false;
        var alerts = configs.get("alerts.yml");
        return alerts == null || alerts.getBoolean(
                "staff-preferences." + staff.getUniqueId() + ".enabled", true);
    }

    /** Stores a bounded per-staff preference in alerts.yml. */
    public boolean setPersonalStaffAlertsEnabled(Player staff, boolean enabled) {
        if (staff == null) return false;
        var alerts = configs.get("alerts.yml");
        if (alerts == null) return false;
        String key = staff.getUniqueId().toString();
        var preferences = alerts.getConfigurationSection("staff-preferences");
        if ((preferences == null || !preferences.contains(key))
                && preferences != null && preferences.getKeys(false).size() >= MAX_STAFF_PREFERENCES) {
            return false;
        }
        return configs.setBooleanAndSave("alerts.yml", "staff-preferences." + key + ".enabled", enabled);
    }

    public int getOnlineStaffRecipientCount() {
        var alerts = configs.get("alerts.yml");
        String permission = alerts == null ? "apexac.alerts" : alerts.getString("staff-permission", "apexac.alerts");
        if (permission == null || permission.isBlank()) permission = "apexac.alerts";
        int count = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission(permission) && arePersonalStaffAlertsEnabled(player)) count++;
        }
        return count;
    }

    public boolean areConsoleAlertsEnabled() {
        var alerts = configs.get("alerts.yml");
        return alerts == null || alerts.getBoolean("console.enabled", true);
    }

    public void remove(UUID playerId) {
        staffRateLimiter.remove(playerId);
        consoleRateLimiter.remove(playerId);
        discordRateLimiter.remove(playerId);
        staffFailureLogLimiter.remove(playerId);
    }
    public void clear() {
        staffRateLimiter.clear();
        consoleRateLimiter.clear();
        discordRateLimiter.clear();
        staffFailureLogLimiter.clear();
    }

    private static String format(double value, int decimals) {
        if (!Double.isFinite(value)) value = 0.0;
        return String.format(Locale.ROOT, decimals == 1 ? "%.1f" : "%.2f", value);
    }
}
