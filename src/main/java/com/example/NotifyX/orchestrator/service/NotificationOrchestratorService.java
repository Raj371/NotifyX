package com.example.NotifyX.orchestrator.service;

import com.example.NotifyX.delivery.repository.DeliveryRepository;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.exception.NotificationNotFoundException;
import com.example.NotifyX.notification.repository.NotificationRepository;
import com.example.NotifyX.orchestrator.dto.NotificationEvent;
import com.example.NotifyX.orchestrator.enums.ProcessingResult;
import com.example.NotifyX.orchestrator.repository.ProcessedEventRepository;
import com.example.NotifyX.outbox.service.OutboxEventService;
import com.example.NotifyX.preference.entity.UserChannelPreference;
import com.example.NotifyX.preference.service.UserPreferenceService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationOrchestratorService {

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationRepository notificationRepository;
    private final UserPreferenceService userPreferenceService;
    private final DeliveryRepository deliveryRepository;
    private final OutboxEventService outboxEventService;

    public NotificationOrchestratorService(
            ProcessedEventRepository processedEventRepository,
            NotificationRepository notificationRepository,
            UserPreferenceService userPreferenceService,
            DeliveryRepository deliveryRepository,
            OutboxEventService outboxEventService
    ) {
        this.processedEventRepository = processedEventRepository;
        this.notificationRepository = notificationRepository;
        this.userPreferenceService = userPreferenceService;
        this.deliveryRepository = deliveryRepository;
        this.outboxEventService = outboxEventService;
    }

    @Transactional
    public ProcessingResult
    processNotificationEvent(NotificationEvent event) {

//        idempotency for processing consumer event by event_id
        int inserted = processedEventRepository.insertIfNotExists(event.eventId());

        if (inserted == 0) {
            return ProcessingResult.DUPLICATE;
        }

        Notification notification = notificationRepository
                .findById(event.aggregateId())
                .orElseThrow(() ->
                        new NotificationNotFoundException(event.aggregateId()));

        UUID notificationId = notification.getId();

        List<UserChannelPreference> preferences =
                userPreferenceService.getPreferences(
                        notification.getUser().getId());

        for (UserChannelPreference preference : preferences) {

            String channel = preference.getChannel().name();

            String status = preference.isEnabled()
                    ? "PENDING"
                    : "SKIPPED_PREFERENCE";

            UUID deliveryId = UUID.randomUUID();

            int deliveryInserted = deliveryRepository.insertIfNotExists(
                    deliveryId,
                    notificationId,
                    channel,
                    status
            );

            if (deliveryInserted == 1 && preference.isEnabled()) {

                Map<String, Object> payload = Map.of(
                        "deliveryId", deliveryId.toString(),
                        "notificationId", notificationId.toString(),
                        "channel", channel
                );

                outboxEventService.createEvent(
                        "DELIVERY",
                        deliveryId,
                        "DELIVERY_REQUESTED",
                        payload
                );
            }
        }

        return ProcessingResult.PROCESSED;
    }
}