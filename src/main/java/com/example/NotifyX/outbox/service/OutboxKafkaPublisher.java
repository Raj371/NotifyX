package com.example.NotifyX.outbox.service;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.PreDestroy;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Service
public class OutboxKafkaPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxKafkaPublisher.class);

    private static final long SHUTDOWN_TIMEOUT_SECONDS = 30;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxEventStateService outboxEventStateService;

    private final Object lifecycleMonitor = new Object();
    private final Set<CompletableFuture<Void>> inFlight = new HashSet<>();

    private boolean accepting = true;

    public OutboxKafkaPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            OutboxEventStateService outboxEventStateService) {

        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.outboxEventStateService = outboxEventStateService;
    }

    public void publish(OutboxEvent event) {

        String workerId = event.getLockedBy();

        String topic = resolveTopic(event);

        Map<String, Object> message = Map.of(
                "eventId", event.getId().toString(),
                "eventType", event.getEventType(),
                "aggregateType", event.getAggregateType(),
                "aggregateId", event.getAggregateId().toString(),
                "payload", event.getPayload()
        );

        String messageJson;

        try {
            messageJson = objectMapper.writeValueAsString(message);
        } catch (JacksonException e) {
            handleFailure(event, workerId, e.getMessage());
            return;
        }

        CompletableFuture<Void> callbackCompletion =
                new CompletableFuture<>();

        // Register this operation before starting the Kafka send.
        synchronized (lifecycleMonitor) {
            if (!accepting) {
                log.warn("Publisher is shutting down. Event {} was not sent.",
                        event.getId());
                return;
            }

            inFlight.add(callbackCompletion);
        }

        // Kafka send is asynchronous. Do not hold the monitor here.
        try {
            CompletableFuture<SendResult<String, String>> sendFuture =
                    kafkaTemplate.send(
                            topic,
                            event.getAggregateId().toString(),
                            messageJson
                    );

            sendFuture.whenComplete((result, ex) -> {
                try {
                    if (ex == null) {
                        boolean updated =
                                outboxEventStateService.markPublished(
                                        event.getId(), workerId);

                        if (!updated) {
                            log.warn("Could not mark event {} PUBLISHED. " +
                                            "Ownership lost or lease expired.",
                                    event.getId());
                        }
                    } else {
                        handleFailure(event, workerId, ex.getMessage());
                    }
                } catch (Exception callbackException) {
                    log.error("Error processing Kafka callback for event {}",
                            event.getId(), callbackException);
                } finally {
                    completeTracked(callbackCompletion);
                }
            });

        } catch (Exception sendException) {
            // Kafka send itself threw before returning a future.
            handleFailure(event, workerId, sendException.getMessage());
            completeTracked(callbackCompletion);
        }
    }

    private void handleFailure(
            OutboxEvent event,
            String workerId,
            String error) {

        try {
            outboxEventStateService.handlePublishFailure(
                    event.getId(),
                    workerId,
                    error
            );
        } catch (Exception dbException) {
            log.error("Could not persist publishing failure for event {}. " +
                            "Lease recovery will handle it.",
                    event.getId(), dbException);
        }
    }

    private void completeTracked(
            CompletableFuture<Void> callbackCompletion) {

        synchronized (lifecycleMonitor) {
            inFlight.remove(callbackCompletion);
            lifecycleMonitor.notifyAll();
        }

        callbackCompletion.complete(null);
    }

    private String resolveTopic(OutboxEvent event) {

        return switch (event.getAggregateType()) {
            case "NOTIFICATION" -> "notification-events";
            case "DELIVERY" -> "delivery-events";
            default -> throw new IllegalArgumentException(
                    "Unsupported aggregate type: "
                            + event.getAggregateType());
        };
    }

    @PreDestroy
    public void shutdown() {

        synchronized (lifecycleMonitor) {

            accepting = false;

            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(
                    SHUTDOWN_TIMEOUT_SECONDS);

            while (!inFlight.isEmpty()) {

                long remaining = deadline - System.nanoTime();

                if (remaining <= 0) {
                    log.warn("Shutdown timed out. Remaining callbacks: {}",
                            inFlight.size());
                    break;
                }

                try {
                    TimeUnit.NANOSECONDS.timedWait(
                            lifecycleMonitor, remaining);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        log.info("Outbox Kafka publisher shutdown completed");
    }
}