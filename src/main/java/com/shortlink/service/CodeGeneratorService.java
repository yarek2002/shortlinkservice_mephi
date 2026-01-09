package com.shortlink.service;

import com.shortlink.repository.ShortLinkRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Random;

@Service
public class CodeGeneratorService {

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_RETRIES = 10;

    private final Random random = new Random();
    private final ShortLinkRepository shortLinkRepository;

    @Autowired
    public CodeGeneratorService(ShortLinkRepository shortLinkRepository) {
        this.shortLinkRepository = shortLinkRepository;
    }

    /**
     * Генерирует уникальный короткий код для ссылки
     * @return уникальный короткий код
     * @throws RuntimeException если не удалось сгенерировать уникальный код после MAX_RETRIES попыток
     */
    public String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
            String code = generateRandomCode();
            if (!shortLinkRepository.existsByShortCode(code)) {
                return code;
            }
        }
        throw new RuntimeException("Failed to generate unique code after " + MAX_RETRIES + " attempts");
    }

    /**
     * Генерирует случайный код заданной длины
     * @return случайный код
     */
    private String generateRandomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int index = random.nextInt(CHARACTERS.length());
            code.append(CHARACTERS.charAt(index));
        }
        return code.toString();
    }
}

