# Проверка функциональности сервиса

Данный документ подтверждает, что сервис умеет выполнять все требуемые функции.

## ✅ 1. Принимать длинные URL и возвращать уникальные короткие ссылки

### Реализация:
- **Endpoint:** `POST /api/shortlinks` в `ShortLinkController`
- **Метод:** `createShortLink()` в `ShortLinkService`
- **Генератор кодов:** `CodeGeneratorService.generateUniqueCode()`

### Проверка:
```java
// ShortLinkController.java:37-59
@PostMapping
public ResponseEntity<CreateShortLinkResponse> createShortLink(
        @Valid @RequestBody CreateShortLinkRequest request) {
    ShortLink shortLink = shortLinkService.createShortLink(
            request.getOriginalUrl(),
            request.getMaxClicks(),
            request.getTtlHours(),
            request.getUserId()
    );
    // Возвращает уникальный shortCode
}
```

**Уникальность обеспечивается:**
- `CodeGeneratorService` генерирует случайный 6-символьный код
- Проверка уникальности через `shortLinkRepository.existsByShortCode()`
- Retry механизм при коллизиях (до 10 попыток)

**Тесты:**
- `ShortLinkIntegrationTest.testUniqueLinksForDifferentUsers()` - проверяет уникальность для разных пользователей
- `CodeGeneratorServiceTest` - проверяет генерацию уникальных кодов

**Статус:** ✅ РЕАЛИЗОВАНО

---

## ✅ 2. Обрабатывать лимит переходов и блокировать ссылку после достижения лимита

### Реализация:
- **Метод:** `processClick()` в `ShortLinkService`
- **Проверка лимита:** `isLimitReached()` в `ShortLinkService`
- **Блокировка:** В `RedirectController` и `LinkRedirector`

### Проверка:
```java
// ShortLinkService.java:130-150
@Transactional
public Optional<String> processClick(String shortCode) {
    // Проверка лимита переходов
    if (shortLink.getMaxClicks() != null && 
        shortLink.getClickCount() >= shortLink.getMaxClicks()) {
        return Optional.empty(); // Блокировка
    }
    
    // Увеличение счетчика
    shortLink.setClickCount(shortLink.getClickCount() + 1);
    return Optional.of(shortLink.getOriginalUrl());
}
```

**Логика блокировки:**
1. Проверка `clickCount >= maxClicks` (если maxClicks задан)
2. Если лимит достигнут - возвращается `Optional.empty()`
3. В контроллерах возвращается HTTP 410 (GONE)
4. Отправляется webhook уведомление

**Тесты:**
- `ShortLinkIntegrationTest.testClickLimitBlocking()` - проверяет блокировку после лимита
- `RedirectControllerTest.testRedirect_LimitReached()` - проверяет HTTP ответ при лимите
- `ShortLinkServiceTest.testProcessClick_LimitReached()` - unit тест

**Статус:** ✅ РЕАЛИЗОВАНО

---

## ✅ 3. Удалять «протухшие» ссылки по истечении времени

### Реализация:
- **Сервис:** `ExpirationService` с `@Scheduled` задачей
- **Метод:** `deleteExpiredLinks()` запускается каждые 5 минут
- **Запрос:** `findExpiredLinks()` в `ShortLinkRepository`

### Проверка:
```java
// ExpirationService.java:35-65
@Scheduled(fixedRate = 300000) // 5 минут
@Transactional
public void deleteExpiredLinks() {
    List<ShortLink> expiredLinks = shortLinkRepository.findExpiredLinks(now);
    
    // Отправляем уведомления
    for (ShortLink link : expiredLinks) {
        webhookService.notifyExpired(link);
    }
    
    // Удаляем истекшие ссылки
    shortLinkRepository.deleteAll(expiredLinks);
}
```

**Логика удаления:**
1. Scheduled задача запускается каждые 5 минут
2. Находит ссылки с `expiresAt < now()`
3. Отправляет webhook уведомления
4. Удаляет ссылки из базы данных

**TTL настраивается:**
- По умолчанию: 24 часа (из `application.properties`)
- При создании: можно задать `ttlHours` в запросе

**Тесты:**
- `ExpirationServiceIntegrationTest.testExpiredLinksDeletion()` - проверяет удаление
- `ExpirationServiceIntegrationTest.testExpiredLinksDeletion_WithDifferentTtl()` - разные TTL
- `ShortLinkIntegrationTest.testExpiredLinkBlocking()` - блокировка доступа к истекшим

**Статус:** ✅ РЕАЛИЗОВАНО

---

## ✅ 4. Уведомлять пользователя о недоступности ссылки

### Реализация:
- **Сервис:** `WebhookService` с асинхронной отправкой
- **События:** `LIMIT_REACHED` и `EXPIRED`
- **Вызовы:** В `RedirectController` и `ExpirationService`

