package com.shortlink.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShortLinkInfoResponse {

    private String originalUrl;
    private String shortCode;
    private String shortUrl;
    private UUID userId;
    private Integer clickCount;
    private Integer maxClicks;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}

