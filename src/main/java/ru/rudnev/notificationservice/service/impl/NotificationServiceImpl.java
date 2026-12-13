package ru.rudnev.notificationservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.rudnev.notificationservice.dto.UserEvent;
import ru.rudnev.notificationservice.service.EmailService;
import ru.rudnev.notificationservice.service.NotificationService;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final EmailService emailService;

    @Override
    public void sendNotification(UserEvent event) {
        String subject;
        String text;

        switch (event.operation()) {

            case CREATED -> {
                subject = "Регистрация аккаунта";
                text = "Здравствуйте! Ваш аккаунт на сайте "
                        + "Ваш сайт был успешно создан.";
            }

            case DELETED -> {
                subject = "Удаление аккаунта";
                text = "Здравствуйте! Ваш аккаунт был удалён.";
            }

            default -> throw new IllegalArgumentException(
                    "Unsupported operation: " + event.operation()
            );
        }

        emailService.sendEmail(event.email(), subject, text);

        log.info("Notification sent. Email: {}, operation: {}", event.email(), event.operation());
    }
}