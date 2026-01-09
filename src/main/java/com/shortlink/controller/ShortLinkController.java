package com.shortlink.controller;

import com.shortlink.config.AppConfig;
import com.shortlink.dto.CreateShortLinkRequest;
import com.shortlink.dto.CreateShortLinkResponse;
import com.shortlink.dto.ShortLinkInfoResponse;
import com.shortlink.model.ShortLink;
import com.shortlink.service.ShortLinkService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/shortlinks")
public class ShortLinkController {

    private final ShortLinkService shortLinkService;
    private final AppConfig appConfig;

    @Autowired
    public ShortLinkController(ShortLinkService shortLinkService, AppConfig appConfig) {
        this.shortLinkService = shortLinkService;
        this.appConfig = appConfig;
    }

    /**
     * Создает новую короткую ссылку
     * POST /api/shortlinks
     */
    @PostMapping
    public ResponseEntity<CreateShortLinkResponse> createShortLink(
            @Valid @RequestBody CreateShortLinkRequest request) {
        try {
            ShortLink shortLink = shortLinkService.createShortLink(
                    request.getOriginalUrl(),
                    request.getMaxClicks(),
                    request.getTtlHours(),
                    request.getUserId()
            );

            String shortUrl = appConfig.getDomain() + "/" + shortLink.getShortCode();
            CreateShortLinkResponse response = new CreateShortLinkResponse(
                    shortUrl,
                    shortLink.getShortCode(),
                    shortLink.getUserId()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Получает информацию о короткой ссылке по коду
     * GET /api/shortlinks/{shortCode}
     */
    @GetMapping("/{shortCode}")
    public ResponseEntity<ShortLinkInfoResponse> getShortLinkInfo(@PathVariable String shortCode) {
        Optional<ShortLink> shortLinkOpt = shortLinkService.getShortLinkByCode(shortCode);
        
        if (shortLinkOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ShortLink shortLink = shortLinkOpt.get();
        String shortUrl = appConfig.getDomain() + "/" + shortLink.getShortCode();
        
        ShortLinkInfoResponse response = new ShortLinkInfoResponse(
                shortLink.getOriginalUrl(),
                shortLink.getShortCode(),
                shortUrl,
                shortLink.getUserId(),
                shortLink.getClickCount(),
                shortLink.getMaxClicks(),
                shortLink.getCreatedAt(),
                shortLink.getExpiresAt()
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Получает все короткие ссылки пользователя
     * GET /api/shortlinks/user/{userId}
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<ShortLinkInfoResponse>> getUserShortLinks(@PathVariable UUID userId) {
        List<ShortLink> shortLinks = shortLinkService.getUserShortLinks(userId);
        
        List<ShortLinkInfoResponse> responses = shortLinks.stream()
                .map(link -> {
                    String shortUrl = appConfig.getDomain() + "/" + link.getShortCode();
                    return new ShortLinkInfoResponse(
                            link.getOriginalUrl(),
                            link.getShortCode(),
                            shortUrl,
                            link.getUserId(),
                            link.getClickCount(),
                            link.getMaxClicks(),
                            link.getCreatedAt(),
                            link.getExpiresAt()
                    );
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }

    /**
     * Удаляет короткую ссылку (только если она принадлежит пользователю)
     * DELETE /api/shortlinks/{shortCode}?userId={userId}
     */
    @DeleteMapping("/{shortCode}")
    public ResponseEntity<Void> deleteShortLink(
            @PathVariable String shortCode,
            @RequestParam UUID userId) {
        boolean deleted = shortLinkService.deleteShortLink(shortCode, userId);
        
        if (deleted) {
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}

