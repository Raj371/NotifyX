
package com.example.NotifyX.delivery.service;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.enums.DeliveryStatus;
import com.example.NotifyX.delivery.repository.DeliveryRepository;
import com.example.NotifyX.notification.service.NotificationStatusService;
import jakarta.persistence.EntityNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryProcessingService {

    private final DeliveryRepository deliveryRepository;
    private final NotificationStatusService notificationStatusService;

    public DeliveryProcessingService(
            DeliveryRepository deliveryRepository,
            NotificationStatusService notificationStatusService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.notificationStatusService = notificationStatusService;
    }


    @Transactional
    public void processDelivery(UUID deliveryId) {

        // Atomically change PENDING -> PROCESSING.
        int claimed = deliveryRepository.claimIfPending(deliveryId);

        if (claimed == 0) {
            return;
        }

        // TODO: Replace with actual EMAIL / SMS / PUSH provider call.
        String mockProviderMessageId = "MOCK-" + deliveryId;

        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Delivery not found: " + deliveryId
                        ));

        delivery.markSent(mockProviderMessageId);

//        updating parent notification status
        notificationStatusService.updateNotificationStatus(
                delivery.getNotificationId()
        );
    }

}
