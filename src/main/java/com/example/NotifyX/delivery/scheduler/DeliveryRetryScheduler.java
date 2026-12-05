
package com.example.NotifyX.delivery.scheduler;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.service.DeliveryProcessingService;
import com.example.NotifyX.delivery.service.DeliveryRecoveryService;
import com.example.NotifyX.delivery.service.DeliveryRetryClaimService;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class DeliveryRetryScheduler {

    private static final Logger LOGGER =
            Logger.getLogger(DeliveryRetryScheduler.class.getName());

    private final DeliveryRetryClaimService deliveryRetryClaimService;
    private final DeliveryProcessingService deliveryProcessingService;
    private final DeliveryRecoveryService deliveryRecoveryService;

    public DeliveryRetryScheduler(
            DeliveryRetryClaimService deliveryRetryClaimService,
            DeliveryProcessingService deliveryProcessingService,
            DeliveryRecoveryService deliveryRecoveryService
    ) {
        this.deliveryRetryClaimService = deliveryRetryClaimService;
        this.deliveryProcessingService = deliveryProcessingService;
        this.deliveryRecoveryService = deliveryRecoveryService;
    }

    // Process deliveries whose retry time has arrived.
    @Scheduled(fixedDelay = 5000)
    public void retryPendingDeliveries() {

        List<Delivery> deliveries =
                deliveryRetryClaimService.claimDueDeliveries();

        for (Delivery delivery : deliveries) {

            try {
                deliveryProcessingService.processClaimedDelivery(
                        delivery.getId()
                );

            } catch (Exception exception) {

                LOGGER.log(
                        Level.SEVERE,
                        "Failed to process retry for delivery: "
                                + delivery.getId(),
                        exception
                );
            }
        }
    }

    // Recover deliveries stuck in PROCESSING.
    @Scheduled(fixedDelay = 60000)
    public void recoverStaleDeliveries() {

        try {
            deliveryRecoveryService.recoverStaleDeliveries();

        } catch (Exception exception) {

            LOGGER.log(
                    Level.SEVERE,
                    "Failed to recover stale deliveries",
                    exception
            );
        }
    }
}
