package com.example.NotifyX.orchestrator.dto;

import java.util.Map;
import java.util.UUID;

public record NotificationEvent(
        UUID eventId,
        String eventType,
        String aggregateType,
        UUID aggregateId,
        Map<String, Object> payload
) {
}
