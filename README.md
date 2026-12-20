# notification-service

Микросервис для отправки email-уведомлений пользователям при создании или удалении аккаунта.

Получает события от `user-service` через Apache Kafka, обрабатывает их и отправляет электронные письма. Также предоставляет собственный REST API для отправки уведомлений без использования Kafka. Регистрируется в Eureka, получает настройки от config-server и доступен клиентам через api-gateway.

## Стек

- Java 17
- Spring Boot 4.0.11
- Spring Cloud 2025.1.6 (Config Client, Netflix Eureka Client)
- Spring Web
- Spring Validation
- Spring Kafka (Kafka Consumer)
- Spring Boot Starter Mail
- springdoc-openapi (Swagger UI)
- Apache Kafka (в Docker, KRaft)
- SMTP (Gmail)
- JUnit 5
- Testcontainers
- GreenMail
- Awaitility

## Требования

- JDK 17+
- Maven (или запуск из IntelliJ IDEA)
- Docker и Docker Compose
- Запущенный экземпляр Apache Kafka
- Запущенные `discovery-server` и `config-server`
- Почтовый ящик с доступом к SMTP (для реальной отправки писем)

## Архитектура системы

```text
                         клиент
                           |
                           v
                   +---------------+  настройки   +---------------+
                   |  api-gateway  |------------->| config-server |
                   |     :8080     |              |     :8888     |
                   +-------+-------+              +-------+-------+
                           | lb://                        ^
                           v                              | настройки
                   +---------------+                      |
                   |discovery-server| <---- регистрация --+---- notification-service :8081
                   |  Eureka :8761  | <---- регистрация ------- user-service :8082
                   +---------------+
```

| Компонент              | Порт | Назначение                                            |
|------------------------|------|-------------------------------------------------------|
| `api-gateway`          | 8080 | единая точка входа, маршрутизация, circuit breaker    |
| `notification-service` | 8081 | email-уведомления (этот проект)                       |
| `user-service`         | 8082 | управление пользователями                             |
| `discovery-server`     | 8761 | Eureka: обнаружение сервисов                          |
| `config-server`        | 8888 | Spring Cloud Config: внешняя конфигурация             |
| Apache Kafka           | 9092 | брокер сообщений                                      |

REST API доступен клиентам через шлюз: `http://localhost:8080/api/notifications/...`. Напрямую сервис доступен на `http://localhost:8081`.

## Взаимодействие

Основной сценарий: `user-service` публикует событие в Kafka, `notification-service` его получает и отправляет письмо.

```text
                  user-service
                       |
                       v
                 Apache Kafka
                 Topic: user-events
                       |
                       v
              UserEventListener
                       |
                       v
             NotificationService
                       |
                       v
                 EmailService
                       |
                       v
                 SMTP Server
                       |
                       v
                Email пользователя
```

Помимо обработки Kafka-событий, микросервис поддерживает прямую отправку уведомлений через REST API.

```text
       REST API
           |
           v
 NotificationController
           |
           v
 NotificationService
           |
           v
       EmailService
           |
           v
       SMTP Server
```

## Kafka Consumer

Микросервис подписан на Kafka Topic:

```text
user-events
```

Consumer Group:

```text
notification-group
```

При получении сообщения Kafka Consumer преобразует JSON в объект `UserEvent` и передаёт его в `NotificationService`.

### Формат входящего сообщения

Создание пользователя:

```json
{
  "email": "ivan@mail.ru",
  "operation": "CREATED"
}
```

Удаление пользователя:

```json
{
  "email": "ivan@mail.ru",
  "operation": "DELETED"
}
```

Поддерживаемые операции:

| Операция  | Описание          |
|-----------|-------------------|
| `CREATED` | Создание аккаунта |
| `DELETED` | Удаление аккаунта |

### Обработка событий

В зависимости от операции отправляется соответствующее письмо.

