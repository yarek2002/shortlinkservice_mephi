package com.shortlink.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shortlink.dto.CreateShortLinkRequest;
import com.shortlink.model.ShortLink;
import com.shortlink.model.User;
import com.shortlink.repository.ShortLinkRepository;
import com.shortlink.repository.UserRepository;
import com.shortlink.service.ShortLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ShortLinkControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShortLinkService shortLinkService;

    @Autowired
    private ShortLinkRepository shortLinkRepository;

    @Autowired
    private UserRepository userRepository;

    private static final String TEST_URL = "https://www.example.com";

    @BeforeEach
    void setUp() {
        shortLinkRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void testCreateShortLink_Success() throws Exception {
        // Arrange
        CreateShortLinkRequest request = new CreateShortLinkRequest();
        request.setOriginalUrl(TEST_URL);
        request.setMaxClicks(10);

        // Act & Assert
        mockMvc.perform(post("/api/shortlinks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortUrl").exists())
                .andExpect(jsonPath("$.shortCode").exists())
                .andExpect(jsonPath("$.userId").exists());
    }

    @Test
    void testCreateShortLink_WithCustomTtl() throws Exception {
        // Arrange
        CreateShortLinkRequest request = new CreateShortLinkRequest();
        request.setOriginalUrl(TEST_URL);
        request.setTtlHours(1);

        // Act & Assert
        mockMvc.perform(post("/api/shortlinks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    void testCreateShortLink_InvalidUrl() throws Exception {
        // Arrange
        CreateShortLinkRequest request = new CreateShortLinkRequest();
        request.setOriginalUrl("invalid-url");

        // Act & Assert
        mockMvc.perform(post("/api/shortlinks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testGetShortLinkInfo_Success() throws Exception {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, userId);

        // Act & Assert
        mockMvc.perform(get("/api/shortlinks/" + shortLink.getShortCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalUrl").value(TEST_URL))
                .andExpect(jsonPath("$.shortCode").value(shortLink.getShortCode()))
                .andExpect(jsonPath("$.userId").value(userId.toString()));
    }

    @Test
    void testGetShortLinkInfo_NotFound() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/api/shortlinks/NONEXIST"))
                .andExpect(status().isNotFound());
    }

    @Test
    void testGetUserShortLinks() throws Exception {
        // Arrange
        UUID userId = UUID.randomUUID();
        shortLinkService.createShortLink(TEST_URL, null, null, userId);
        shortLinkService.createShortLink("https://example.com", null, null, userId);

        // Act & Assert
        mockMvc.perform(get("/api/shortlinks/user/" + userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void testDeleteShortLink_Success() throws Exception {
        // Arrange
        UUID userId = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, userId);

        // Act & Assert
        mockMvc.perform(delete("/api/shortlinks/" + shortLink.getShortCode())
                        .param("userId", userId.toString()))
                .andExpect(status().isNoContent());
    }

    @Test
    void testDeleteShortLink_WrongUser() throws Exception {
        // Arrange
        UUID user1Id = UUID.randomUUID();
        UUID user2Id = UUID.randomUUID();
        ShortLink shortLink = shortLinkService.createShortLink(TEST_URL, null, null, user1Id);

        // Act & Assert
        mockMvc.perform(delete("/api/shortlinks/" + shortLink.getShortCode())
                        .param("userId", user2Id.toString()))
                .andExpect(status().isNotFound());
    }
}

