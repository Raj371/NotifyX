package com.example.NotifyX.outbox.scheduler;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import com.example.NotifyX.outbox.service.OutboxKafkaPublisher;
import com.example.NotifyX.outbox.service.OutboxPublisherService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.util.List;

@Component
public class OutboxPollingScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxPollingScheduler.class);

    private static final int BATCH_SIZE = 50;

    private final OutboxPublisherService outboxPublisherService;
    private final OutboxKafkaPublisher outboxKafkaPublisher;

    private boolean stopping = false;

    public OutboxPollingScheduler(
            OutboxPublisherService outboxPublisherService,
            OutboxKafkaPublisher outboxKafkaPublisher) {
        this.outboxPublisherService = outboxPublisherService;
        this.outboxKafkaPublisher = outboxKafkaPublisher;
    }

    @Scheduled(fixedDelay = 1000)
    public synchronized void publishPendingEvents() {

/*
    for shutdown case this flag is used,
    after shutdown trigger don't publish any event
 */

        if (stopping) {
            return;
        }

        try {
            List<OutboxEvent> events =
                    outboxPublisherService.claimEvents(BATCH_SIZE);

            for (OutboxEvent event : events) {
                outboxKafkaPublisher.publish(event);
            }

        } catch (Exception e) {
            log.error("Error while polling outbox events", e);
        }
    }

    @PreDestroy
    public synchronized void stopPolling() {
        stopping = true;
        log.info("Outbox polling scheduler stopped");
    }
}