package com.example.NotifyX.outbox.service;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import com.example.NotifyX.outbox.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class OutboxEventStateService {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxEventStateService.class);

    private static final int MAX_ATTEMPTS = 5;
    private static final long MAX_BACKOFF_SECONDS = 900;

    private final OutboxEventRepository outboxEventRepository;

    public OutboxEventStateService(
            OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public boolean markPublished(UUID eventId, String workerId) {

        return outboxEventRepository.markPublishedIfOwned(
                eventId, workerId
        ) == 1;
    }

    @Transactional
    public void handlePublishFailure(
            UUID eventId,
            String workerId,
            String error) {

        OutboxEvent event = outboxEventRepository.findById(eventId)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Outbox event not found: " + eventId
                        ));

        int currentAttempt = event.getAttempts();
        String truncatedError = truncateError(error);

        if (currentAttempt >= MAX_ATTEMPTS) {

            int updated = outboxEventRepository.markFailedIfOwned(
                    eventId,
                    workerId,
                    truncatedError
            );

            if (updated == 0) {
                log.warn("Could not mark event {} FAILED. Ownership lost or lease expired.",
                        eventId);
            }

            return;
        }

        Instant nextAttemptAt = Instant.now()
                .plusSeconds(calculateBackoff(currentAttempt));

        int updated = outboxEventRepository.scheduleRetryIfOwned(
                eventId,
                workerId,
                nextAttemptAt,
                truncatedError
        );

        if (updated == 0) {
            log.warn("Could not schedule retry for event {}. Ownership lost or lease expired.",
                    eventId);
        }
    }

    private long calculateBackoff(int attempt) {

        long baseDelay = (long) Math.pow(2, attempt);

        long cappedDelay = Math.min(baseDelay, MAX_BACKOFF_SECONDS);

        long jitter = (long) (Math.random() * 5) + 1;

        return Math.min(cappedDelay + jitter, MAX_BACKOFF_SECONDS);
    }

    private String truncateError(String error) {

        if (error == null) {
            return "Unknown publishing error";
        }

        return error.length() > 2000
                ? error.substring(0, 2000)
                : error;
    }
}