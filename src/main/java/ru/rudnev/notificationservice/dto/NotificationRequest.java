package ru.rudnev.notificationservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ru.rudnev.notificationservice.enums.UserEventType;

/**
 * Тело запроса {@code POST /api/notifications/send} на отправку уведомления напрямую, без Kafka.
 *
 * @param email     email получателя, обязательный, корректного формата
 * @param operation тип операции ({@code CREATED} или {@code DELETED}), обязательный
 */
public record NotificationRequest(

        @NotBlank(message = "Email must not be empty")
        @Email(message = "Invalid email format")
        String email,

        @NotNull(message = "Operation must not be null")
        UserEventType operation

) {
}