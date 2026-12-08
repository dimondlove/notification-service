package ru.rudnev.notificationservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

import ru.rudnev.notificationservice.entity.UserEventType;

public record NotificationRequest(

        @NotBlank(message = "Email must not be empty")
        @Email(message = "Invalid email format")
        String email,

        @NotNull(message = "Operation must not be null")
        UserEventType operation

) {
}