| Операция  | Тема письма          | Текст письма                                                    |
|-----------|----------------------|-----------------------------------------------------------------|
| `CREATED` | Регистрация аккаунта | Здравствуйте! Ваш аккаунт на сайте Ваш сайт был успешно создан. |
| `DELETED` | Удаление аккаунта    | Здравствуйте! Ваш аккаунт был удалён.                           |

За получение сообщений отвечает `UserEventListener`, за формирование уведомлений `NotificationService`, за непосредственную отправку писем `EmailService`.

## REST API

Базовый URL (через шлюз):

```text
http://localhost:8080/api/notifications
```

Напрямую к сервису: `http://localhost:8081/api/notifications`.

### Отправка уведомления

```http
POST /api/notifications/send
```

Отправляет электронное письмо пользователю без использования Kafka.

#### Создание аккаунта

```http
POST http://localhost:8080/api/notifications/send
Content-Type: application/json
```

Тело запроса:

```json
{
  "email": "ivan@mail.ru",
  "operation": "CREATED"
}
```

Ответ:

```json
{
  "message": "Notification successfully sent"
}
```

#### Удаление аккаунта

Тело запроса:

```json
{
  "email": "ivan@mail.ru",
  "operation": "DELETED"
}
```

Ответ:

```json
{
  "message": "Notification successfully sent"
}
```

### Валидация

Для входящего запроса используются Jakarta Validation.

| Поле      | Правила                               |
|-----------|---------------------------------------|
| email     | обязательное, корректный формат email |
| operation | обязательное, `CREATED` или `DELETED` |

При некорректных данных возвращается HTTP 400.

При ошибке отправки письма возвращается HTTP 500.

Если `notification-service` недоступен, шлюз возвращает 503 (см. раздел «Отказоустойчивость»).

## Swagger / OpenAPI

Документация API генерируется библиотекой springdoc-openapi. Swagger UI доступен напрямую у сервиса:

| Что                         | URL                                      |
|-----------------------------|------------------------------------------|
| Swagger UI (тестирование)   | http://localhost:8081/swagger-ui.html    |
| Спецификация OpenAPI (JSON) | http://localhost:8081/v3/api-docs        |
| Спецификация OpenAPI (YAML) | http://localhost:8081/v3/api-docs.yaml   |

В Swagger UI можно изучить схему запроса, коды ответов и выполнить запрос кнопкой **Try it out**.

> **Внимание:** запрос из Swagger UI отправляет настоящее письмо через настроенный SMTP-сервер. Для проверки используй свой email.

## Отказоустойчивость

Запросы к сервису проходят через `api-gateway`, где настроен circuit breaker (Resilience4j):

- если `notification-service` не отвечает или не успевает ответить за 5 секунд, шлюз возвращает ответ **503** с JSON-описанием;
- когда доля неудачных вызовов превышает 50% (после 5 вызовов), цепь размыкается и запросы сразу получают 503;
- через 10 секунд шлюз пропускает пробные запросы, и при успехе работа восстанавливается.

Пример ответа шлюза:

```json
{
  "status": 503,
  "error": "Service Unavailable",
  "service": "notification-service",
  "message": "Сервис notification-service временно недоступен. Повторите запрос позже.",
  "timestamp": "2026-12-12T12:00:00.123456"
}
```

Это относится только к REST API. Обработка событий из Kafka от шлюза не зависит.

## Настройка приложения

Настройки сервиса хранятся на `config-server`. В самом проекте остаются только имя приложения, адрес config-server и учётные данные почты.

`src/main/resources/application.yml`:

```yaml
spring:
  application:
    name: notification-service
  config:
    import: configserver:${CONFIG_SERVER_URL:http://localhost:8888}
  mail:
    username: ${MAIL_USERNAME}
    password: ${MAIL_PASSWORD}
```

Остальные настройки лежат в `config-server` в файле `configurations/notification-service.yml`:

