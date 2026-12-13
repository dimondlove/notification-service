package ru.rudnev.notificationservice.dto;

import ru.rudnev.notificationservice.enums.UserEventType;

/**
 * Событие о действии над пользователем, получаемое из Kafka (topic {@code user-events}).
 * Формат совпадает с событием, которое публикует user-service.
 *
 * @param email     email пользователя, которому нужно отправить уведомление
 * @param operation тип операции, от которого зависят тема и текст письма
 */
public record UserEvent(
        String email,
        UserEventType operation
) {
}