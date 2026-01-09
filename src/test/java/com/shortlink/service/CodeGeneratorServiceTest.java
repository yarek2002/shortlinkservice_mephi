package com.shortlink.service;

import com.shortlink.repository.ShortLinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CodeGeneratorServiceTest {

    @Mock
    private ShortLinkRepository shortLinkRepository;

    private CodeGeneratorService codeGeneratorService;

    @BeforeEach
    void setUp() {
        codeGeneratorService = new CodeGeneratorService(shortLinkRepository);
    }

    @Test
    void testGenerateUniqueCode_Success() {
        // Arrange
        when(shortLinkRepository.existsByShortCode(anyString())).thenReturn(false);

        // Act
        String code = codeGeneratorService.generateUniqueCode();

        // Assert
        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(code.matches("[A-Za-z0-9]+"));
        verify(shortLinkRepository, atLeastOnce()).existsByShortCode(anyString());
    }

    @Test
    void testGenerateUniqueCode_RetryOnCollision() {
        // Arrange
        when(shortLinkRepository.existsByShortCode(anyString()))
                .thenReturn(true)  // First attempt - collision
                .thenReturn(false); // Second attempt - success

        // Act
        String code = codeGeneratorService.generateUniqueCode();

        // Assert
        assertNotNull(code);
        assertEquals(6, code.length());
        verify(shortLinkRepository, atLeast(2)).existsByShortCode(anyString());
    }
}

