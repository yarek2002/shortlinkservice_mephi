package com.shortlink.service;

import com.shortlink.model.ShortLink;
import com.shortlink.repository.ShortLinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpirationServiceTest {

    @Mock
    private ShortLinkRepository shortLinkRepository;

    @Mock
    private WebhookService webhookService;

    @InjectMocks
    private ExpirationService expirationService;

    @Test
    void testDeleteExpiredLinks_WithExpiredLinks() {
        // Arrange
        ShortLink expiredLink1 = createExpiredLink("CODE1");
        ShortLink expiredLink2 = createExpiredLink("CODE2");
        List<ShortLink> expiredLinks = Arrays.asList(expiredLink1, expiredLink2);

        when(shortLinkRepository.findExpiredLinks(any(LocalDateTime.class))).thenReturn(expiredLinks);

        // Act
        expirationService.deleteExpiredLinks();

        // Assert
        verify(webhookService, times(1)).notifyExpired(expiredLink1);
        verify(webhookService, times(1)).notifyExpired(expiredLink2);
        verify(shortLinkRepository, times(1)).deleteAll(expiredLinks);
    }

    @Test
    void testDeleteExpiredLinks_NoExpiredLinks() {
        // Arrange
        when(shortLinkRepository.findExpiredLinks(any(LocalDateTime.class))).thenReturn(List.of());

        // Act
        expirationService.deleteExpiredLinks();

        // Assert
        verify(webhookService, never()).notifyExpired(any());
        verify(shortLinkRepository, never()).deleteAll(any());
    }

    private ShortLink createExpiredLink(String code) {
        ShortLink link = new ShortLink();
        link.setId(1L);
        link.setShortCode(code);
        link.setUserId(UUID.randomUUID());
        link.setOriginalUrl("https://example.com");
        link.setExpiresAt(LocalDateTime.now().minusHours(1));
        return link;
    }
}

