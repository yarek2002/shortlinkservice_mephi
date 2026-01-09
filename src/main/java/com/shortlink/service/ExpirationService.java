package com.shortlink.service;

import com.shortlink.model.ShortLink;
import com.shortlink.repository.ShortLinkRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Сервис для автоматического удаления истекших ссылок
 */
@Service
public class ExpirationService {

    private static final Logger logger = LoggerFactory.getLogger(ExpirationService.class);

    private final ShortLinkRepository shortLinkRepository;
    private final WebhookService webhookService;

    @Autowired
    public ExpirationService(ShortLinkRepository shortLinkRepository, WebhookService webhookService) {
        this.shortLinkRepository = shortLinkRepository;
        this.webhookService = webhookService;
    }

    /**
     * Запускается каждые 5 минут для удаления истекших ссылок
     */
    @Scheduled(fixedRate = 300000) // 5 минут в миллисекундах
    @Transactional
    public void deleteExpiredLinks() {
        LocalDateTime now = LocalDateTime.now();
        logger.info("Starting cleanup of expired links at {}", now);

        List<ShortLink> expiredLinks = shortLinkRepository.findExpiredLinks(now);
        
        if (expiredLinks.isEmpty()) {
            logger.debug("No expired links found");
            return;
        }

        logger.info("Found {} expired links to delete", expiredLinks.size());

        // Отправляем уведомления перед удалением
        for (ShortLink link : expiredLinks) {
            try {
                webhookService.notifyExpired(link);
            } catch (Exception e) {
                logger.error("Error sending expiration notification for link {}: {}", 
                        link.getShortCode(), e.getMessage());
            }
        }

        // Удаляем истекшие ссылки
        int deletedCount = expiredLinks.size();
        shortLinkRepository.deleteAll(expiredLinks);

        logger.info("Deleted {} expired links", deletedCount);
    }
}

