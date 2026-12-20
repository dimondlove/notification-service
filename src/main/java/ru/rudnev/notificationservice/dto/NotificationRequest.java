package ru.rudnev.notificationservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Запрос на отправку уведомления")
public record NotificationRequest(

        @Schema(description = "Email получателя", example = "ivan@mail.ru")
        @NotBlank(message = "Email must not be empty")
        @Email(message = "Invalid email format")
        String email,

        @Schema(description = "Тип операции: CREATED отправляет письмо о регистрации, "
                + "DELETED отправляет письмо об удалении аккаунта", example = "CREATED")
        @NotNull(message = "Operation must not be null")
        UserEventType operation

) {
}