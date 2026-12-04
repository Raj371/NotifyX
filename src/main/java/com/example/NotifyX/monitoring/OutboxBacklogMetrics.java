package com.example.NotifyX.monitoring;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class OutboxBacklogMetrics {

    private final AtomicLong pendingEvents = new AtomicLong(0);

    public OutboxBacklogMetrics(MeterRegistry meterRegistry) {

        Gauge.builder(
                "notifyx.outbox.backlog.pending",
                pendingEvents,
                AtomicLong::get
        ).register(meterRegistry);
    }

    public void updatePendingCount(long count) {
        pendingEvents.set(count);
    }
}