package ru.rudnev.notificationservice.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import ru.rudnev.notificationservice.dto.UserEvent;
import ru.rudnev.notificationservice.service.NotificationService;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventListener {

    private final NotificationService notificationService;

    @KafkaListener(
            topics = "${app.kafka.topic.user-events}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void listen(UserEvent event) {

        log.info(
                "Received Kafka event: {}",
                event
        );

        notificationService.sendNotification(event);
    }
}