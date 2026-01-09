package com.shortlink.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateShortLinkRequest {

    @NotBlank(message = "Original URL is required")
    private String originalUrl;

    @Min(value = 1, message = "Max clicks must be at least 1")
    private Integer maxClicks;

    @Min(value = 1, message = "TTL hours must be at least 1")
    private Integer ttlHours;

    private UUID userId;
}

