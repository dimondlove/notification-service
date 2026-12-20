package ru.rudnev.notificationservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.rudnev.notificationservice.dto.NotificationRequest;
import ru.rudnev.notificationservice.dto.UserEvent;
import ru.rudnev.notificationservice.service.NotificationService;

import java.util.Map;

/** REST API для отправки уведомлений без использования Kafka. */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Уведомления", description = "Отправка email-уведомлений")
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "Отправить уведомление",
            description = "Формирует письмо по типу операции и отправляет его на указанный email "
                    + "без использования Kafka. Внимание: письмо отправляется через настроенный SMTP-сервер.")
    @ApiResponse(responseCode = "200", description = "Уведомление отправлено",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = "{\"message\": \"Notification successfully sent\"}")))
    @ApiResponse(responseCode = "400", description = "Невалидные данные запроса",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = "{\"error\": \"email: Invalid email format\"}")))
    @ApiResponse(responseCode = "500", description = "Ошибка при отправке письма",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = "{\"error\": \"Internal server error\"}")))
    @PostMapping("/send")
    public ResponseEntity<Map<String, String>> sendNotification(
            @Valid @RequestBody NotificationRequest request
    ) {
        UserEvent event = new UserEvent(request.email(), request.operation());

        notificationService.sendNotification(event);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(Map.of("message", "Notification successfully sent"));
    }
}