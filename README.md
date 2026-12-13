# notification-service

Микросервис для отправки email-уведомлений пользователям при создании или удалении аккаунта.

Получает события от `user-service` через Apache Kafka, обрабатывает их и отправляет электронные письма. Также предоставляет собственный REST API для отправки уведомлений без использования Kafka.

## Стек

- Java 17
- Spring Boot 4.0.9
- Spring Web
- Spring Validation
- Spring Kafka (Kafka Consumer)
- Spring Boot Starter Mail
- Apache Kafka (в Docker, KRaft)
- SMTP (Gmail)
- JUnit 5
- Testcontainers
- GreenMail
- Awaitility
- springdoc-openapi (Swagger UI)

## Требования

- JDK 17+
- Maven
- Docker и Docker Compose
- Запущенный экземпляр Apache Kafka
- Почтовый ящик с доступом к SMTP (для реальной отправки писем)

## Архитектура взаимодействия

```text
                  user-service
                       |
                       |
                       v
                 Apache Kafka
                 Topic: user-events
                       |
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

| Операция | Описание |
|----------|----------|
| `CREATED` | Создание аккаунта |
| `DELETED` | Удаление аккаунта |

### Обработка событий

В зависимости от операции отправляется соответствующее письмо.

| Операция | Тема письма | Текст письма |
|----------|-------------|--------------|
| `CREATED` | Регистрация аккаунта | Здравствуйте! Ваш аккаунт на сайте Ваш сайт был успешно создан. |
| `DELETED` | Удаление аккаунта | Здравствуйте! Ваш аккаунт был удалён. |

За получение сообщений отвечает `UserEventListener`.

За формирование уведомлений отвечает `NotificationService`.

За непосредственную отправку писем отвечает `EmailService`.

## REST API

Базовый URL:

```text
http://localhost:8081/api/notifications
```

### Отправка уведомления

```http
POST /api/notifications/send
```

Отправляет электронное письмо пользователю без использования Kafka.

#### Создание аккаунта

Запрос:

```http
POST http://localhost:8081/api/notifications/send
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

| Поле | Правила |
|------|---------|
| email | обязательное, корректный формат email |
| operation | обязательное, `CREATED` или `DELETED` |

При некорректных данных возвращается HTTP 400.

При ошибке отправки письма возвращается HTTP 500.

## Swagger / OpenAPI

Документация API генерируется библиотекой springdoc-openapi. После запуска приложения:

| Что                         | URL                                      |
|-----------------------------|------------------------------------------|
| Swagger UI (тестирование)   | http://localhost:8081/swagger-ui.html    |
| Спецификация OpenAPI (JSON) | http://localhost:8081/v3/api-docs        |
| Спецификация OpenAPI (YAML) | http://localhost:8081/v3/api-docs.yaml   |

В Swagger UI можно изучить схему запроса, коды ответов и выполнить запрос кнопкой **Try it out**.

> **Внимание:** запрос из Swagger UI отправляет настоящее письмо через настроенный SMTP-сервер. Для проверки используй свой email.

## Настройка приложения

Основной файл конфигурации:

```text
src/main/resources/application.yml
```

Пример настроек:

```yaml
server:
  port: 8081

spring:
  application:
    name: notification-service

  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}

    consumer:
      group-id: notification-group
      auto-offset-reset: earliest
      enable-auto-commit: false

  mail:
    host: ${MAIL_HOST:smtp.gmail.com}
    port: ${MAIL_PORT:587}

    username: ${MAIL_USERNAME}
    password: ${MAIL_PASSWORD}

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

logging:
  level:
    ru.rudnev.notificationservice: INFO
    org.springframework.kafka: INFO
```

### Переменные окружения

| Переменная | Значение по умолчанию / пример | Описание |
|------------|---------------------------------|----------|
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Адрес Kafka |
| `MAIL_HOST` | `smtp.gmail.com` | SMTP-сервер |
| `MAIL_PORT` | `587` | SMTP-порт |
| `MAIL_USERNAME` | `your-email@gmail.com` | Email отправителя |
| `MAIL_PASSWORD` | `your-app-password` | Пароль приложения |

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

При необходимости можно также указать адрес Kafka и SMTP:

```bash
export KAFKA_BOOTSTRAP_SERVERS="localhost:9092"
export MAIL_HOST="smtp.gmail.com"
export MAIL_PORT="587"
```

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

Перейти в директорию проекта:

```bash
cd notification-service
```

Установить переменные окружения для SMTP.

Запустить приложение:

```bash
mvn spring-boot:run
```

Или запустить `NotificationServiceApplication` из IntelliJ IDEA.

Приложение стартует на:

```text
http://localhost:8081
```

### 3. Запуск всей системы

Для полноценной работы необходимо запустить:

1. PostgreSQL.
2. Apache Kafka.
3. `notification-service`.
4. `user-service`.

После запуска обоих микросервисов создание и удаление пользователей автоматически приводит к отправке email-уведомлений.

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

### Используемые инструменты

| Инструмент | Назначение |
|------------|------------|
| JUnit 5 | Запуск тестов |
| Spring Boot Test | Тестирование Spring-приложения |
| Testcontainers | Запуск Kafka в Docker |
| GreenMail | Тестовый SMTP-сервер |
| Awaitility | Ожидание асинхронной обработки Kafka-событий |

### NotificationIntegrationTest

Интеграционные тесты проверяют следующие сценарии:

| Тест | Проверка |
|------|----------|
| `shouldSendEmailWhenUserCreatedThroughKafka` | Получение события `CREATED` и отправка письма |
| `shouldSendEmailWhenUserDeletedThroughKafka` | Получение события `DELETED` и отправка письма |
| `shouldSendEmailThroughRestApi` | Отправка письма через REST API |
| `shouldReturnBadRequestForInvalidEmail` | Проверка валидации email |
| `shouldExposeOpenApiDocumentation` | Доступность OpenAPI-спецификации с описанием эндпоинта |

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
    ├── EmailService.java              (интерфейс)
    ├── NotificationService.java       (интерфейс)
    └── impl/
        ├── EmailServiceImpl.java
        └── NotificationServiceImpl.java
```

Тесты:

```text
src/test/java/ru/rudnev/notificationservice/
└── integration/
    └── NotificationIntegrationTest.java
```

## Обработка ошибок

- Ошибки валидации REST-запросов возвращают HTTP 400.
- Ошибки отправки email логируются и передаются обратно в Kafka Listener.
- При ошибке обработки Kafka-сообщения оно не должно подтверждаться как успешно обработанное.

Для production рекомендуется настроить повторные попытки обработки, Dead Letter Topic и механизм защиты от повторной отправки писем.

## Особенности реализации

- Kafka используется для асинхронного взаимодействия микросервисов.
- `user-service` и `notification-service` являются независимыми приложениями.
- Оба приложения используют общий формат события `UserEvent`.
- `notification-service` может отправлять уведомления как через Kafka, так и через REST API.
- Формирование текста уведомлений централизовано в `NotificationService`.
- Для отправки писем используется Spring Mail.
- Для тестирования SMTP используется GreenMail.

