package ru.rudnev.notificationservice.controller;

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
public class NotificationController {

    private final NotificationService notificationService;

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