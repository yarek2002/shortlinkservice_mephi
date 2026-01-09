package com.shortlink.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateShortLinkResponse {

    private String shortUrl;
    private String shortCode;
    private UUID userId;
}

