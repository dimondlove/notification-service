package ru.rudnev.notificationservice.dto;

import ru.rudnev.notificationservice.entity.UserEventType;

public record UserEvent(
        String email,
        UserEventType operation
) {
}