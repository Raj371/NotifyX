package com.example.NotifyX.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

public record CreateNotificationRequest(

        @NotNull(message = "User ID is required")
        UUID userId,

        @NotBlank(message = "Template code is required")
        @Size(max = 100, message = "Template code must not exceed 100 characters")
        String templateCode,

        Map<String, Object> payload

) {
}