package ru.rudnev.notificationservice.service;

/** Отправка электронных писем. */
public interface EmailService {

    /**
     * Отправляет простое текстовое письмо.
     *
     * @param recipient email получателя
     * @param subject   тема письма
     * @param text      текст письма
     */
    void sendEmail(String recipient, String subject, String text);
}