
package com.example.NotifyX.delivery.consumer;

import com.example.NotifyX.delivery.dto.DeliveryEvent;
import com.example.NotifyX.delivery.service.DeliveryProcessingService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class DeliveryEventConsumer {

    private final ObjectMapper objectMapper;
    private final DeliveryProcessingService deliveryProcessingService;

    public DeliveryEventConsumer(
            ObjectMapper objectMapper,
            DeliveryProcessingService deliveryProcessingService
    ) {
        this.objectMapper = objectMapper;
        this.deliveryProcessingService = deliveryProcessingService;
    }

    @KafkaListener(
            topics = "delivery-events",
            groupId = "delivery-orchestrator"
    )
    public void consume(
            String message,
            Acknowledgment acknowledgment
    ) throws Exception {

        DeliveryEvent event = objectMapper.readValue(
                message,
                DeliveryEvent.class
        );

        deliveryProcessingService.processDelivery(event.aggregateId());

        // ACK only after successful processing and DB transaction commit.
        acknowledgment.acknowledge();
    }
}
