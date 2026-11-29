package com.example.NotifyX.outbox.service;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import com.example.NotifyX.outbox.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class OutboxEventService {

    private final OutboxEventRepository outboxEventRepository;

    public OutboxEventService(
            OutboxEventRepository outboxEventRepository
    ) {
        this.outboxEventRepository = outboxEventRepository;
    }

    public void createEvent(
            String aggregateType,
            UUID aggregateId,
            String eventType,
            Map<String, Object> payload
    ) {
        OutboxEvent event = new OutboxEvent(
                aggregateType,
                aggregateId,
                eventType,
                payload
        );

        outboxEventRepository.save(event);
    }
}