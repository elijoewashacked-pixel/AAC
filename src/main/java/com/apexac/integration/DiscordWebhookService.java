package com.apexac.integration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/** Async Discord webhook sender with strict host allow-list and short payloads. */
public final class DiscordWebhookService {
    private final HttpClient client;
    private final Logger logger;
    private final Duration timeout;
    private final AtomicLong lastFailureWarningMillis = new AtomicLong();

    public DiscordWebhookService(Logger logger, int timeoutSeconds) {
        this.logger = logger;
        this.timeout = Duration.ofSeconds(Math.max(1, Math.min(15, timeoutSeconds)));
        this.client = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public CompletableFuture<Boolean> send(String webhookUrl, String content) {
        return send(webhookUrl, null, content);
    }

    public CompletableFuture<Boolean> send(String webhookUrl, String username, String content) {
        if (!isAllowedWebhook(webhookUrl) || content == null || content.isBlank()) {
            warnFailure("Discord alerts are enabled but the webhook URL or message is invalid; delivery skipped.");
            return CompletableFuture.completedFuture(false);
        }
        StringBuilder payload = new StringBuilder(256);
        payload.append("{\"content\":\"")
                .append(escape(content.substring(0, Math.min(1900, content.length())))).append('\"');
        if (username != null && !username.isBlank()) {
            payload.append(",\"username\":\"")
                    .append(escape(username.substring(0, Math.min(80, username.length())))).append('\"');
        }
        // Evidence alerts must never create @everyone/@here/role pings.
        payload.append(",\"allowed_mentions\":{\"parse\":[]}}");
        String json = payload.toString();
        HttpRequest request = HttpRequest.newBuilder(URI.create(webhookUrl))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        try {
            return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .thenApply(response -> {
                        int status = response.statusCode();
                        boolean success = status >= 200 && status < 300;
                        if (!success) warnFailure("Discord webhook returned HTTP " + status + "; check the webhook and Discord response.");
                        return success;
                    })
                    .exceptionally(ex -> {
                        warnFailure("Discord webhook delivery failed: " + ex.getClass().getSimpleName());
                        return false;
                    });
        } catch (RuntimeException ex) {
            warnFailure("Discord webhook request could not be submitted: " + ex.getClass().getSimpleName());
            return CompletableFuture.completedFuture(false);
        }
    }

    private void warnFailure(String message) {
        long now = System.currentTimeMillis();
        long previous = lastFailureWarningMillis.get();
        if (now - previous >= 60_000L && lastFailureWarningMillis.compareAndSet(previous, now)) {
            logger.warning(message + " (further Discord warnings are rate-limited to once per minute)");
        }
    }

    public static boolean isAllowedWebhook(String value) {
        if (value == null || value.length() > 500) return false;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            String[] path = uri.getPath() == null ? new String[0] : uri.getPath().split("/");
            boolean webhookPath = path.length == 5 && path[1].equals("api") && path[2].equals("webhooks")
                    && path[3].matches("[0-9]+") && !path[4].isBlank();
            return "https".equalsIgnoreCase(uri.getScheme()) && host != null
                    && uri.getUserInfo() == null && uri.getFragment() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && (host.equalsIgnoreCase("discord.com") || host.equalsIgnoreCase("discordapp.com"))
                    && webhookPath;
        } catch (IllegalArgumentException ex) { return false; }
    }

    private static String escape(String value) {
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> { if (c >= 0x20) out.append(c); }
            }
        }
        return out.toString();
    }
}
