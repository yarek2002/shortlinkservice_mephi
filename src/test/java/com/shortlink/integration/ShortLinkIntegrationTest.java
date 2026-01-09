package com.shortlink.integration;

import com.shortlink.dto.CreateShortLinkRequest;
import com.shortlink.dto.CreateShortLinkResponse;
import com.shortlink.model.ShortLink;
import com.shortlink.repository.ShortLinkRepository;
import com.shortlink.repository.UserRepository;
import com.shortlink.service.ShortLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration тесты для проверки уникальности ссылок для разных пользователей
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ShortLinkIntegrationTest {

    @Autowired
    private ShortLinkService shortLinkService;

    @Autowired
    private ShortLinkRepository shortLinkRepository;

    @Autowired
    private UserRepository userRepository;

    private static final String TEST_URL = "https://www.baeldung.com/java-9-http-client";

    @BeforeEach
    void setUp() {
        shortLinkRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void testUniqueLinksForDifferentUsers() {
        // Arrange
        UUID user1Id = UUID.randomUUID();
        UUID user2Id = UUID.randomUUID();

        // Act
        ShortLink link1 = shortLinkService.createShortLink(TEST_URL, null, null, user1Id);
        ShortLink link2 = shortLinkService.createShortLink(TEST_URL, null, null, user2Id);

        // Assert
        assertNotNull(link1);
        assertNotNull(link2);
        assertEquals(TEST_URL, link1.getOriginalUrl());
        assertEquals(TEST_URL, link2.getOriginalUrl());
        assertNotEquals(link1.getShortCode(), link2.getShortCode(), 
                "Different users should get different short codes for the same URL");
        assertNotEquals(link1.getUserId(), link2.getUserId());
    }

    @Test
    void testClickLimitBlocking() {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, 3, null, userId);
        String shortCode = shortLink.getShortCode();

        // Act & Assert - первые 3 перехода должны быть успешными
        for (int i = 0; i < 3; i++) {
            Optional<String> result = shortLinkService.processClick(shortCode);
            assertTrue(result.isPresent(), "Click " + (i + 1) + " should succeed");
            assertEquals(TEST_URL, result.get());
        }

        // 4-й переход должен быть заблокирован
        Optional<String> result = shortLinkService.processClick(shortCode);
        assertFalse(result.isPresent(), "Click after limit should be blocked");

        // Проверяем, что счетчик равен лимиту
        Optional<ShortLink> updatedLink = shortLinkRepository.findByShortCode(shortCode);
        assertTrue(updatedLink.isPresent());
        assertEquals(3, updatedLink.get().getClickCount());
        assertEquals(3, updatedLink.get().getMaxClicks());
    }

    @Test
    void testExpirationWithDifferentTtl() {
        // Arrange
        UUID userId = UUID.randomUUID();

        // Создаем ссылку с TTL = 1 час
        ShortLink link1Hour = shortLinkService.createShortLink(TEST_URL, null, 1, userId);
        LocalDateTime expectedExpiry1 = link1Hour.getCreatedAt().plusHours(1);
        
        // Создаем ссылку с TTL = 24 часа (дефолт)
        ShortLink link24Hours = shortLinkService.createShortLink(TEST_URL, null, null, userId);
        LocalDateTime expectedExpiry24 = link24Hours.getCreatedAt().plusHours(24);

        // Assert
        assertTrue(link1Hour.getExpiresAt().isBefore(expectedExpiry1.plusMinutes(1)) && 
                   link1Hour.getExpiresAt().isAfter(expectedExpiry1.minusMinutes(1)));
        assertTrue(link24Hours.getExpiresAt().isBefore(expectedExpiry24.plusMinutes(1)) && 
                   link24Hours.getExpiresAt().isAfter(expectedExpiry24.minusMinutes(1)));
    }

    @Test
    void testExpiredLinkBlocking() {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, userId);
        String shortCode = shortLink.getShortCode();

        // Устанавливаем время истечения в прошлое
        shortLink.setExpiresAt(LocalDateTime.now().minusHours(1));
        shortLinkRepository.save(shortLink);

        // Act
        Optional<String> result = shortLinkService.processClick(shortCode);

        // Assert
        assertFalse(result.isPresent(), "Expired link should be blocked");
    }

    @Test
    void testUserCanOnlyDeleteOwnLinks() {
        // Arrange
        UUID user1Id = UUID.randomUUID();
        UUID user2Id = UUID.randomUUID();

        ShortLink link1 = shortLinkService.createShortLink(TEST_URL, null, null, user1Id);
        ShortLink link2 = shortLinkService.createShortLink(TEST_URL, null, null, user2Id);

        // Act & Assert
        boolean deleted1 = shortLinkService.deleteShortLink(link1.getShortCode(), user1Id);
        boolean deleted2 = shortLinkService.deleteShortLink(link2.getShortCode(), user1Id); // user1 пытается удалить link2

        assertTrue(deleted1, "User should be able to delete own link");
        assertFalse(deleted2, "User should not be able to delete other user's link");
    }

    @Test
    void testGetUserShortLinks() {
        // Arrange
        UUID user1Id = UUID.randomUUID();
        UUID user2Id = UUID.randomUUID();

        shortLinkService.createShortLink(TEST_URL, null, null, user1Id);
        shortLinkService.createShortLink("https://example.com", null, null, user1Id);
        shortLinkService.createShortLink(TEST_URL, null, null, user2Id);

        // Act
        List<ShortLink> user1Links = shortLinkService.getUserShortLinks(user1Id);
        List<ShortLink> user2Links = shortLinkService.getUserShortLinks(user2Id);

        // Assert
        assertEquals(2, user1Links.size());
        assertEquals(1, user2Links.size());
        assertTrue(user1Links.stream().allMatch(link -> link.getUserId().equals(user1Id)));
        assertTrue(user2Links.stream().allMatch(link -> link.getUserId().equals(user2Id)));
    }
}

