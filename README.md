# Сервис сокращения ссылок

Сервис для сокращения URL с поддержкой лимитов переходов, времени жизни ссылок и webhook-уведомлений.

## Функциональность

- ✅ Создание коротких ссылок из длинных URL
- ✅ Уникальные ссылки для каждого пользователя (UUID)
- ✅ Лимит переходов по ссылке
- ✅ Автоматическое удаление истекших ссылок (TTL = 24 часа по умолчанию)
- ✅ Webhook-уведомления о достижении лимита или истечении срока
- ✅ REST API для управления ссылками
- ✅ Консольное приложение для обработки переходов
- ✅ HTTP редирект для браузера

## Технологии

- Java 17
- Spring Boot 3.2.0
- MySQL
- Maven
- Lombok

## Требования

- Java 17 или выше
- Maven 3.6+
- MySQL 5.7+ или 8.0+
- (Опционально) Webhook endpoint для получения уведомлений

## Установка и настройка

### 1. Клонирование и сборка

```bash
# Клонируйте репозиторий (если используется Git)
git clone <repository-url>
cd shortlink_service

# Соберите проект
mvn clean install
```

### 2. Настройка базы данных

Убедитесь, что MySQL установлен и запущен. Создайте базу данных:

```sql
CREATE DATABASE IF NOT EXISTS shortlink_db;
```

Или база будет создана автоматически при первом запуске (если используется `createDatabaseIfNotExist=true`).

### 3. Конфигурация

Отредактируйте `src/main/resources/application.properties`:

```properties
# База данных
spring.datasource.url=jdbc:mysql://localhost:3306/shortlink_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
spring.datasource.username=root
spring.datasource.password=your_password

# Домен для коротких ссылок
shortlink.domain=http://localhost:8080

# Время жизни ссылки по умолчанию (в часах)
shortlink.default-ttl-hours=24

# URL для webhook уведомлений
shortlink.webhook.url=http://localhost:8080/api/webhooks/notify
```

### 4. Запуск приложения

```bash
mvn spring-boot:run
```

Или соберите JAR и запустите:

```bash
mvn clean package
java -jar target/shortlink-service-1.0.0.jar
```

Приложение запустится на `http://localhost:8080`

## Как пользоваться сервисом

### Создание короткой ссылки

#### Через REST API (рекомендуется)

**POST** `/api/shortlinks`

```bash
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.baeldung.com/java-9-http-client",
    "maxClicks": 10,
    "ttlHours": 24,
    "userId": "550e8400-e29b-41d4-a716-446655440000"
  }'
```

**Параметры запроса:**
- `originalUrl` (обязательный) - длинный URL для сокращения
- `maxClicks` (опциональный) - максимальное количество переходов
- `ttlHours` (опциональный) - время жизни ссылки в часах (по умолчанию 24)
- `userId` (опциональный) - UUID пользователя (если не указан, создается новый)

**Пример ответа:**
```json
{
  "shortUrl": "http://localhost:8080/3DZHeG",
  "shortCode": "3DZHeG",
  "userId": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Пример без userId (автоматическая генерация):**
```bash
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.example.com",
    "maxClicks": 5
  }'
```

### Переход по короткой ссылке

#### Способ 1: Через браузер (HTTP редирект)

Просто откройте в браузере:
```
http://localhost:8080/3DZHeG
```

Браузер автоматически перенаправится на оригинальный URL.

#### Способ 2: Через консольное приложение

```bash
java -jar target/shortlink-service-1.0.0.jar 3DZHeG
```

Это откроет браузер с оригинальным URL автоматически.

**Примечание:** Консольное приложение работает только если приложение запущено и доступна база данных.

### Получение информации о ссылке

**GET** `/api/shortlinks/{shortCode}`

```bash
curl http://localhost:8080/api/shortlinks/3DZHeG
```

**Ответ:**
```json
{
  "originalUrl": "https://www.example.com",
  "shortCode": "3DZHeG",
  "shortUrl": "http://localhost:8080/3DZHeG",
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "clickCount": 5,
  "maxClicks": 10,
  "createdAt": "2024-01-01T12:00:00",
  "expiresAt": "2024-01-02T12:00:00"
}
```

### Получение всех ссылок пользователя

**GET** `/api/shortlinks/user/{userId}`

```bash
curl http://localhost:8080/api/shortlinks/user/550e8400-e29b-41d4-a716-446655440000
```

**Ответ:** Массив всех ссылок пользователя

### Удаление ссылки

**DELETE** `/api/shortlinks/{shortCode}?userId={userId}`

```bash
curl -X DELETE "http://localhost:8080/api/shortlinks/3DZHeG?userId=550e8400-e29b-41d4-a716-446655440000"
```

**Примечание:** Удалить ссылку может только её создатель (по userId).

## Поддерживаемые команды

### REST API Endpoints

| Метод | Endpoint | Описание |
|-------|----------|----------|
| `POST` | `/api/shortlinks` | Создать короткую ссылку |
| `GET` | `/api/shortlinks/{shortCode}` | Получить информацию о ссылке |
| `GET` | `/api/shortlinks/user/{userId}` | Получить все ссылки пользователя |
| `DELETE` | `/api/shortlinks/{shortCode}?userId={userId}` | Удалить ссылку |
| `GET` | `/{shortCode}` | Переход по короткой ссылке (HTTP редирект) |

### Консольные команды

```bash
# Запуск приложения
mvn spring-boot:run

