package com.shortlink.service;

import com.shortlink.config.AppConfig;
import com.shortlink.model.ShortLink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class WebhookService {

    private static final Logger logger = LoggerFactory.getLogger(WebhookService.class);
    private static final int MAX_RETRIES = 3;

    private final AppConfig appConfig;
    private final RestTemplate restTemplate;

    @Autowired
    public WebhookService(AppConfig appConfig) {
        this.appConfig = appConfig;
        this.restTemplate = new RestTemplate();
    }

    /**
     * Отправляет уведомление о достижении лимита переходов
     * @param shortLink короткая ссылка
     */
    @Async
    public void notifyLimitReached(ShortLink shortLink) {
        Map<String, Object> payload = createPayload("LIMIT_REACHED", shortLink);
        sendWebhook(payload, "limit reached for shortCode: " + shortLink.getShortCode());
    }

    /**
     * Отправляет уведомление об истечении срока действия ссылки
     * @param shortLink короткая ссылка
     */
    @Async
    public void notifyExpired(ShortLink shortLink) {
        Map<String, Object> payload = createPayload("EXPIRED", shortLink);
        sendWebhook(payload, "expired shortCode: " + shortLink.getShortCode());
    }

    /**
     * Создает payload для webhook
     * @param event тип события
     * @param shortLink короткая ссылка
     * @return payload в виде Map
     */
    private Map<String, Object> createPayload(String event, ShortLink shortLink) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", event);
        payload.put("shortCode", shortLink.getShortCode());
        payload.put("userId", shortLink.getUserId().toString());
        payload.put("originalUrl", shortLink.getOriginalUrl());
        payload.put("clickCount", shortLink.getClickCount());
        payload.put("maxClicks", shortLink.getMaxClicks());
        payload.put("timestamp", LocalDateTime.now().toString());
        return payload;
    }

    /**
     * Отправляет webhook запрос с retry механизмом
     * @param payload данные для отправки
     * @param description описание события для логирования
     */
    private void sendWebhook(Map<String, Object> payload, String description) {
        String webhookUrl = appConfig.getWebhookUrl();
        
        if (webhookUrl == null || webhookUrl.isEmpty()) {
            logger.warn("Webhook URL is not configured, skipping notification: {}", description);
            return;
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, request, String.class);
                if (response.getStatusCode().is2xxSuccessful()) {
                    logger.info("Webhook notification sent successfully: {}", description);
                    return;
                } else {
                    logger.warn("Webhook notification failed with status {}: {}", 
                            response.getStatusCode(), description);
                }
            } catch (Exception e) {
                logger.error("Error sending webhook notification (attempt {}/{}): {}", 
                        attempt, MAX_RETRIES, e.getMessage());
                if (attempt < MAX_RETRIES) {
                    try {
                        Thread.sleep(1000 * attempt); // Exponential backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        logger.error("Thread interrupted during webhook retry delay");
                        return;
                    }
                }
            }
        }
        logger.error("Failed to send webhook notification after {} attempts: {}", 
                MAX_RETRIES, description);
    }
}

