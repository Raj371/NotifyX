
package com.example.NotifyX.idempotency.service;

import com.example.NotifyX.idempotency.entity.IdempotencyRecord;
import com.example.NotifyX.idempotency.entity.IdempotencyStatus;
import com.example.NotifyX.idempotency.exception.IdempotencyKeyConflictException;
import com.example.NotifyX.idempotency.exception.IdempotencyRequestInProgressException;
import com.example.NotifyX.idempotency.repository.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final RequestHashService requestHashService;

    public IdempotencyService(
            IdempotencyRecordRepository repository,
            RequestHashService requestHashService
    ) {
        this.repository = repository;
        this.requestHashService = requestHashService;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public IdempotencyRecord reserve(
            String clientId,
            String idempotencyKey,
            Object request
    ) {
        String requestHash = requestHashService.calculateHash(request);

        boolean reserved = repository.reserve(
                clientId,
                idempotencyKey,
                requestHash
        );

        IdempotencyRecord record = repository
                .findByClientIdAndIdempotencyKey(clientId, idempotencyKey)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Idempotency record not found after reservation"
                        )
                );

        if (reserved) {
            return record;
        }

        if (!record.getRequestHash().equals(requestHash)) {
            throw new IdempotencyKeyConflictException(
                    "Idempotency key was already used with a different request"
            );
        }

        if (record.getStatus() == IdempotencyStatus.IN_PROGRESS) {
            throw new IdempotencyRequestInProgressException(
                    "Request with this idempotency key is still in progress"
            );
        }

        return record;
    }


    @Transactional(propagation = Propagation.MANDATORY)
    public void complete(
            String clientId,
            String idempotencyKey,
            UUID notificationId
    ) {
        IdempotencyRecord record = repository
                .findByClientIdAndIdempotencyKey(clientId, idempotencyKey)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Idempotency record not found"
                        )
                );

        if (record.getStatus() != IdempotencyStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Idempotency record is not in progress"
            );
        }

        record.complete(notificationId);
    }

}
