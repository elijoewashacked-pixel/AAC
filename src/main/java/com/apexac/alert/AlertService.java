package com.apexac.alert;

import com.apexac.config.ConfigManager;
import com.apexac.assistant.FlagReviewEngine;
import com.apexac.integration.DiscordWebhookService;
import com.apexac.violation.CheckSignal;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

import java.util.Locale;
import java.util.UUID;

/** Staff and console alert delivery with independent bounded rate limits. */
public final class AlertService {
    private final Plugin plugin;
    private final ConfigManager configs;
    private final DiscordWebhookService discord;
    private final AlertRateLimiter staffRateLimiter = new AlertRateLimiter();
    private final AlertRateLimiter consoleRateLimiter = new AlertRateLimiter();
    private final AlertRateLimiter discordRateLimiter = new AlertRateLimiter();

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
        boolean staffReviewEligible = review != null
                && review.verdict() != FlagReviewEngine.Verdict.LIKELY_FALSE_POSITIVE
                && shouldAttemptBroadcast;
        Player target = Bukkit.getPlayer(signal.playerId());
        String playerName = target == null ? signal.playerId().toString() : target.getName();
        boolean detailed = alerts != null && alerts.getBoolean("detailed-messages", false);

        // Keep the console useful: it shows the automatic review decision and why staff
        // did or did not receive the alert. This channel remains independent of staff chat.
        if (consoleEnabled) {
            boolean limitConsole = alerts == null || alerts.getBoolean("console.rate-limit.enabled", true);
            int consoleMaximum = alerts == null ? 60 : Math.max(1, Math.min(60,
                    alerts.getInt("console.rate-limit.max-per-player-per-minute", 60)));
            long consoleCooldown = alerts == null ? 0L : Math.max(0L,
                    alerts.getLong("console.rate-limit.cooldown-ms", 0L));
            if (!limitConsole || consoleRateLimiter.allow(signal.playerId(), System.nanoTime(),
                    consoleCooldown, consoleMaximum)) {
                String line = ConsoleAlertFormatter.formatReview(playerName, signal, review, staffReviewEligible);
                if (detailed) {
                    line += " vl=" + format(violationTotal, 2)
                            + " ping=" + (ping < 0 ? "unknown" : ping + "ms")
                            + " tps=" + format(tps, 1)
                            + " detail=\"" + signal.detail().replace('\n', ' ').replace('\r', ' ') + "\"";
                }
                plugin.getLogger().info(line);
            }
        }

        boolean staffDelivered = false;
        // The reviewer is mandatory for staff review notices. No raw signal can bypass this gate.
        if (staffEnabled && staffReviewEligible) {
            String permission = alerts.getString("staff-permission", "apexac.alerts");
            if (permission == null || permission.isBlank()) permission = "apexac.alerts";
            java.util.List<Player> recipients = new java.util.ArrayList<>();
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff.hasPermission(permission)) recipients.add(staff);
            }
            boolean allowed = !recipients.isEmpty();
            if (allowed && alerts.getBoolean("rate-limit.enabled", true)) {
                long cooldown = Math.max(0L, alerts.getLong("rate-limit.cooldown-ms", 750L));
                int maximum = Math.max(1, Math.min(60,
                        alerts.getInt("rate-limit.max-per-player-per-minute", 6)));
                allowed = staffRateLimiter.allow(signal.playerId(), System.nanoTime(), cooldown, maximum);
            }
            if (allowed) {
                String format = alerts.getString("format",
                        "&8[&bAPEX&8] &f%player% &7| &b%check% &8(%info%) &7[&c%vl% VL&7] &8[%status%]");
                boolean hoverEnabled = alerts.getBoolean("hover.enabled", true);
                boolean buttonsEnabled = alerts.getBoolean("buttons.enabled", true);
                boolean teleportButton = alerts.getBoolean("buttons.teleport", true);
                for (Player staff : recipients) {
                    boolean canTeleport = teleportButton
                            && (staff.hasPermission("minecraft.command.teleport")
                            || staff.hasPermission("minecraft.command.tp"));
                    staff.spigot().sendMessage(AlertMessageFormatter.staffComponent(
                            playerName, signal, review, violationTotal, ping, tps, format,
                            hoverEnabled, buttonsEnabled, canTeleport));
                    playConfiguredSound(staff, alerts);
                }
                staffDelivered = true;
            }
        }

        // Discord follows the same automatic-review gate, but retains its own rate limiter.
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
        boolean hoverEnabled = alerts == null || alerts.getBoolean("hover.enabled", true);
        boolean buttonsEnabled = alerts == null || alerts.getBoolean("buttons.enabled", true);
        int recipients = 0;
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission(permission)) {
                staff.spigot().sendMessage(AlertMessageFormatter.staffTestComponent(hoverEnabled, buttonsEnabled));
                playConfiguredSound(staff, alerts);
                recipients++;
            }
        }
        return recipients;
    }

    private void playConfiguredSound(Player player, org.bukkit.configuration.ConfigurationSection alerts) {
        if (alerts == null || !alerts.getBoolean("sound.enabled", false)) return;
        String configured = alerts.getString("sound.name", "");
        if (configured == null || configured.isBlank()) return;
        try {
            String normalized = configured.trim().toLowerCase(Locale.ROOT);
            if (!normalized.contains(":")) normalized = normalized.replace('_', '.');
            NamespacedKey key = NamespacedKey.fromString(normalized);
            if (key == null || Registry.SOUNDS.get(key) == null) return;
            float volume = (float) Math.max(0.0, Math.min(2.0, alerts.getDouble("sound.volume", 0.6)));
            float pitch = (float) Math.max(0.5, Math.min(2.0, alerts.getDouble("sound.pitch", 1.2)));
            player.playSound(player.getLocation(), key.toString(), volume, pitch);
        } catch (IllegalArgumentException ignored) {
            // Invalid optional sound configuration must never break alert delivery.
        }
    }

    public boolean areStaffAlertsEnabled() {
        var alerts = configs.get("alerts.yml");
        return alerts != null && alerts.getBoolean("enabled", true);
    }

    public boolean areConsoleAlertsEnabled() {
        var alerts = configs.get("alerts.yml");
        return alerts == null || alerts.getBoolean("console.enabled", true);
    }

    public void remove(UUID playerId) {
        staffRateLimiter.remove(playerId);
        consoleRateLimiter.remove(playerId);
        discordRateLimiter.remove(playerId);
    }
    public void clear() {
        staffRateLimiter.clear();
        consoleRateLimiter.clear();
        discordRateLimiter.clear();
    }

    private static String format(double value, int decimals) {
        if (!Double.isFinite(value)) value = 0.0;
        return String.format(Locale.ROOT, decimals == 1 ? "%.1f" : "%.2f", value);
    }
}
