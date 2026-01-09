package com.shortlink.console;

import com.shortlink.service.ShortLinkService;
import com.shortlink.service.WebhookService;
import com.shortlink.model.ShortLink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.awt.Desktop;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Консольное приложение для обработки переходов по коротким ссылкам
 * Использование: java -jar app.jar <shortCode>
 */
@Component
public class LinkRedirector implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(LinkRedirector.class);

    private final ShortLinkService shortLinkService;
    private final WebhookService webhookService;

    @Autowired
    public LinkRedirector(ShortLinkService shortLinkService, WebhookService webhookService) {
        this.shortLinkService = shortLinkService;
        this.webhookService = webhookService;
    }

    @Override
    public void run(String... args) {
        if (args.length == 0) {
            logger.info("Usage: java -jar app.jar <shortCode>");
            logger.info("Or use REST API to create short links");
            return;
        }

        String shortCode = args[0];
        logger.info("Processing redirect for short code: {}", shortCode);

        // Получаем информацию о ссылке
        Optional<ShortLink> shortLinkOpt = shortLinkService.getShortLinkByCode(shortCode);
        
        if (shortLinkOpt.isEmpty()) {
            logger.error("Short link not found: {}", shortCode);
            System.exit(1);
            return;
        }

        ShortLink shortLink = shortLinkOpt.get();

        // Проверка истечения срока
        if (shortLinkService.isExpired(shortLink)) {
            logger.warn("Short link expired: {}", shortCode);
            webhookService.notifyExpired(shortLink);
            System.exit(1);
            return;
        }

        // Проверка лимита переходов
        if (shortLinkService.isLimitReached(shortLink)) {
            logger.warn("Click limit reached for short link: {}", shortCode);
            webhookService.notifyLimitReached(shortLink);
            System.exit(1);
            return;
        }

        // Обработка перехода
        Optional<String> originalUrlOpt = shortLinkService.processClick(shortCode);
        
        if (originalUrlOpt.isEmpty()) {
            logger.error("Failed to process click for short code: {}", shortCode);
            System.exit(1);
            return;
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

        // Открываем браузер
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(originalUrl));
                logger.info("Browser opened successfully");
            } else {
                logger.error("Desktop browsing is not supported on this platform");
                System.out.println("Please open this URL manually: " + originalUrl);
            }
        } catch (Exception e) {
            logger.error("Error opening browser: {}", e.getMessage());
            System.out.println("Please open this URL manually: " + originalUrl);
            System.exit(1);
        }
    }
}

