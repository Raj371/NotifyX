
package com.example.NotifyX.delivery.service;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.provider.NotificationProvider;
import com.example.NotifyX.delivery.provider.NotificationProviderRouter;
import com.example.NotifyX.delivery.repository.DeliveryRepository;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.repository.NotificationRepository;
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
    private final NotificationRepository notificationRepository;
    private final NotificationProviderRouter providerRouter;
    private final NotificationStatusService notificationStatusService;

    public DeliveryProcessingService(
            DeliveryRepository deliveryRepository,
            NotificationRepository notificationRepository,
            NotificationProviderRouter providerRouter,
            NotificationStatusService notificationStatusService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.notificationRepository = notificationRepository;
        this.providerRouter = providerRouter;
        this.notificationStatusService = notificationStatusService;
    }

    // Normal Kafka flow: claim the delivery before processing.
    @Transactional
    public void processDelivery(UUID deliveryId) {

        int claimed = deliveryRepository.claimIfPending(deliveryId);

        if (claimed == 0) {
            return;
        }

        processDeliveryInternal(deliveryId);
    }

    // Retry scheduler flow: delivery has already been claimed.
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

        Notification notification = notificationRepository
                .findById(delivery.getNotificationId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Notification not found: "
                                        + delivery.getNotificationId()
                        ));

        String providerMessageId;

        try {
            NotificationProvider provider =
                    providerRouter.getProvider(delivery.getChannel());

            providerMessageId = provider.send(notification, delivery);

        } catch (Exception exception) {

            handleFailure(delivery, exception);
            return;
        }

        delivery.markSent(providerMessageId);

        notificationStatusService.updateNotificationStatus(
                delivery.getNotificationId()
        );
    }

    private void handleFailure(
            Delivery delivery,
            Exception exception
    ) {

        String error = exception.getMessage() != null
                ? exception.getMessage()
                : "Provider delivery failed";

        int currentAttempt = delivery.getAttempts();

        if (currentAttempt < MAX_ATTEMPTS) {

            long retryDelaySeconds =
                    5L * (1L << (currentAttempt - 1));

            Instant nextAttemptAt = Instant.now()
                    .plusSeconds(retryDelaySeconds);

            delivery.scheduleRetry(nextAttemptAt, error);

        } else {

            delivery.markFailed(error);

            notificationStatusService.updateNotificationStatus(
                    delivery.getNotificationId()
            );
        }
    }
}
