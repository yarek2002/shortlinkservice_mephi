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
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Интеграционные тесты для проверки автоматического удаления истекших ссылок
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExpirationServiceIntegrationTest {

    @Autowired
    private ShortLinkService shortLinkService;

    @Autowired
    private ShortLinkRepository shortLinkRepository;

    @Autowired
    private ExpirationService expirationService;

    @MockBean
    private WebhookService webhookService;

    private static final String TEST_URL = "https://www.example.com";

    @BeforeEach
    void setUp() {
        shortLinkRepository.deleteAll();
    }

    @Test
    void testExpiredLinksDeletion() {
        // Arrange - создаем ссылки с разными TTL
        UUID userId = UUID.randomUUID();
        
        // Ссылка с TTL = 1 час (будет истекшей)
        ShortLink expiredLink = shortLinkService.createShortLink(TEST_URL, null, 1, userId);
        expiredLink.setExpiresAt(LocalDateTime.now().minusHours(1));
        shortLinkRepository.save(expiredLink);

        // Ссылка с TTL = 24 часа (активная)
        ShortLink activeLink = shortLinkService.createShortLink("https://active.com", null, 24, userId);

        // Проверяем начальное состояние
        assertEquals(2, shortLinkRepository.count());

        // Act - запускаем удаление истекших ссылок
        expirationService.deleteExpiredLinks();

        // Assert
        List<ShortLink> remainingLinks = shortLinkRepository.findAll();
        assertEquals(1, remainingLinks.size());
        assertEquals(activeLink.getShortCode(), remainingLinks.get(0).getShortCode());
        
        // Проверяем, что webhook был вызван для истекшей ссылки
        verify(webhookService, times(1)).notifyExpired(any(ShortLink.class));
    }

    @Test
    void testExpiredLinksDeletion_WithDifferentTtl() {
        // Arrange - создаем ссылки с разными TTL
        UUID userId = UUID.randomUUID();
        
        // Ссылка с TTL = 1 час (истекшая)
        ShortLink link1Hour = shortLinkService.createShortLink(TEST_URL, null, 1, userId);
        link1Hour.setExpiresAt(LocalDateTime.now().minusMinutes(30));
        shortLinkRepository.save(link1Hour);

        // Ссылка с TTL = 24 часа (истекшая)
        ShortLink link24Hours = shortLinkService.createShortLink("https://example2.com", null, 24, userId);
        link24Hours.setExpiresAt(LocalDateTime.now().minusHours(25));
        shortLinkRepository.save(link24Hours);

        // Ссылка с TTL = 7 дней (активная)
        ShortLink link7Days = shortLinkService.createShortLink("https://active.com", null, 168, userId);

        // Act
        expirationService.deleteExpiredLinks();

        // Assert
        List<ShortLink> remainingLinks = shortLinkRepository.findAll();
        assertEquals(1, remainingLinks.size());
        assertEquals(link7Days.getShortCode(), remainingLinks.get(0).getShortCode());
        
        // Проверяем, что webhook был вызван для обеих истекших ссылок
        verify(webhookService, times(2)).notifyExpired(any(ShortLink.class));
    }

    @Test
    void testExpiredLinksDeletion_NoExpiredLinks() {
        // Arrange - создаем только активные ссылки
        UUID userId = UUID.randomUUID();
        shortLinkService.createShortLink(TEST_URL, null, 24, userId);
        shortLinkService.createShortLink("https://example2.com", null, 48, userId);

        // Act
        expirationService.deleteExpiredLinks();

        // Assert
        assertEquals(2, shortLinkRepository.count());
        verify(webhookService, never()).notifyExpired(any(ShortLink.class));
    }

    @Test
    void testExpiredLinkCannotBeAccessed() {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, 1, userId);
        String shortCode = shortLink.getShortCode();

        // Устанавливаем время истечения в прошлое
        shortLink.setExpiresAt(LocalDateTime.now().minusHours(1));
        shortLinkRepository.save(shortLink);

        // Act
        var result = shortLinkService.processClick(shortCode);

        // Assert
        assertFalse(result.isPresent(), "Expired link should not be accessible");
    }
}

