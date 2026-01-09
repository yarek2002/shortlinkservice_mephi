# Руководство по тестированию

Этот документ описывает все тесты, созданные для проверки функциональности сервиса сокращения ссылок.

## Запуск тестов

```bash
mvn test
```

Для запуска конкретного теста:
```bash
mvn test -Dtest=ShortLinkIntegrationTest
```

## Покрытие тестами

### 1. Уникальность ссылок для разных пользователей

**Тест:** `ShortLinkIntegrationTest.testUniqueLinksForDifferentUsers()`

Проверяет, что один и тот же URL, сокращенный разными пользователями, генерирует уникальные короткие коды.

**Что тестируется:**
- Создание ссылок для разных пользователей с одинаковым URL
- Убеждение, что shortCode различается
- Проверка, что userId корректно сохраняется

### 2. Блокировка при исчерпании лимита переходов

**Тесты:**
- `ShortLinkIntegrationTest.testClickLimitBlocking()` - интеграционный тест
- `ShortLinkServiceTest.testProcessClick_LimitReached()` - unit тест
- `RedirectControllerTest.testRedirect_LimitReached()` - тест контроллера

Проверяет, что после достижения максимального количества переходов ссылка блокируется.

**Что тестируется:**
- Успешные переходы до достижения лимита
- Блокировка после достижения лимита
- Корректность счетчика переходов

### 3. Удаление истекших ссылок с разными TTL

**Тесты:**
- `ExpirationServiceIntegrationTest.testExpiredLinksDeletion()` - основной тест
- `ExpirationServiceIntegrationTest.testExpiredLinksDeletion_WithDifferentTtl()` - тест с разными TTL
- `ShortLinkIntegrationTest.testExpirationWithDifferentTtl()` - тест создания с разными TTL
- `ShortLinkIntegrationTest.testExpiredLinkBlocking()` - тест блокировки истекших ссылок

Проверяет автоматическое удаление истекших ссылок и работу с различными временными интервалами.

**Что тестируется:**
- Создание ссылок с TTL = 1 час, 24 часа, 7 дней
- Автоматическое удаление истекших ссылок
- Сохранение активных ссылок
- Блокировка доступа к истекшим ссылкам

### 4. Webhook уведомления

**Тесты:**
- `WebhookNotificationTest.testWebhookOnExpiration()` - уведомление об истечении
- `ExpirationServiceIntegrationTest.testExpiredLinksDeletion()` - проверка вызова webhook при удалении
- `ExpirationServiceTest.testDeleteExpiredLinks_WithExpiredLinks()` - unit тест сервиса

Проверяет отправку webhook уведомлений при достижении лимита и истечении срока.

**Что тестируется:**
- Вызов webhook при истечении срока ссылки
- Вызов webhook при достижении лимита переходов (через контроллер)
- Отсутствие webhook для валидных ссылок

## Структура тестов

### Unit тесты

**Пакет:** `com.shortlink.service`

- `ShortLinkServiceTest` - тесты основного сервиса
- `CodeGeneratorServiceTest` - тесты генератора кодов
- `ExpirationServiceTest` - тесты сервиса удаления

### Integration тесты

**Пакет:** `com.shortlink.integration`

- `ShortLinkIntegrationTest` - основные интеграционные тесты
- `WebhookNotificationTest` - тесты webhook уведомлений
- `ExpirationServiceIntegrationTest` - тесты автоматического удаления

### Controller тесты

**Пакет:** `com.shortlink.controller`

- `ShortLinkControllerTest` - тесты REST API
- `RedirectControllerTest` - тесты редиректа

## Примеры тестовых сценариев

### Сценарий 1: Уникальность для разных пользователей

```java
UUID user1 = UUID.randomUUID();
UUID user2 = UUID.randomUUID();
String sameUrl = "https://example.com";

ShortLink link1 = service.createShortLink(sameUrl, null, null, user1);
ShortLink link2 = service.createShortLink(sameUrl, null, null, user2);

// Убеждаемся, что коды разные
assertNotEquals(link1.getShortCode(), link2.getShortCode());
```

### Сценарий 2: Лимит переходов

```java
ShortLink link = service.createShortLink(url, 3, null, userId);

// Первые 3 перехода успешны
for (int i = 0; i < 3; i++) {
    assertTrue(service.processClick(code).isPresent());
}

// 4-й переход блокирован
assertFalse(service.processClick(code).isPresent());
```

### Сценарий 3: Разные TTL

```java
// Ссылка с TTL = 1 час
ShortLink link1h = service.createShortLink(url, null, 1, userId);

// Ссылка с TTL = 24 часа (дефолт)
ShortLink link24h = service.createShortLink(url, null, null, userId);

// Проверяем время истечения
assertTrue(link1h.getExpiresAt().isBefore(link24h.getExpiresAt()));
```

### Сценарий 4: Автоматическое удаление

```java
// Создаем истекшую ссылку
ShortLink expired = service.createShortLink(url, null, 1, userId);
expired.setExpiresAt(LocalDateTime.now().minusHours(1));
repository.save(expired);

// Запускаем удаление
expirationService.deleteExpiredLinks();

// Проверяем, что ссылка удалена
assertFalse(repository.findByShortCode(expired.getShortCode()).isPresent());
```

## Конфигурация для тестов

Тесты используют H2 in-memory базу данных (настроено в `application-test.properties`):
- Автоматическое создание/удаление схемы
- Изоляция тестов через `@Transactional`
- Отключение scheduled задач

## Покрытие функциональности

✅ Создание коротких ссылок  
✅ Уникальность ссылок для разных пользователей  
✅ Лимит переходов и блокировка  
✅ Время жизни ссылок (TTL)  
✅ Автоматическое удаление истекших ссылок  
✅ Webhook уведомления  
✅ REST API endpoints  
✅ HTTP редирект  
✅ Валидация URL  
✅ Управление ссылками пользователя  

## Запуск всех тестов

```bash
# Запуск всех тестов
mvn clean test

# Запуск с отчетом о покрытии (требует плагин JaCoCo)
mvn clean test jacoco:report
```

## Результаты тестирования

После запуска тестов вы должны увидеть:
- Все тесты проходят успешно
- Покрытие основных сценариев использования
- Проверка граничных случаев
- Валидация бизнес-логики

