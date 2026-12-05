package com.example.NotifyX.outbox.service;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import com.example.NotifyX.outbox.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class OutboxPublisherService {

    private static final int MAX_ATTEMPTS = 5;

    private final OutboxEventRepository outboxEventRepository;

    public OutboxPublisherService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public List<OutboxEvent> claimEvents(int batchSize) {

        outboxEventRepository.markExpiredExhaustedEventsFailed(MAX_ATTEMPTS);

        String workerId = UUID.randomUUID().toString();

        int claimedCount = outboxEventRepository.claimBatch(
                workerId,
                batchSize,
                MAX_ATTEMPTS
        );

        if (claimedCount == 0) {
            return List.of();
        }

        return outboxEventRepository
                .findAllByLockedByAndStatusOrderByCreatedAtAsc(
                        workerId,
                        OutboxEvent.Status.PENDING
                );
    }
}