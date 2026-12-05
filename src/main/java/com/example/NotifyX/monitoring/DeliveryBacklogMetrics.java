
package com.example.NotifyX.monitoring;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class DeliveryBacklogMetrics {

    private final AtomicLong pendingDeliveries = new AtomicLong(0);
    private final AtomicLong processingDeliveries = new AtomicLong(0);
    private final AtomicLong failedDeliveries = new AtomicLong(0);
    private final AtomicLong stuckProcessingDeliveries = new AtomicLong(0);

    public DeliveryBacklogMetrics(MeterRegistry meterRegistry) {

        Gauge.builder(
                "notifyx.delivery.backlog.pending",
                pendingDeliveries,
                AtomicLong::get
        ).register(meterRegistry);

        Gauge.builder(
                "notifyx.delivery.backlog.processing",
                processingDeliveries,
                AtomicLong::get
        ).register(meterRegistry);

        Gauge.builder(
                "notifyx.delivery.backlog.failed",
                failedDeliveries,
                AtomicLong::get
        ).register(meterRegistry);

        Gauge.builder(
                "notifyx.delivery.stuck",
                stuckProcessingDeliveries,
                AtomicLong::get
        ).register(meterRegistry);
    }

    public void
    updateCounts(
            long pending,
            long processing,
            long failed
    ) {
        pendingDeliveries.set(pending);
        processingDeliveries.set(processing);
        failedDeliveries.set(failed);
    }

    public void updateStuckProcessingCount(long count) {
        stuckProcessingDeliveries.set(count);
    }
}