# Сборка проекта
mvn clean package

# Запуск JAR файла
java -jar target/shortlink-service-1.0.0.jar

# Переход по ссылке через консоль
java -jar target/shortlink-service-1.0.0.jar <shortCode>
```

### Примеры использования

#### Пример 1: Создание ссылки с лимитом переходов

```bash
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.example.com",
    "maxClicks": 3
  }'
```

После 3 переходов ссылка будет заблокирована.

#### Пример 2: Создание ссылки с кастомным TTL

```bash
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.example.com",
    "ttlHours": 1
  }'
```

Ссылка будет действительна только 1 час.

#### Пример 3: Создание ссылки для существующего пользователя

```bash
# Сохраните userId из первого запроса
USER_ID="550e8400-e29b-41d4-a716-446655440000"

# Создайте новую ссылку для того же пользователя
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d "{
    \"originalUrl\": \"https://www.example.com\",
    \"userId\": \"$USER_ID\"
  }"
```

#### Пример 4: Проверка уникальности для разных пользователей

```bash
# Пользователь 1
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.example.com",
    "userId": "user1-uuid"
  }'

# Пользователь 2 (тот же URL)
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.example.com",
    "userId": "user2-uuid"
  }'
```

Оба пользователя получат разные shortCode для одного и того же URL.

## Как протестировать код

### Запуск всех тестов

```bash
mvn test
```

### Запуск конкретного теста

```bash
# Unit тесты
mvn test -Dtest=ShortLinkServiceTest
mvn test -Dtest=CodeGeneratorServiceTest
mvn test -Dtest=ExpirationServiceTest

# Integration тесты
mvn test -Dtest=ShortLinkIntegrationTest
mvn test -Dtest=WebhookNotificationTest
mvn test -Dtest=ExpirationServiceIntegrationTest

# Controller тесты
mvn test -Dtest=ShortLinkControllerTest
mvn test -Dtest=RedirectControllerTest
```

### Запуск тестов с отчетом

```bash
mvn clean test
```

### Структура тестов

#### Unit тесты (`src/test/java/com/shortlink/service/`)

- **ShortLinkServiceTest** - тесты основного сервиса
  - Создание ссылок
  - Обработка переходов
  - Проверка лимитов
  - Проверка TTL
  - Удаление ссылок

- **CodeGeneratorServiceTest** - тесты генератора кодов
  - Генерация уникальных кодов
  - Обработка коллизий

- **ExpirationServiceTest** - тесты удаления истекших ссылок
  - Поиск истекших ссылок
  - Отправка уведомлений

#### Integration тесты (`src/test/java/com/shortlink/integration/`)

- **ShortLinkIntegrationTest** - основные интеграционные тесты
  - ✅ Уникальность ссылок для разных пользователей
  - ✅ Блокировка при исчерпании лимита
  - ✅ Разные TTL (1 час, 24 часа)
  - ✅ Блокировка истекших ссылок
  - ✅ Управление ссылками пользователя

- **WebhookNotificationTest** - тесты webhook уведомлений
  - Уведомление об истечении срока
  - Уведомление о достижении лимита

- **ExpirationServiceIntegrationTest** - тесты автоматического удаления
  - Удаление истекших ссылок
  - Работа с разными TTL
  - Проверка webhook уведомлений

#### Controller тесты (`src/test/java/com/shortlink/controller/`)

- **ShortLinkControllerTest** - тесты REST API
  - Создание ссылок
  - Получение информации
  - Удаление ссылок
  - Валидация запросов

- **RedirectControllerTest** - тесты HTTP редиректа
  - Успешный редирект
  - Блокировка истекших ссылок
  - Блокировка при достижении лимита

### Тестовые сценарии

#### Сценарий 1: Уникальность ссылок для разных пользователей

```bash
mvn test -Dtest=ShortLinkIntegrationTest#testUniqueLinksForDifferentUsers
```

Проверяет, что один и тот же URL для разных пользователей генерирует разные shortCode.

#### Сценарий 2: Блокировка при исчерпании лимита

```bash
mvn test -Dtest=ShortLinkIntegrationTest#testClickLimitBlocking
```

Проверяет, что после достижения maxClicks ссылка блокируется.

#### Сценарий 3: Удаление истекших ссылок

```bash
mvn test -Dtest=ExpirationServiceIntegrationTest#testExpiredLinksDeletion
```

Проверяет автоматическое удаление ссылок с истекшим сроком действия.

#### Сценарий 4: Webhook уведомления

```bash
mvn test -Dtest=WebhookNotificationTest
```

Проверяет отправку webhook уведомлений при истечении срока и достижении лимита.

### Ручное тестирование через REST API

#### 1. Создание ссылки

```bash
curl -X POST http://localhost:8080/api/shortlinks \
  -H "Content-Type: application/json" \
  -d '{
    "originalUrl": "https://www.example.com",
    "maxClicks": 2,
    "ttlHours": 1
  }'
