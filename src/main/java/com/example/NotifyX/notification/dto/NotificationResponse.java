package com.example.NotifyX.notification.dto;

import com.example.NotifyX.notification.entity.NotificationStatus;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(

        UUID id,

        UUID userId,

        String templateCode,

        NotificationStatus status,

        Instant createdAt

) {
}