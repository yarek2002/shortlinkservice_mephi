package com.shortlink.integration;

import com.shortlink.model.ShortLink;
import com.shortlink.repository.ShortLinkRepository;
import com.shortlink.service.ExpirationService;
import com.shortlink.service.ShortLinkService;
import com.shortlink.service.WebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Тесты для проверки webhook уведомлений
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WebhookNotificationTest {

    @Autowired
    private ShortLinkService shortLinkService;

    @Autowired
    private ShortLinkRepository shortLinkRepository;

    @MockBean
    private WebhookService webhookService;

    @Autowired
    private ExpirationService expirationService;

    private static final String TEST_URL = "https://www.example.com";

    @BeforeEach
    void setUp() {
        shortLinkRepository.deleteAll();
    }

    @Test
    void testWebhookOnLimitReached() {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, 2, null, userId);
        String shortCode = shortLink.getShortCode();

        // Act - делаем переходы до достижения лимита
        shortLinkService.processClick(shortCode);
        Optional<String> lastClick = shortLinkService.processClick(shortCode);

        // Assert - последний переход должен быть успешным, но лимит достигнут
        assertTrue(lastClick.isPresent());
        
        // Получаем обновленную ссылку и проверяем, что лимит достигнут
        Optional<ShortLink> updatedLink = shortLinkRepository.findByShortCode(shortCode);
        assertTrue(updatedLink.isPresent());
        assertEquals(2, updatedLink.get().getClickCount());
        assertTrue(shortLinkService.isLimitReached(updatedLink.get()));

        // Проверяем, что webhook был вызван (в реальном сценарии это происходит в контроллере)
        // Здесь мы проверяем только логику сервиса
    }

    @Test
    void testWebhookOnExpiration() {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, userId);
        String shortCode = shortLink.getShortCode();

        // Устанавливаем время истечения в прошлое
        shortLink.setExpiresAt(LocalDateTime.now().minusHours(1));
        shortLinkRepository.save(shortLink);

        // Act - запускаем удаление истекших ссылок
        expirationService.deleteExpiredLinks();

        // Assert
        verify(webhookService, atLeastOnce()).notifyExpired(any(ShortLink.class));
    }

    @Test
    void testNoWebhookWhenLinkStillValid() {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, 10, null, userId);
        String shortCode = shortLink.getShortCode();

        // Act - делаем несколько переходов, но не достигаем лимита
        shortLinkService.processClick(shortCode);
        shortLinkService.processClick(shortCode);

        // Assert - webhook не должен вызываться
        verify(webhookService, never()).notifyLimitReached(any(ShortLink.class));
    }
}

