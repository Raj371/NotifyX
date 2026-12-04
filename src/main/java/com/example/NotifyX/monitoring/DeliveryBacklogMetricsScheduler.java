
package com.example.NotifyX.monitoring;

import com.example.NotifyX.delivery.enums.DeliveryStatus;
import com.example.NotifyX.delivery.repository.DeliveryRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Component
public class DeliveryBacklogMetricsScheduler {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryBacklogMetrics deliveryBacklogMetrics;

    public DeliveryBacklogMetricsScheduler(
            DeliveryRepository deliveryRepository,
            DeliveryBacklogMetrics deliveryBacklogMetrics
    ) {
        this.deliveryRepository = deliveryRepository;
        this.deliveryBacklogMetrics = deliveryBacklogMetrics;
    }

    @Scheduled(fixedDelay = 10000)
    @Transactional(readOnly = true)
    public void updateDeliveryBacklogMetrics() {

        long pending = deliveryRepository.countByStatus(
                DeliveryStatus.PENDING
        );

        long processing = deliveryRepository.countByStatus(
                DeliveryStatus.PROCESSING
        );

        long failed = deliveryRepository.countByStatus(
                DeliveryStatus.FAILED
        );

        long stuckProcessing = deliveryRepository.countByStatusAndUpdatedAtBefore(
                DeliveryStatus.PROCESSING,
                Instant.now().minus(Duration.ofMinutes(1))
        );

        deliveryBacklogMetrics.updateStuckProcessingCount(stuckProcessing);

        deliveryBacklogMetrics.updateCounts(
                pending,
                processing,
                failed
        );
    }
}