```yaml
server:
  port: 8081

spring:
  kafka:
    bootstrap-servers: localhost:9092
    consumer:
      group-id: notification-group
      auto-offset-reset: earliest
      enable-auto-commit: false
  mail:
    host: smtp.gmail.com
    port: 587
    properties:
      mail:
        smtp:
          auth: true
          starttls:
            enable: true
            required: true
        transport:
          protocol: smtp

app:
  kafka:
    topic:
      user-events: user-events

springdoc:
  api-docs:
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html

logging:
  level:
    ru.rudnev.notificationservice: INFO
    org.springframework.kafka: INFO
```

Общие настройки регистрации в Eureka лежат в `configurations/application.yml` и применяются ко всем сервисам.

Проверить, какие настройки отдаёт config-server: `http://localhost:8888/notification-service/default`.

Config-server должен быть запущен до сервиса, иначе `notification-service` не стартует (это сознательное поведение).

### Переменные окружения

| Переменная          | Значение по умолчанию / пример | Описание                       |
|---------------------|--------------------------------|--------------------------------|
| `CONFIG_SERVER_URL` | `http://localhost:8888`        | Адрес config-server            |
| `MAIL_USERNAME`     | `your-email@gmail.com`         | Email отправителя              |
| `MAIL_PASSWORD`     | `your-app-password`            | Пароль приложения              |

Адреса Kafka и SMTP-сервера (`localhost:9092`, `smtp.gmail.com:587`) меняются в файле `notification-service.yml` на config-server, после чего сервис нужно перезапустить.

Логин и пароль почты намеренно не хранятся на config-server: они берутся из переменных окружения.

### Настройка Gmail

Для отправки писем через Gmail необходимо:

1. Включить двухэтапную аутентификацию Google.
2. Создать пароль приложения.
3. Использовать пароль приложения вместо обычного пароля аккаунта.

Не рекомендуется хранить логин и пароль непосредственно в `application.yml` или загружать их в Git.

### Установка переменных окружения

Linux/macOS:

```bash
export MAIL_USERNAME="your-email@gmail.com"
export MAIL_PASSWORD="your-app-password"
```

Windows PowerShell:

```powershell
$env:MAIL_USERNAME="your-email@gmail.com"
$env:MAIL_PASSWORD="your-app-password"
```

При запуске из IntelliJ IDEA переменные задаются в Run Configuration → Environment variables.

## Запуск

### 1. Запуск Kafka

Kafka запускается через Docker Compose.

Если Kafka уже запущена из `user-service`, повторно запускать её не нужно.

Проверить контейнер:

```bash
docker ps
```

Проверить наличие топика:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh \
  --list \
  --bootstrap-server localhost:9092
```

Если топика `user-events` нет, создать его:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh \
  --create \
  --topic user-events \
  --bootstrap-server localhost:9092 \
  --partitions 1 \
  --replication-factor 1
```

### 2. Запуск notification-service

Перед запуском должны работать `discovery-server` и `config-server`. Задай переменные окружения для SMTP, затем запусти приложение:

```bash
mvn spring-boot:run
```

или запусти `NotificationServiceApplication` из IntelliJ IDEA.

Приложение стартует на:

```text
http://localhost:8081
```

После запуска сервис появится в дашборде Eureka: http://localhost:8761.

### 3. Запуск всей системы

Порядок запуска:

1. PostgreSQL и Kafka: `docker compose up -d` (в проекте `user-service`)
2. Создать топик `user-events` (один раз)
3. `discovery-server`
4. `config-server`
5. `notification-service` и `user-service`
6. `api-gateway`

После запуска всех модулей создание и удаление пользователей через `http://localhost:8080/api/users` автоматически приводит к отправке email-уведомлений.

## Проверка работы Kafka

### Просмотр сообщений

Для просмотра сообщений в топике `user-events`:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic user-events \
  --from-beginning
```

При создании и удалении пользователей должны появляться соответствующие JSON-сообщения.

### Отправка тестового сообщения вручную

```bash
docker exec -it kafka /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 \
  --topic user-events
