package com.shortlink.controller;

import com.shortlink.service.ShortLinkService;
import com.shortlink.service.WebhookService;
import com.shortlink.model.ShortLink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Контроллер для обработки переходов по коротким ссылкам через браузер
 */
@RestController
public class RedirectController {

    private static final Logger logger = LoggerFactory.getLogger(RedirectController.class);

    private final ShortLinkService shortLinkService;
    private final WebhookService webhookService;

    @Autowired
    public RedirectController(ShortLinkService shortLinkService, WebhookService webhookService) {
        this.shortLinkService = shortLinkService;
        this.webhookService = webhookService;
    }

    /**
     * Обрабатывает переход по короткой ссылке и выполняет редирект
     * GET /{shortCode}
     */
    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode) {
        logger.info("Processing redirect for short code: {}", shortCode);

        Optional<ShortLink> shortLinkOpt = shortLinkService.getShortLinkByCode(shortCode);

        if (shortLinkOpt.isEmpty()) {
            logger.warn("Short link not found: {}", shortCode);
            return ResponseEntity.notFound().build();
        }

        ShortLink shortLink = shortLinkOpt.get();

        // Проверка истечения срока
        if (shortLinkService.isExpired(shortLink)) {
            logger.warn("Short link expired: {}", shortCode);
            webhookService.notifyExpired(shortLink);
            return ResponseEntity.status(HttpStatus.GONE).build();
        }

        // Проверка лимита переходов
        if (shortLinkService.isLimitReached(shortLink)) {
            logger.warn("Click limit reached for short link: {}", shortCode);
            webhookService.notifyLimitReached(shortLink);
            return ResponseEntity.status(HttpStatus.GONE).build();
        }

        // Обработка перехода
        Optional<String> originalUrlOpt = shortLinkService.processClick(shortCode);

        if (originalUrlOpt.isEmpty()) {
            logger.error("Failed to process click for short code: {}", shortCode);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        String originalUrl = originalUrlOpt.get();
        logger.info("Redirecting to: {}", originalUrl);

        // Проверяем, достигнут ли лимит после инкремента
        Optional<ShortLink> updatedLinkOpt = shortLinkService.getShortLinkByCode(shortCode);
        if (updatedLinkOpt.isPresent()) {
            ShortLink updatedLink = updatedLinkOpt.get();
            if (shortLinkService.isLimitReached(updatedLink)) {
                logger.info("Click limit reached after this click");
                webhookService.notifyLimitReached(updatedLink);
            }
        }

        // Выполняем редирект
        return ResponseEntity.status(HttpStatus.FOUND)
                .header("Location", originalUrl)
                .build();
    }
}

