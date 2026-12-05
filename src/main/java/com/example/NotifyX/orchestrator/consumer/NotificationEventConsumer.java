package com.example.NotifyX.orchestrator.consumer;

import com.example.NotifyX.orchestrator.dto.NotificationEvent;
import com.example.NotifyX.orchestrator.service.NotificationOrchestratorService;
import com.example.NotifyX.orchestrator.enums.ProcessingResult;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class NotificationEventConsumer {

    private final ObjectMapper objectMapper;
    private final NotificationOrchestratorService orchestratorService;

    public NotificationEventConsumer(
            ObjectMapper objectMapper,
            NotificationOrchestratorService orchestratorService
    ) {
        this.objectMapper = objectMapper;
        this.orchestratorService = orchestratorService;
    }

    @KafkaListener(
            topics = "notification-events",
            groupId = "notification-orchestrator"
    )
    public void consume(
            String message,
            Acknowledgment acknowledgment
    ) throws Exception {

        NotificationEvent event = objectMapper.readValue(
                message,
                NotificationEvent.class
        );

        ProcessingResult result =
                orchestratorService.processNotificationEvent(event);

        if (result == ProcessingResult.PROCESSED
                || result == ProcessingResult.DUPLICATE) {
            acknowledgment.acknowledge();
        }
    }
}