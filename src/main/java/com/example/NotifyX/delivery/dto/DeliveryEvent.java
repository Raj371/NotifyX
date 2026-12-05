
package com.example.NotifyX.delivery.dto;

import java.util.Map;
import java.util.UUID;

public record DeliveryEvent(
        UUID eventId,
        String eventType,
        String aggregateType,
        UUID aggregateId,
        Map<String, Object> payload
) {
}
