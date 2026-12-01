
package com.example.NotifyX.notification.service;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.enums.DeliveryStatus;
import com.example.NotifyX.delivery.repository.DeliveryRepository;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.entity.NotificationStatus;
import com.example.NotifyX.notification.repository.NotificationRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationStatusService {

    private final NotificationRepository notificationRepository;
    private final DeliveryRepository deliveryRepository;

    public NotificationStatusService(
            NotificationRepository notificationRepository,
            DeliveryRepository deliveryRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.deliveryRepository = deliveryRepository;
    }

    @Transactional
    public void updateNotificationStatus(UUID notificationId) {

        Notification notification = notificationRepository.findByIdForUpdate(notificationId)
                .orElseThrow(() -> new RuntimeException(
                        "Notification not found: " + notificationId
                ));

        List<Delivery> deliveries =
                deliveryRepository.findAllByNotificationId(notificationId);

        if (deliveries.isEmpty()) {
            return;
        }

        boolean hasPending = deliveries.stream()
                .anyMatch(delivery ->
                        delivery.getStatus() == DeliveryStatus.PENDING
                                || delivery.getStatus() == DeliveryStatus.PROCESSING
                );

        if (hasPending) {
            notification.updateStatus(NotificationStatus.PROCESSING);
            return;
        }

        long failedCount = deliveries.stream()
                .filter(delivery ->
                        delivery.getStatus() == DeliveryStatus.FAILED
                )
                .count();

        long successfulCount = deliveries.stream()
                .filter(delivery ->
                        delivery.getStatus() == DeliveryStatus.SENT
                                || delivery.getStatus() == DeliveryStatus.DELIVERED
                )
                .count();

        if (failedCount == 0) {
            notification.updateStatus(NotificationStatus.COMPLETED);
        } else if (successfulCount > 0) {
            notification.updateStatus(NotificationStatus.PARTIALLY_FAILED);
        } else {
            notification.updateStatus(NotificationStatus.FAILED);
        }
    }
}
