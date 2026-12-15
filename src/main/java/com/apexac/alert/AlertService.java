package com.apexac.alert;

import com.apexac.config.ConfigManager;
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

    /** Safe to call from an API callback; all Bukkit/config/message work is moved to the server thread. */
    public void publish(CheckSignal signal, double violationTotal, int ping, double tps) {
        if (signal == null || !plugin.isEnabled()) return;
        if (!Bukkit.isPrimaryThread()) {
            try {
                Bukkit.getScheduler().runTask(plugin, () -> publish(signal, violationTotal, ping, tps));
            } catch (RuntimeException ignored) {
                // Server shutdown can race an externally submitted signal; dropping it is safer.
            }
            return;
        }

        var alerts = configs.get("alerts.yml");
        var integrations = configs.get("integrations.yml");
        boolean consoleEnabled = alerts == null || alerts.getBoolean("console.enabled", true);
        boolean staffEnabled = alerts != null && alerts.getBoolean("enabled", true);
        boolean discordEnabled = discord != null && integrations != null
                && integrations.getBoolean("discord.enabled", false)
                && integrations.getBoolean("discord.send-alerts", false);
        if (!consoleEnabled && !staffEnabled && !discordEnabled) return;

        Player target = Bukkit.getPlayer(signal.playerId());
        String playerName = target == null ? signal.playerId().toString() : target.getName();
        boolean detailed = alerts != null && alerts.getBoolean("detailed-messages", false);

        // Console output is independent of staff permissions and chat alert settings.
        if (consoleEnabled) {
            boolean limitConsole = alerts == null || alerts.getBoolean("console.rate-limit.enabled", true);
            int consoleMaximum = alerts == null ? 60 : Math.max(1, Math.min(60,
                    alerts.getInt("console.rate-limit.max-per-player-per-minute", 60)));
            long consoleCooldown = alerts == null ? 0L : Math.max(0L,
                    alerts.getLong("console.rate-limit.cooldown-ms", 0L));
            if (!limitConsole || consoleRateLimiter.allow(signal.playerId(), System.nanoTime(),
                    consoleCooldown, consoleMaximum)) {
                String line;
                if (detailed) {
                    boolean includePing = alerts.getBoolean("include.ping", true);
                    boolean includeTps = alerts.getBoolean("include.tps", true);
                    line = ConsoleAlertFormatter.formatDetection(playerName, signal, violationTotal,
                            ping, tps, includePing, includeTps);
                } else {
                    line = AlertMessageFormatter.console(playerName, signal);
                }
                plugin.getLogger().info(line);
            }
        }

        // Staff chat has its own limiter. A rejected staff message must not suppress Discord.
        if (staffEnabled) {
            String permission = alerts.getString("staff-permission", "apexac.alerts");
            if (permission == null || permission.isBlank()) permission = "apexac.alerts";
            boolean allowed = true;
            if (alerts.getBoolean("rate-limit.enabled", true)) {
                long cooldown = Math.max(0L, alerts.getLong("rate-limit.cooldown-ms", 750L));
                int maximum = Math.max(1, Math.min(60,
                        alerts.getInt("rate-limit.max-per-player-per-minute", 6)));
                allowed = staffRateLimiter.allow(signal.playerId(), System.nanoTime(), cooldown, maximum);
            }
            if (allowed) {
                String message = AlertMessageFormatter.staff(playerName, signal);
                if (detailed) {
                    message += ChatColor.DARK_GRAY + " [confidence=" + format(signal.confidence(), 2)
                            + ", VL=" + format(violationTotal, 2)
                            + ", ping=" + (ping < 0 ? "unknown" : ping + "ms")
                            + ", TPS=" + format(tps, 1) + "]";
                    if (!signal.detail().isBlank()) message += ChatColor.GRAY + " Evidence: " + signal.detail();
                }
                for (Player staff : Bukkit.getOnlinePlayers()) {
                    if (staff.hasPermission(permission)) staff.sendMessage(message);
                }
            }
        }

        // Discord is independent from both the console and staff-chat switches/limits.
        if (discordEnabled) {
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
                String discordMessage = AlertMessageFormatter.discord(playerName, signal);
                if (detailed) discordMessage += " [confidence=" + format(signal.confidence(), 2)
                        + ", VL=" + format(violationTotal, 2) + "] Evidence: " + signal.detail();
                discord.send(webhook, username, discordMessage);
            }
        }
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
            if (staff.hasPermission(permission)) {
                staff.sendMessage(message);
                recipients++;
            }
        }
        return recipients;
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
