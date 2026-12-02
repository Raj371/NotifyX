
package com.example.NotifyX.delivery.service;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.repository.DeliveryRepository;
import com.example.NotifyX.notification.service.NotificationStatusService;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class DeliveryProcessingService {

    private static final int MAX_ATTEMPTS = 3;

    private final DeliveryRepository deliveryRepository;
    private final NotificationStatusService notificationStatusService;

    public DeliveryProcessingService(
            DeliveryRepository deliveryRepository,
            NotificationStatusService notificationStatusService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.notificationStatusService = notificationStatusService;
    }

    // Normal Kafka flow.
    @Transactional
    public void processDelivery(UUID deliveryId) {

        int claimed = deliveryRepository.claimIfPending(deliveryId);

        if (claimed == 0) {
            return;
        }

        processDeliveryInternal(deliveryId);
    }

    // Retry scheduler flow: delivery is already claimed.
    @Transactional
    public void processClaimedDelivery(UUID deliveryId) {

        processDeliveryInternal(deliveryId);
    }

    private void processDeliveryInternal(UUID deliveryId) {

        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Delivery not found: " + deliveryId
                        ));

        String providerMessageId = "";
        try {
            // Mock provider call. Replace with actual provider later.
             providerMessageId = "MOCK-" + deliveryId;

        } catch (Exception exception) {
            handleFailure(delivery, exception);
            return ;
        }
        delivery.markSent(providerMessageId);

        notificationStatusService.updateNotificationStatus(
                delivery.getNotificationId()
        );
    }

    private void handleFailure(Delivery delivery, Exception exception) {

        String error = exception.getMessage() != null
                ? exception.getMessage()
                : "Provider delivery failed";

        int currentAttempt = delivery.getAttempts();

        if (currentAttempt < MAX_ATTEMPTS) {

            long retryDelaySeconds = 5L * (1L << (currentAttempt - 1));

            Instant nextAttemptAt = Instant.now()
                    .plusSeconds(retryDelaySeconds);

            delivery.scheduleRetry(nextAttemptAt, error);

            // Do not update parent status yet.
            // Delivery is still pending for another attempt.

        } else {

            delivery.markFailed(error);

            notificationStatusService.updateNotificationStatus(
                    delivery.getNotificationId()
            );
        }
    }
}