```

Сохраните `shortCode` из ответа.

#### 2. Проверка информации о ссылке

```bash
curl http://localhost:8080/api/shortlinks/{shortCode}
```

#### 3. Переход по ссылке (через браузер)

Откройте: `http://localhost:8080/{shortCode}`

#### 4. Проверка счетчика переходов

```bash
curl http://localhost:8080/api/shortlinks/{shortCode}
```

Проверьте, что `clickCount` увеличился.

#### 5. Проверка блокировки после лимита

Повторите переход 2 раза. Третий переход должен быть заблокирован (HTTP 410).

#### 6. Проверка истечения срока

Создайте ссылку с `ttlHours: 1` и подождите 1 час. Попытка перехода должна вернуть HTTP 410.

### Конфигурация для тестов

Тесты используют H2 in-memory базу данных (настроено в `application-test.properties`):
- Автоматическое создание/удаление схемы
- Изоляция тестов через `@Transactional`
- Отключение scheduled задач

## Webhook уведомления

При достижении лимита переходов или истечении срока действия ссылки отправляется POST запрос на настроенный webhook URL:

**Формат уведомления:**
```json
{
  "event": "LIMIT_REACHED" | "EXPIRED",
  "shortCode": "3DZHeG",
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "originalUrl": "https://www.example.com",
  "clickCount": 10,
  "maxClicks": 10,
  "timestamp": "2024-01-01T12:00:00"
}
```

**События:**
- `LIMIT_REACHED` - достигнут лимит переходов
- `EXPIRED` - истек срок действия ссылки

## Автоматическое удаление истекших ссылок

Сервис автоматически удаляет истекшие ссылки каждые 5 минут через scheduled задачу. Перед удалением отправляются webhook-уведомления.

## Структура проекта

```
src/main/java/com/shortlink/
├── ShortlinkServiceApplication.java
├── config/
│   ├── AppConfig.java
│   └── AsyncConfig.java
├── model/
│   ├── User.java
│   └── ShortLink.java
├── repository/
│   ├── UserRepository.java
│   └── ShortLinkRepository.java
├── service/
│   ├── ShortLinkService.java
│   ├── CodeGeneratorService.java
│   ├── WebhookService.java
│   └── ExpirationService.java
├── controller/
│   ├── ShortLinkController.java
│   └── RedirectController.java
├── dto/
│   ├── CreateShortLinkRequest.java
│   ├── CreateShortLinkResponse.java
│   └── ShortLinkInfoResponse.java
└── console/
    └── LinkRedirector.java
```

## Дополнительная документация

- `TESTING.md` - подробное руководство по тестированию
- `FUNCTIONALITY_CHECK.md` - проверка всех функций сервиса

## Устранение неполадок

### Проблема: База данных не подключается

**Решение:** Проверьте настройки в `application.properties`:
- URL базы данных
- Имя пользователя и пароль
- Убедитесь, что MySQL запущен

### Проблема: Webhook не отправляется

**Решение:** 
- Проверьте URL в `application.properties`
- Убедитесь, что webhook endpoint доступен
- Проверьте логи приложения

### Проблема: Консольное приложение не открывает браузер

**Решение:**
- Убедитесь, что используется поддерживаемая ОС (Windows, macOS, Linux с GUI)
- Проверьте, что приложение запущено и доступна база данных
- URL будет выведен в консоль для ручного открытия

## Лицензия

Этот проект создан в учебных целях.
