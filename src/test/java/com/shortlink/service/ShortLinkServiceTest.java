package com.shortlink.service;

import com.shortlink.config.AppConfig;
import com.shortlink.model.ShortLink;
import com.shortlink.model.User;
import com.shortlink.repository.ShortLinkRepository;
import com.shortlink.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShortLinkServiceTest {

    @Mock
    private ShortLinkRepository shortLinkRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CodeGeneratorService codeGeneratorService;

    @Mock
    private AppConfig appConfig;

    @InjectMocks
    private ShortLinkService shortLinkService;

    private static final String TEST_URL = "https://www.example.com";
    private static final String TEST_SHORT_CODE = "ABC123";
    private UUID testUserId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        when(appConfig.getDefaultTtlHours()).thenReturn(24);
    }

    @Test
    void testCreateShortLink_WithNewUser() {
        // Arrange
        when(codeGeneratorService.generateUniqueCode()).thenReturn(TEST_SHORT_CODE);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            if (user.getId() == null) {
                user.setId(UUID.randomUUID());
            }
            return user;
        });
        when(shortLinkRepository.save(any(ShortLink.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ShortLink result = shortLinkService.createShortLink(TEST_URL, null, null, null);

        // Assert
        assertNotNull(result);
        assertEquals(TEST_URL, result.getOriginalUrl());
        assertEquals(TEST_SHORT_CODE, result.getShortCode());
        assertNotNull(result.getUserId());
        assertNull(result.getMaxClicks());
        assertEquals(0, result.getClickCount());
        assertNotNull(result.getCreatedAt());
        assertNotNull(result.getExpiresAt());
        verify(userRepository, times(1)).save(any(User.class));
        verify(shortLinkRepository, times(1)).save(any(ShortLink.class));
    }

    @Test
    void testCreateShortLink_WithExistingUser() {
        // Arrange
        User existingUser = new User();
        existingUser.setId(testUserId);
        when(userRepository.findById(testUserId)).thenReturn(Optional.of(existingUser));
        when(codeGeneratorService.generateUniqueCode()).thenReturn(TEST_SHORT_CODE);
        when(shortLinkRepository.save(any(ShortLink.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ShortLink result = shortLinkService.createShortLink(TEST_URL, 10, null, testUserId);

        // Assert
        assertNotNull(result);
        assertEquals(testUserId, result.getUserId());
        assertEquals(10, result.getMaxClicks());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testCreateShortLink_WithCustomTtl() {
        // Arrange
        when(codeGeneratorService.generateUniqueCode()).thenReturn(TEST_SHORT_CODE);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });
        when(shortLinkRepository.save(any(ShortLink.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ShortLink result = shortLinkService.createShortLink(TEST_URL, null, 1, null);

        // Assert
        assertNotNull(result);
        LocalDateTime expectedExpiry = result.getCreatedAt().plusHours(1);
        assertTrue(result.getExpiresAt().isBefore(expectedExpiry.plusMinutes(1)) && 
                   result.getExpiresAt().isAfter(expectedExpiry.minusMinutes(1)));
    }

    @Test
    void testCreateShortLink_InvalidUrl() {
        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> {
            shortLinkService.createShortLink("invalid-url", null, null, null);
        });
    }

    @Test
    void testProcessClick_Success() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        when(shortLinkRepository.findByShortCode(TEST_SHORT_CODE)).thenReturn(Optional.of(shortLink));
        when(shortLinkRepository.save(any(ShortLink.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Optional<String> result = shortLinkService.processClick(TEST_SHORT_CODE);

        // Assert
        assertTrue(result.isPresent());
        assertEquals(TEST_URL, result.get());
        verify(shortLinkRepository, times(1)).save(any(ShortLink.class));
    }

    @Test
    void testProcessClick_Expired() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setExpiresAt(LocalDateTime.now().minusHours(1));
        when(shortLinkRepository.findByShortCode(TEST_SHORT_CODE)).thenReturn(Optional.of(shortLink));

        // Act
        Optional<String> result = shortLinkService.processClick(TEST_SHORT_CODE);

        // Assert
        assertFalse(result.isPresent());
        verify(shortLinkRepository, never()).save(any(ShortLink.class));
    }

    @Test
    void testProcessClick_LimitReached() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setMaxClicks(5);
        shortLink.setClickCount(5);
        when(shortLinkRepository.findByShortCode(TEST_SHORT_CODE)).thenReturn(Optional.of(shortLink));

        // Act
        Optional<String> result = shortLinkService.processClick(TEST_SHORT_CODE);

        // Assert
        assertFalse(result.isPresent());
        verify(shortLinkRepository, never()).save(any(ShortLink.class));
    }

    @Test
    void testIsLimitReached_True() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setMaxClicks(10);
        shortLink.setClickCount(10);

        // Act
        boolean result = shortLinkService.isLimitReached(shortLink);

        // Assert
        assertTrue(result);
    }

    @Test
    void testIsLimitReached_False() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setMaxClicks(10);
        shortLink.setClickCount(5);

        // Act
        boolean result = shortLinkService.isLimitReached(shortLink);

        // Assert
        assertFalse(result);
    }

    @Test
    void testIsLimitReached_NoLimit() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setMaxClicks(null);

        // Act
        boolean result = shortLinkService.isLimitReached(shortLink);

        // Assert
        assertFalse(result);
    }

    @Test
    void testIsExpired_True() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setExpiresAt(LocalDateTime.now().minusHours(1));

        // Act
        boolean result = shortLinkService.isExpired(shortLink);

        // Assert
        assertTrue(result);
    }

    @Test
    void testIsExpired_False() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        shortLink.setExpiresAt(LocalDateTime.now().plusHours(1));

        // Act
        boolean result = shortLinkService.isExpired(shortLink);

        // Assert
        assertFalse(result);
    }

    @Test
    void testDeleteShortLink_Success() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        when(shortLinkRepository.findByShortCode(TEST_SHORT_CODE)).thenReturn(Optional.of(shortLink));

        // Act
        boolean result = shortLinkService.deleteShortLink(TEST_SHORT_CODE, testUserId);

        // Assert
        assertTrue(result);
        verify(shortLinkRepository, times(1)).delete(shortLink);
    }

    @Test
    void testDeleteShortLink_WrongUser() {
        // Arrange
        ShortLink shortLink = createTestShortLink();
        UUID differentUserId = UUID.randomUUID();
        when(shortLinkRepository.findByShortCode(TEST_SHORT_CODE)).thenReturn(Optional.of(shortLink));

        // Act
        boolean result = shortLinkService.deleteShortLink(TEST_SHORT_CODE, differentUserId);

        // Assert
        assertFalse(result);
        verify(shortLinkRepository, never()).delete(any(ShortLink.class));
    }

    private ShortLink createTestShortLink() {
        ShortLink shortLink = new ShortLink();
        shortLink.setId(1L);
        shortLink.setOriginalUrl(TEST_URL);
        shortLink.setShortCode(TEST_SHORT_CODE);
        shortLink.setUserId(testUserId);
        shortLink.setClickCount(0);
        shortLink.setMaxClicks(null);
        shortLink.setCreatedAt(LocalDateTime.now());
        shortLink.setExpiresAt(LocalDateTime.now().plusHours(24));
        return shortLink;
    }
}

