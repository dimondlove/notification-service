package ru.rudnev.notificationservice.service;

import ru.rudnev.notificationservice.dto.UserEvent;

/** Формирование и отправка уведомлений пользователям. */
public interface NotificationService {

    /**
     * Формирует письмо по типу операции и отправляет его пользователю.
     *
     * @param event событие о действии над пользователем
     * @throws IllegalArgumentException если тип операции не поддерживается
     */
    void sendNotification(UserEvent event);
}