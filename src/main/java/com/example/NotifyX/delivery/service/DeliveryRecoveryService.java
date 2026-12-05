
package com.example.NotifyX.delivery.service;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.repository.DeliveryRepository;
import com.example.NotifyX.notification.service.NotificationStatusService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DeliveryRecoveryService {

    private final DeliveryRepository deliveryRepository;
    private final NotificationStatusService notificationStatusService;

    @PersistenceContext
    private EntityManager entityManager;

    public DeliveryRecoveryService(
            DeliveryRepository deliveryRepository,
            NotificationStatusService notificationStatusService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.notificationStatusService = notificationStatusService;
    }

    @Transactional
    public void recoverStaleDeliveries() {

        recoverRetryableDeliveries();

        failExhaustedDeliveries();
    }

    private void recoverRetryableDeliveries() {

        List<UUID> ids =
                deliveryRepository.findStaleProcessingDeliveryIds();

        if (ids.isEmpty()) {
            return;
        }

        deliveryRepository.recoverStaleDeliveries(ids);

        // Bulk updates bypass JPA dirty checking.
        // Clear the persistence context to avoid stale entity state.
        entityManager.clear();
    }

    private void failExhaustedDeliveries() {

        List<UUID> ids =
                deliveryRepository.findExhaustedStaleDeliveryIds();

        if (ids.isEmpty()) {
            return;
        }

        // Capture parent IDs before the bulk update.
        Set<UUID> notificationIds =
                deliveryRepository.findAllById(ids)
                        .stream()
                        .map(Delivery::getNotificationId)
                        .collect(Collectors.toSet());

        deliveryRepository.failExhaustedStaleDeliveries(ids);

        // Clear stale Delivery entities after the native update.
        entityManager.clear();

        // Recalculate each affected parent notification.
        for (UUID notificationId : notificationIds) {
            notificationStatusService.updateNotificationStatus(
                    notificationId
            );
        }
    }
}