```

Отправить сообщение о создании:

```json
{"email":"ivan@mail.ru","operation":"CREATED"}
```

Отправить сообщение об удалении:

```json
{"email":"ivan@mail.ru","operation":"DELETED"}
```

После получения сообщения `notification-service` должен отправить соответствующее письмо.

## Тесты

Запуск тестов:

```bash
mvn test
```

Для интеграционных тестов необходим Docker, поскольку Kafka запускается автоматически через Testcontainers.

Для тестов используется отдельный `src/test/resources/application.yml`: в нём отключены config-server и Eureka, поэтому тесты не требуют запущенной инфраструктуры. Адреса Kafka и SMTP подставляются в тесте динамически.

### Используемые инструменты

| Инструмент       | Назначение                                   |
|------------------|----------------------------------------------|
| JUnit 5          | Запуск тестов                                |
| Spring Boot Test | Тестирование Spring-приложения               |
| Testcontainers   | Запуск Kafka в Docker                        |
| GreenMail        | Тестовый SMTP-сервер                         |
| Awaitility       | Ожидание асинхронной обработки Kafka-событий |

### NotificationIntegrationTest

Интеграционные тесты проверяют следующие сценарии:

| Тест                                         | Проверка                                               |
|----------------------------------------------|--------------------------------------------------------|
| `shouldSendEmailWhenUserCreatedThroughKafka` | Получение события `CREATED` и отправка письма          |
| `shouldSendEmailWhenUserDeletedThroughKafka` | Получение события `DELETED` и отправка письма          |
| `shouldSendEmailThroughRestApi`              | Отправка письма через REST API                         |
| `shouldReturnBadRequestForInvalidEmail`      | Проверка валидации email                               |
| `shouldExposeOpenApiDocumentation`           | Доступность OpenAPI-спецификации с описанием эндпоинта |

GreenMail используется вместо реального почтового сервера, поэтому тесты не отправляют настоящие письма пользователям.

Testcontainers запускает отдельный экземпляр Kafka для тестирования.

Тестовая инфраструктура создаётся автоматически и удаляется после выполнения тестов.

## Структура проекта

```text
src/main/java/ru/rudnev/notificationservice/
│
├── NotificationServiceApplication.java
│
├── config/
│   ├── KafkaConsumerConfig.java
│   └── OpenApiConfig.java
│
├── controller/
│   └── NotificationController.java
│
├── dto/
│   ├── NotificationRequest.java
│   └── UserEvent.java
│
├── enums/
│   └── UserEventType.java
│
├── exception/
│   └── GlobalExceptionHandler.java
│
├── listener/
│   └── UserEventListener.java
│
└── service/
    ├── EmailService.java              
    ├── NotificationService.java      
    └── impl/
        ├── EmailServiceImpl.java
        └── NotificationServiceImpl.java

src/main/resources/
└── application.yml 
```

Тесты:

```text
src/test/java/ru/rudnev/notificationservice/
└── integration/
    └── NotificationIntegrationTest.java

src/test/resources/
└── application.yml                    (настройки для тестов без config-server и Eureka)
```

## Обработка ошибок

- Ошибки валидации REST-запросов возвращают HTTP 400.
- Ошибки отправки email логируются и передаются обратно в Kafka Listener.
- При ошибке обработки Kafka-сообщения оно не должно подтверждаться как успешно обработанное.
- Если сервис недоступен, REST-запросы через шлюз получают HTTP 503 (circuit breaker на `api-gateway`).

Для production рекомендуется настроить повторные попытки обработки, Dead Letter Topic и механизм защиты от повторной отправки писем.

## Особенности реализации

- Kafka используется для асинхронного взаимодействия микросервисов.
- `user-service` и `notification-service` являются независимыми приложениями.
- Оба приложения используют общий формат события `UserEvent`.
- `notification-service` может отправлять уведомления как через Kafka, так и через REST API.
- Формирование текста уведомлений централизовано в `NotificationService`.
- Для отправки писем используется Spring Mail.
- Для тестирования SMTP используется GreenMail.
- Настройки хранятся во внешнем config-server, регистрация и поиск сервисов выполняются через Eureka.