### Проверка:
```java
// WebhookService.java:40-44, 50-54
@Async
public void notifyLimitReached(ShortLink shortLink) {
    Map<String, Object> payload = createPayload("LIMIT_REACHED", shortLink);
    sendWebhook(payload, "limit reached...");
}

@Async
public void notifyExpired(ShortLink shortLink) {
    Map<String, Object> payload = createPayload("EXPIRED", shortLink);
    sendWebhook(payload, "expired...");
}
```

**Места вызова:**
1. **При достижении лимита:**
   - `RedirectController.redirect()` - строка 61, 82
   - `LinkRedirector.run()` - строка 68, 91

2. **При истечении срока:**
   - `RedirectController.redirect()` - строка 54
   - `LinkRedirector.run()` - строка 60
   - `ExpirationService.deleteExpiredLinks()` - строка 53

**Формат уведомления:**
```json
{
  "event": "LIMIT_REACHED" | "EXPIRED",
  "shortCode": "ABC123",
  "userId": "uuid",
  "originalUrl": "https://...",
  "clickCount": 10,
  "maxClicks": 10,
  "timestamp": "2024-01-01T12:00:00"
}
```

**Особенности:**
- Асинхронная отправка через `@Async`
- Retry механизм (до 3 попыток)
- Exponential backoff при ошибках
- Логирование всех операций

**Тесты:**
- `WebhookNotificationTest.testWebhookOnExpiration()` - уведомление об истечении
- `WebhookNotificationTest.testWebhookOnLimitReached()` - уведомление о лимите
- `ExpirationServiceIntegrationTest` - проверяет вызов webhook при удалении

**Статус:** ✅ РЕАЛИЗОВАНО

---

## ✅ 5. Управляться через консоль, включая переходы по сокращенным ссылкам

### Реализация:
- **Класс:** `LinkRedirector` реализует `CommandLineRunner`
- **Использование:** `java -jar app.jar <shortCode>`
- **Функция:** Открывает браузер через `Desktop.getDesktop().browse()`

### Проверка:
```java
// LinkRedirector.java:35-109
@Component
public class LinkRedirector implements CommandLineRunner {
    
    @Override
    public void run(String... args) {
        String shortCode = args[0];
        
        // Проверка валидности ссылки
        Optional<ShortLink> shortLinkOpt = shortLinkService.getShortLinkByCode(shortCode);
        
        // Проверка истечения срока
        if (shortLinkService.isExpired(shortLink)) {
            webhookService.notifyExpired(shortLink);
            System.exit(1);
        }
        
        // Проверка лимита
        if (shortLinkService.isLimitReached(shortLink)) {
            webhookService.notifyLimitReached(shortLink);
            System.exit(1);
        }
        
        // Обработка перехода
        Optional<String> originalUrl = shortLinkService.processClick(shortCode);
        
        // Открытие браузера
        Desktop.getDesktop().browse(new URI(originalUrl));
    }
}
```

**Функциональность:**
1. ✅ Принимает shortCode из аргументов командной строки
2. ✅ Проверяет существование ссылки
3. ✅ Проверяет истечение срока и лимит переходов
4. ✅ Увеличивает счетчик переходов
5. ✅ Открывает браузер с оригинальным URL
6. ✅ Отправляет webhook уведомления при необходимости
7. ✅ Выводит сообщения об ошибках в консоль

**Использование:**
```bash
# Создание ссылки через REST API
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{"originalUrl": "https://example.com", "maxClicks": 5}'

# Переход по ссылке через консоль
java -jar shortlink-service-1.0.0.jar ABC123
```

**Статус:** ✅ РЕАЛИЗОВАНО

---

## Итоговая проверка

| Функция | Статус | Реализация | Тесты |
|---------|--------|------------|-------|
| Принимать длинные URL и возвращать уникальные короткие ссылки | ✅ | `ShortLinkController`, `CodeGeneratorService` | ✅ |
| Обрабатывать лимит переходов и блокировать ссылку | ✅ | `ShortLinkService.processClick()`, `RedirectController` | ✅ |
| Удалять «протухшие» ссылки по истечении времени | ✅ | `ExpirationService` с `@Scheduled` | ✅ |
| Уведомлять пользователя о недоступности ссылки | ✅ | `WebhookService` с асинхронной отправкой | ✅ |
| Управляться через консоль, включая переходы | ✅ | `LinkRedirector` с `CommandLineRunner` | ✅ |

## Дополнительные возможности

Помимо основных требований, сервис также поддерживает:

- ✅ REST API для управления ссылками (GET, POST, DELETE)
- ✅ HTTP редирект для браузера (GET /{shortCode})
- ✅ Настройка TTL при создании ссылки
- ✅ Получение информации о ссылке
- ✅ Получение всех ссылок пользователя
- ✅ Удаление ссылок (только создателем)
- ✅ Валидация URL
- ✅ Автоматическое создание пользователей (UUID)
- ✅ Логирование всех операций

## Заключение

**Все требуемые функции реализованы и протестированы.** ✅

Сервис готов к использованию и полностью соответствует техническому заданию.

