
package com.example.NotifyX.monitoring;

import com.example.NotifyX.preference.entity.NotificationChannel;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class NotificationMetrics {

    private final MeterRegistry meterRegistry;

    public NotificationMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        meterRegistry.counter("notifyx.delivery.sent", "channel", "EMAIL");
        meterRegistry.counter("notifyx.delivery.sent", "channel", "SMS");
        meterRegistry.counter("notifyx.delivery.sent", "channel", "PUSH");

        meterRegistry.counter("notifyx.delivery.failed", "channel", "EMAIL");
        meterRegistry.counter("notifyx.delivery.failed", "channel", "SMS");
        meterRegistry.counter("notifyx.delivery.failed", "channel", "PUSH");

        meterRegistry.counter("notifyx.delivery.retry", "channel", "EMAIL");
        meterRegistry.counter("notifyx.delivery.retry", "channel", "SMS");
        meterRegistry.counter("notifyx.delivery.retry", "channel", "PUSH");
    }

    public void recordDeliverySent(NotificationChannel channel) {
        meterRegistry.counter(
                "notifyx.delivery.sent",
                "channel", channel.name()
        ).increment();
    }

    public void recordDeliveryFailed(NotificationChannel channel) {
        meterRegistry.counter(
                "notifyx.delivery.failed",
                "channel", channel.name()
        ).increment();
    }

    public void recordDeliveryRetry(NotificationChannel channel) {
        meterRegistry.counter(
                "notifyx.delivery.retry",
                "channel", channel.name()
        ).increment();
    }

    public void recordDeliveryDuration(
            NotificationChannel channel,
            long durationMillis
    ) {
        meterRegistry.timer(
                "notifyx.delivery.duration",
                "channel", channel.name()
        ).record(
                durationMillis,
                java.util.concurrent.TimeUnit.MILLISECONDS
        );
    }
}
