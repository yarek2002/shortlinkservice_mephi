package com.shortlink.controller;

import com.shortlink.model.ShortLink;
import com.shortlink.repository.ShortLinkRepository;
import com.shortlink.service.ShortLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RedirectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ShortLinkService shortLinkService;

    @Autowired
    private ShortLinkRepository shortLinkRepository;

    private static final String TEST_URL = "https://www.example.com";

    @BeforeEach
    void setUp() {
        shortLinkRepository.deleteAll();
    }

    @Test
    void testRedirect_Success() throws Exception {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, userId);

        // Act & Assert
        mockMvc.perform(get("/" + shortLink.getShortCode()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", TEST_URL));
    }

    @Test
    void testRedirect_NotFound() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/NONEXIST"))
                .andExpect(status().isNotFound());
    }

    @Test
    void testRedirect_Expired() throws Exception {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, userId);
        shortLink.setExpiresAt(LocalDateTime.now().minusHours(1));
        shortLinkRepository.save(shortLink);

        // Act & Assert
        mockMvc.perform(get("/" + shortLink.getShortCode()))
                .andExpect(status().isGone());
    }

    @Test
    void testRedirect_LimitReached() throws Exception {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, 2, null, userId);
        String shortCode = shortLink.getShortCode();

        // Делаем переходы до достижения лимита
        shortLinkService.processClick(shortCode);
        shortLinkService.processClick(shortCode);

        // Act & Assert
        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isGone());
    }
}

