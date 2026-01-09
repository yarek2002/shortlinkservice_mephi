package com.shortlink.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Value("${shortlink.domain}")
    private String domain;

    @Value("${shortlink.default-ttl-hours}")
    private int defaultTtlHours;

    @Value("${shortlink.webhook.url}")
    private String webhookUrl;

    public String getDomain() {
        return domain;
    }

    public int getDefaultTtlHours() {
        return defaultTtlHours;
    }

    public String getWebhookUrl() {
        return webhookUrl;
    }
}

