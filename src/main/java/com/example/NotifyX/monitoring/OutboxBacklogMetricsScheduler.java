package com.example.NotifyX.monitoring;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import com.example.NotifyX.outbox.repository.OutboxEventRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxBacklogMetricsScheduler {

    private final OutboxEventRepository outboxRepository;
    private final OutboxBacklogMetrics outboxBacklogMetrics;

    public OutboxBacklogMetricsScheduler(
            OutboxEventRepository outboxRepository,
            OutboxBacklogMetrics outboxBacklogMetrics
    ) {
        this.outboxRepository = outboxRepository;
        this.outboxBacklogMetrics = outboxBacklogMetrics;
    }

    @Scheduled(fixedDelay = 10000)
    @Transactional(readOnly = true)
    public void updateOutboxBacklogMetrics() {

        long pendingEvents = outboxRepository.countByStatus(
                OutboxEvent.Status.PENDING
        );

        outboxBacklogMetrics.updatePendingCount(pendingEvents);
    }
}