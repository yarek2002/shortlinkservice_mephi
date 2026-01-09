package com.shortlink.service;

import com.shortlink.config.AppConfig;
import com.shortlink.model.ShortLink;
import com.shortlink.model.User;
import com.shortlink.repository.ShortLinkRepository;
import com.shortlink.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ShortLinkService {

    private final ShortLinkRepository shortLinkRepository;
    private final UserRepository userRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final AppConfig appConfig;

    @Autowired
    public ShortLinkService(
            ShortLinkRepository shortLinkRepository,
            UserRepository userRepository,
            CodeGeneratorService codeGeneratorService,
            AppConfig appConfig) {
        this.shortLinkRepository = shortLinkRepository;
        this.userRepository = userRepository;
        this.codeGeneratorService = codeGeneratorService;
        this.appConfig = appConfig;
    }

    /**
     * Создает короткую ссылку для пользователя
     * @param originalUrl исходный URL
     * @param maxClicks максимальное количество переходов (может быть null)
     * @param ttlHours время жизни ссылки в часах (если null, используется значение по умолчанию)
     * @param userId UUID пользователя (если null, создается новый пользователь)
     * @return созданная короткая ссылка
     * @throws IllegalArgumentException если URL невалидный
     */
    @Transactional
    public ShortLink createShortLink(String originalUrl, Integer maxClicks, Integer ttlHours, UUID userId) {
        // Валидация URL
        validateUrl(originalUrl);

        // Получение или создание пользователя
        User user;
        if (userId != null) {
            user = userRepository.findById(userId)
                    .orElseGet(() -> {
                        User newUser = new User();
                        newUser.setId(userId);
                        return userRepository.save(newUser);
                    });
        } else {
            user = new User();
            user = userRepository.save(user);
        }

        // Генерация уникального кода
        String shortCode = codeGeneratorService.generateUniqueCode();

        // Создание короткой ссылки
        ShortLink shortLink = new ShortLink();
        shortLink.setOriginalUrl(originalUrl);
        shortLink.setShortCode(shortCode);
        shortLink.setUserId(user.getId());
        shortLink.setMaxClicks(maxClicks);
        shortLink.setClickCount(0);
        shortLink.setCreatedAt(LocalDateTime.now());
        int hoursToAdd = (ttlHours != null) ? ttlHours : appConfig.getDefaultTtlHours();
        shortLink.setExpiresAt(LocalDateTime.now().plusHours(hoursToAdd));

        return shortLinkRepository.save(shortLink);
    }

    /**
     * Получает информацию о короткой ссылке по коду
     * @param shortCode короткий код
     * @return Optional с информацией о ссылке
     */
    public Optional<ShortLink> getShortLinkByCode(String shortCode) {
        return shortLinkRepository.findByShortCode(shortCode);
    }

    /**
     * Получает все ссылки пользователя
     * @param userId UUID пользователя
     * @return список ссылок пользователя
     */
    public List<ShortLink> getUserShortLinks(UUID userId) {
        return shortLinkRepository.findByUserId(userId);
    }

    /**
     * Удаляет короткую ссылку (только если она принадлежит пользователю)
     * @param shortCode короткий код
     * @param userId UUID пользователя
     * @return true если ссылка была удалена, false если не найдена или не принадлежит пользователю
     */
    @Transactional
    public boolean deleteShortLink(String shortCode, UUID userId) {
        Optional<ShortLink> shortLinkOpt = shortLinkRepository.findByShortCode(shortCode);
        if (shortLinkOpt.isPresent()) {
            ShortLink shortLink = shortLinkOpt.get();
            if (shortLink.getUserId().equals(userId)) {
                shortLinkRepository.delete(shortLink);
                return true;
            }
        }
        return false;
    }

    /**
     * Обрабатывает переход по короткой ссылке
     * Проверяет валидность, увеличивает счетчик и возвращает оригинальный URL
     * @param shortCode короткий код
     * @return Optional с оригинальным URL, если ссылка валидна
     */
    @Transactional
    public Optional<String> processClick(String shortCode) {
        Optional<ShortLink> shortLinkOpt = shortLinkRepository.findByShortCode(shortCode);
        
        if (shortLinkOpt.isEmpty()) {
            return Optional.empty();
        }

        ShortLink shortLink = shortLinkOpt.get();
        LocalDateTime now = LocalDateTime.now();

        // Проверка истечения срока
        if (shortLink.getExpiresAt().isBefore(now)) {
            return Optional.empty();
        }

        // Проверка лимита переходов
        if (shortLink.getMaxClicks() != null && shortLink.getClickCount() >= shortLink.getMaxClicks()) {
            return Optional.empty();
        }

        // Увеличение счетчика
        shortLink.setClickCount(shortLink.getClickCount() + 1);
        shortLinkRepository.save(shortLink);

        return Optional.of(shortLink.getOriginalUrl());
    }

    /**
     * Проверяет, достигнут ли лимит переходов для ссылки
     * @param shortLink короткая ссылка
     * @return true если лимит достигнут
     */
    public boolean isLimitReached(ShortLink shortLink) {
        if (shortLink.getMaxClicks() == null) {
            return false;
        }
        return shortLink.getClickCount() >= shortLink.getMaxClicks();
    }

    /**
     * Проверяет, истек ли срок действия ссылки
     * @param shortLink короткая ссылка
     * @return true если срок истек
     */
    public boolean isExpired(ShortLink shortLink) {
        return shortLink.getExpiresAt().isBefore(LocalDateTime.now());
    }

    /**
     * Валидирует URL
     * @param url URL для валидации
     * @throws IllegalArgumentException если URL невалидный
     */
    private void validateUrl(String url) {
        try {
            URI uri = new URI(url);
            if (uri.getScheme() == null || uri.getHost() == null) {
                throw new IllegalArgumentException("Invalid URL: scheme and host are required");
            }
            if (!uri.getScheme().equals("http") && !uri.getScheme().equals("https")) {
                throw new IllegalArgumentException("Invalid URL: only http and https schemes are allowed");
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid URL format: " + e.getMessage(), e);
        }
    }
}

