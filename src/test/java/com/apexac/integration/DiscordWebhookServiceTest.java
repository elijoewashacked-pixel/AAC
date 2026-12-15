package com.apexac.integration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DiscordWebhookServiceTest {
    @Test
    void acceptsOnlyOfficialHttpsWebhookEndpoints() {
        assertTrue(DiscordWebhookService.isAllowedWebhook("https://discord.com/api/webhooks/123456/token"));
        assertTrue(DiscordWebhookService.isAllowedWebhook("https://discordapp.com/api/webhooks/123456/token"));
    }

    @Test
    void rejectsLookalikeHostsAndUnsafeUrlForms() {
        assertFalse(DiscordWebhookService.isAllowedWebhook("http://discord.com/api/webhooks/123/token"));
        assertFalse(DiscordWebhookService.isAllowedWebhook("https://discord.com.evil.example/api/webhooks/123/token"));
        assertFalse(DiscordWebhookService.isAllowedWebhook("https://evil@discord.com/api/webhooks/123/token"));
        assertFalse(DiscordWebhookService.isAllowedWebhook("https://discord.com:8443/api/webhooks/123/token"));
        assertFalse(DiscordWebhookService.isAllowedWebhook("https://discord.com/channels/123"));
        assertFalse(DiscordWebhookService.isAllowedWebhook("https://discord.com/api/webhooks/123"));
        assertFalse(DiscordWebhookService.isAllowedWebhook("https://discord.com/api/webhooks/not-a-number/token"));
        assertFalse(DiscordWebhookService.isAllowedWebhook(null));
    }
}
